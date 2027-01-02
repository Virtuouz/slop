package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellActions;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Throws the target back over the ground, the way the spell goes. What resists knockback flies less
 * far, and what can't be moved stays.
 *
 * @param blocks how far, unless something is in the way
 * @param inside what happens if a wall stops it
 */
public record Throw(double blocks, List<SpellAction> inside) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("throw");

    static final MapCodec<Throw> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("blocks", 0.5, 16)
                                            .fieldOf("blocks")
                                            .forGetter(Throw::blocks),
                                    SpellActions.list()
                                            .optionalFieldOf("at_wall", List.of())
                                            .forGetter(Throw::inside))
                            .apply(i, Throw::new));

    /** In blocks a tick. */
    private static final double SPEED = 0.9;

    /** Off the ground a little, over its edges. */
    private static final double LIFT = 0.2;

    /** What is lower than this is no wall. */
    private static final double STEP = 0.65;

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        double far = far(cast);
        if (far > 0.1) {
            Flung flung = new Flung(cast, cast.target().orElseThrow(), far);
            flung.push(LIFT);
            Spells.start(cast, flung);
        }
    }

    /**
     * A player simulates the flight locally. Repeating pushes until their position reaches the
     * server would add a round trip of unwanted travel.
     */
    public static void repel(Cast cast, double blocks) {
        var action = new Throw(blocks, List.of());
        if (!(cast.target().orElseThrow() instanceof ServerPlayer player)) {
            action.run(cast);
            return;
        }
        double distance = action.far(cast);
        if (distance <= .1) return;
        // With LIFT the player lands on step six. Sum air drag and the rolling stop.
        double ground =
                .91
                        * player.level()
                                .getBlockState(player.getBlockPosBelowThatAffectsMyMovement())
                                .getBlock()
                                .getFriction();
        double steps = 1 / (1 - ground);
        for (int i = 0; i < 5; i++) steps = 1 + .91 * steps;
        steps = 1 + (player.onGround() ? ground : .91) * steps;
        player.setDeltaMovement(cast.ahead().scale(distance / steps).add(0, LIFT, 0));
        player.hurtMarked = true;
    }

    /** Whether it would throw the target. */
    boolean moves(Cast cast) {
        return far(cast) > 0.1;
    }

    private double far(Cast cast) {
        LivingEntity target = cast.target().orElse(null);
        if (target == null
                || !target.isAlive()
                || target.isPassenger()
                || Immovable.is(target)
                || !Effects.mayHarm(cast.caster(), target)
                || target instanceof ServerPlayer player && !mayMove(cast, player)) {
            return 0;
        }
        double resists =
                Math.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
        return cast.grown().of(Grows.RANGE, blocks) * (1 - resists);
    }

    private static boolean mayMove(Cast cast, ServerPlayer player) {
        return MayMove.refusal(new MayMove.Request(player, cast.spell(), Optional.empty()))
                .isEmpty();
    }

    @Override
    public boolean needsTarget() {
        return true;
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.RANGE);
    }

    @Override
    public double blows(Grown grown, double shots) {
        return SpellAction.blows(inside, grown, shots);
    }

    private final class Flung implements Running {
        final Cast cast;
        final LivingEntity target;
        final Vec3 way;
        final double far;
        final Vec3 from;
        final int number = SpellShape.next();
        double gone;
        int left;

        Flung(Cast cast, LivingEntity target, double far) {
            this.cast = cast;
            this.target = target;
            this.far = far;
            way = cast.ahead();
            from = target.position();
            // Something may slow it down, but not for ever.
            left = (int) Math.ceil(far / SPEED) + 4;
        }

        void push(double lift) {
            if (cast.painters().containsKey("thrown")) {
                new SpellShape(
                                number,
                                cast.painter("thrown"),
                                target.position(),
                                way,
                                target.getId(),
                                target.getBbWidth(),
                                target.getBbHeight(),
                                1,
                                0,
                                0,
                                2)
                        .show(cast);
            }
            double step = Math.min(SPEED, far - gone);
            double up = lift > 0 ? lift : target.getDeltaMovement().y;
            target.setDeltaMovement(way.x * step, up, way.z * step);
            target.hurtMarked = true;
        }

        @Override
        public boolean tick() {
            if (!target.isAlive() || target.isRemoved() || target.level() != cast.level()) {
                return false;
            }
            gone = target.position().subtract(from).dot(way);
            if (atWall()) {
                stop();
                SpellAction.runAll(inside, cast.at(target.position()).on(target));
                return false;
            }
            if (gone >= far - 0.05 || left-- <= 0) {
                stop();
                return false;
            }
            push(0);
            return true;
        }

        private void stop() {
            target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
            target.hurtMarked = true;
        }

        /** Whether blocks are right behind it, and not only a step. */
        private boolean atWall() {
            double ahead = Math.min(0.35, far - gone + 0.05);
            AABB box = target.getBoundingBox();
            double step = Math.min(STEP, box.getYsize() / 2);
            return !cast.level()
                    .noBlockCollision(
                            target,
                            new AABB(
                                            box.minX + 0.05,
                                            box.minY + step,
                                            box.minZ + 0.05,
                                            box.maxX - 0.05,
                                            box.maxY - 0.01,
                                            box.maxZ - 0.05)
                                    .move(way.x * ahead, 0, way.z * ahead));
        }
    }
}
