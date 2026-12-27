package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellActions;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Flies straight ahead and strikes the first thing in its way. The actions inside run on whom it
 * strikes, or only at that place if it is a wall. It is no entity: a point that moves each tick,
 * and a streak that everyone near sees.
 *
 * @param speed in blocks a second
 * @param thickness of the streak
 */
public record Bolt(double speed, double range, double thickness, List<SpellAction> inside)
        implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("bolt");

    static final MapCodec<Bolt> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("speed", 1, 200)
                                            .fieldOf("speed")
                                            .forGetter(Bolt::speed),
                                    DataCodecs.number("range", 1, 64)
                                            .fieldOf("range")
                                            .forGetter(Bolt::range),
                                    DataCodecs.number("thickness", 0.1, 4)
                                            .optionalFieldOf("thickness", 1.2)
                                            .forGetter(Bolt::thickness),
                                    SpellActions.list().fieldOf("actions").forGetter(Bolt::inside))
                            .apply(i, Bolt::new));

    /** How far it may pass beside something and still hit it, in blocks. */
    private static final float WIDTH = 0.3F;

    /** After so many blocks the streak, which starts at the wand, is where the bolt flies. */
    private static final double JOINS = 5;

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        Flight flight = new Flight(cast);
        // Who stands right in front is hit at once.
        if (flight.tick()) {
            Spells.start(cast, flight);
        }
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.RANGE);
    }

    @Override
    public double blows(Grown grown, double shots) {
        return SpellAction.blows(inside, grown, shots);
    }

    private static boolean mayHit(ServerPlayer owner, Entity entity) {
        LivingEntity living = living(entity);
        return living != null
                && living.isAlive()
                && entity.canBeHitByProjectile()
                && io.github.virtuouz.slop.core.api.gear.effect.Effects.mayHarm(owner, living);
    }

    private static LivingEntity living(Entity entity) {
        return entity instanceof LivingEntity found
                ? found
                : entity instanceof EnderDragonPart part ? part.parentMob : null;
    }

    private final class Flight implements Running {
        final Cast cast;
        final double range;
        final Vec3 wand;
        final int number = SpellShape.next();
        Vec3 at;
        double flown;

        Flight(Cast cast) {
            this.cast = cast;
            range = cast.grown().of(Grows.RANGE, Bolt.this.range);
            at = cast.from();
            Vec3 look = cast.look();
            // From the hand, if it is the caster who shoots.
            wand =
                    at.distanceToSqr(cast.caster().getEyePosition()) > 0.01
                            ? Vec3.ZERO
                            : look.cross(new Vec3(0, 1, 0))
                                    .normalize()
                                    .scale(0.45)
                                    .add(0, -0.35, 0)
                                    // Nearer to the eye it would hide half the view.
                                    .add(look.scale(1.3));
        }

        /**
         * The game only finds what a line enters. Who stands so close, or is so large, that the
         * bolt begins inside of them would be missed.
         */
        private EntityHitResult strike(Vec3 from, Vec3 to) {
            AABB around = new AABB(from, to).inflate(1);
            return cast
                    .level()
                    .getEntities(
                            cast.caster(),
                            around,
                            entity ->
                                    entity.getBoundingBox().inflate(WIDTH).contains(from)
                                            // Not what the caster rides.
                                            && entity.getRootVehicle()
                                                    != cast.caster().getRootVehicle()
                                            && mayHit(cast.caster(), entity))
                    .stream()
                    .min(
                            Comparator.comparingDouble(
                                    entity -> entity.getBoundingBox().distanceToSqr(from)))
                    .map(entity -> new EntityHitResult(entity, from))
                    .orElseGet(() ->
                            ProjectileUtil.getEntityHitResult(
                                    cast.level(),
                                    cast.caster(),
                                    from,
                                    to,
                                    around,
                                    entity -> mayHit(cast.caster(), entity),
                                    WIDTH));
        }

        Vec3 seen(Vec3 place, double after) {
            return place.add(wand.scale(Math.max(0, 1 - after / JOINS)));
        }

        @Override
        public boolean tick() {
            double step = Math.min(speed / 20, range - flown);
            Vec3 from = at;
            Vec3 to = from.add(cast.look().scale(step));
            if (step <= 0 || !cast.level().isLoaded(BlockPos.containing(to))) {
                return false;
            }
            HitResult wall =
                    cast.level()
                            .clip(
                                    new ClipContext(
                                            from,
                                            to,
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            cast.caster()));
            boolean blocked = wall.getType() != HitResult.Type.MISS;
            if (blocked) {
                to = wall.getLocation();
            }
            EntityHitResult struck = strike(from, to);
            if (struck != null) {
                to = struck.getLocation();
            }
            double before = flown;
            flown += from.distanceTo(to);
            at = to;
            Vec3 start = seen(from, before);
            // The throw draws the spike in the same tick. A last segment would point
            // a second spike at the target's feet.
            boolean carried = struck != null && cast.painters().containsKey("thrown");
            new SpellShape(
                            number,
                            cast.painter("bolt"),
                            start,
                            seen(to, flown).subtract(start),
                            0,
                            (float) thickness,
                            (float) before,
                            1,
                            0,
                            0,
                            carried ? 0 : 1)
                    .show(cast);
            if (struck == null && !blocked) {
                return flown < range - 1.0E-6;
            }
            if (struck == null && cast.painters().containsKey("wall")) {
                new SpellShape(
                                number,
                                cast.painter("wall"),
                                at,
                                cast.look(),
                                0,
                                (float) thickness,
                                0,
                                1,
                                0,
                                0,
                                20)
                        .show(cast);
            }
            Cast there = cast.at(at);
            SpellAction.runAll(
                    inside, struck == null ? there : there.on(living(struck.getEntity())));
            return false;
        }
    }
}
