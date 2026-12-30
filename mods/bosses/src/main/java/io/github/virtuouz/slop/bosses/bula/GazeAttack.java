package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The All-Seeing Gaze. A thin ray out of his eye first stands beside its prey and then hunts it,
 * faster than anyone runs. But it is heavy: whoever runs through it is out of it for a while. What
 * is solid stops it.
 */
public final class GazeAttack extends BulaAttack<GazeAttack.Numbers> {
    /**
     * Distances are in blocks, speeds in blocks a second, and damage is before armor.
     *
     * @param warnSeconds the ray stands still for so long before it hunts
     * @param acceleration how fast it changes its way, in blocks a second each second. It is heavy:
     *     whoever runs through it leaves it behind
     * @param freeSeconds in the ray that cost nothing, so that running through it does not
     * @param damageGrowth added with each further hit in a row
     * @param switchSeconds until it goes after another player, from the second phase on
     */
    public record Numbers(
            double warnSeconds,
            double seconds,
            double speed,
            double acceleration,
            double radius,
            double freeSeconds,
            double hitSeconds,
            double damage,
            double damageGrowth,
            double switchSeconds) {
        public static final Numbers USUAL = new Numbers(2, 6, 7.6, 11, 1.1, 0.25, 0.5, 10, 4, 2.5);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        // The animation opens the eye in this time.
                                        number("warn_seconds", 1, 10, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        number("seconds", 1, 30, USUAL.seconds)
                                                .forGetter(Numbers::seconds),
                                        number("speed", 0, 40, USUAL.speed)
                                                .forGetter(Numbers::speed),
                                        number("acceleration", 0.1, 200, USUAL.acceleration)
                                                .forGetter(Numbers::acceleration),
                                        number("radius", 0.2, 6, USUAL.radius)
                                                .forGetter(Numbers::radius),
                                        number("free_seconds", 0, 5, USUAL.freeSeconds)
                                                .forGetter(Numbers::freeSeconds),
                                        number("hit_seconds", 0.05, 10, USUAL.hitSeconds)
                                                .forGetter(Numbers::hitSeconds),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("damage_growth", 0, 1000, USUAL.damageGrowth)
                                                .forGetter(Numbers::damageGrowth),
                                        number("switch_seconds", 0.5, 60, USUAL.switchSeconds)
                                                .forGetter(Numbers::switchSeconds))
                                .apply(i, Numbers::new));
    }

    static final ResourceLocation DAMAGE = SlopBosses.id("all_seeing_gaze");

    // It may take as long as the ray waits.
    private static final Clip OPEN = Clip.of("bula", "gaze_open").stretching(0.2F, 2);
    private static final Clip CLOSE = Clip.of("bula", "gaze_close");
    // The eye is half open when the ray comes out.
    private static final int RAY_TICK = 14;
    private static final double ASIDE = 7.5;
    // And so much nearer to him, where whoever watches him sees it.
    private static final double BEFORE = 6;

    private final int warn = ticks(settings.warnSeconds());
    private final int end = warn + ticks(settings.seconds());
    private final Map<UUID, Integer> seen = new HashMap<>();
    private Vec3 spot;
    private Vec3 speed = Vec3.ZERO;
    private AttackEffect ray;

    GazeAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        wake(Instrument.EYE);
        sound(Bula.eye(boss, 1), SoundEvents.WARDEN_LISTENING, 4, 0.5F);
        loop("gaze", 0, end);
        at(RAY_TICK, this::aim);
        cue(warn).clip(OPEN).hit(() -> sound(ray.position(), SoundEvents.BEACON_ACTIVATE, 3, 1.6F));
        at(
                end,
                () -> {
                    play(CLOSE);
                    sound(Bula.eye(boss, 1), SoundEvents.BEACON_DEACTIVATE, 3, 1.2F);
                });
        at(end + CLOSE.ticks(), this::finish);
        return true;
    }

    /** Whom it hunts now: from the second phase on, one after another. */
    private LivingEntity hunted() {
        List<LivingEntity> prey = everyone();
        if (prey.isEmpty()) {
            return null;
        }
        int turn =
                phase == 1
                        ? 0
                        : Math.max(0, tick - warn) / Math.max(1, ticks(settings.switchSeconds()));
        return prey.get(turn % prey.size());
    }

    /** The ray comes out and stands beside its prey. */
    private void aim() {
        LivingEntity prey = hunted();
        Vec3 at =
                prey == null
                        ? boss.position()
                                .add(Vec3.directionFromRotation(0, boss.yBodyRot).scale(14))
                        : prey.position();
        Vec3 way = at.subtract(boss.position()).multiply(1, 0, 1).normalize();
        double side = boss.getRandom().nextBoolean() ? ASIDE : -ASIDE;
        spot =
                Terrain.on(
                        level, at.add(way.z * side, 0, -way.x * side).subtract(way.scale(BEFORE)));
        CompoundTag shape = new CompoundTag();
        shape.putInt("warn", warn - tick);
        shape.putInt("end", end - tick);
        shape.putFloat("radius", (float) settings.radius());
        ray = show(BulaAttacks.GAZE_RAY, reach(), end - tick + 12, shape);
    }

    @Override
    protected void act() {
        if (tick > warn && tick <= end) {
            hunt(hunted());
            strike();
        }
        if (ray != null && tick <= end) {
            Vec3 to = reach();
            ray.setPos(to.x, to.y, to.z);
        }
    }

    private void hunt(LivingEntity prey) {
        double most = settings.acceleration() / 400;
        Vec3 wanted = Vec3.ZERO;
        double near = spot.y;
        if (prey != null) {
            Vec3 way = prey.position().subtract(spot).multiply(1, 0, 1);
            // Straight at them, and it doesn't slow down before it is there.
            wanted = way.lengthSqr() < 0.01 ? speed : way.normalize().scale(settings.speed() / 20);
            near = prey.getY();
        }
        Vec3 change = wanted.subtract(speed);
        speed = change.length() <= most ? wanted : speed.add(change.normalize().scale(most));
        Vec3 to = spot.add(speed);
        double height = Terrain.height(level, to.x, to.z, near);
        spot = new Vec3(to.x, Double.isNaN(height) ? spot.y : height, to.z);
    }

    /** Plan with the same eye and the same cover as the ray. */
    public static boolean clear(Boss boss, Vec3 from, LivingEntity target) {
        Vec3 eye = Bula.eye(boss, 1).add(from.subtract(boss.position()));
        // His eye can protrude through the wall of a close-fitting cage.
        return boss.level()
                                .clip(new ThroughLeaves(from.add(0, boss.getEyeHeight(), 0), eye))
                                .getType()
                        == HitResult.Type.MISS
                && boss.level()
                                .clip(new ThroughLeaves(eye, target.getBoundingBox().getCenter()))
                                .getType()
                        == HitResult.Type.MISS;
    }

    /** Where the ray ends: on the spot, or on what stands before it. */
    private Vec3 reach() {
        Vec3 eye = Bula.eye(boss, 1);
        Vec3 aim = spot.add(0, 0.1, 0);
        HitResult hit = level.clip(new ThroughLeaves(eye, aim));
        Vec3 to = hit.getType() == HitResult.Type.MISS ? aim : hit.getLocation();
        // A fallen star gives shelter.
        Vec3 star = AttackEffect.between(level, eye, to, BulaAttacks.FALLEN_STAR);
        return star == null ? to : star;
    }

    private void strike() {
        Vec3 eye = Bula.eye(boss, 1);
        Vec3 to = reach();
        int free = ticks(settings.freeSeconds());
        int again = Math.max(1, ticks(settings.hitSeconds()));
        AABB way = new AABB(eye, to).inflate(settings.radius());
        List<LivingEntity> in =
                victims(way).stream()
                        .filter(one -> {
                            if (!clear(boss, boss.position(), one)) return false;
                            AABB box = one.getBoundingBox().inflate(settings.radius());
                            return box.contains(to) || box.clip(eye, to).isPresent();
                        })
                        .toList();
        seen.keySet().removeIf(id -> in.stream().noneMatch(one -> one.getUUID().equals(id)));
        for (LivingEntity one : in) {
            int ticks = seen.merge(one.getUUID(), 1, Integer::sum) - free - 1;
            if (ticks >= 0 && ticks % again == 0) {
                double damage = settings.damage() + settings.damageGrowth() * (ticks / again);
                hurt(one, DAMAGE, damage, null);
            }
        }
    }

    /** What the eye doesn't see through. */
    private static final class ThroughLeaves extends ClipContext {
        ThroughLeaves(Vec3 from, Vec3 to) {
            super(from, to, Block.COLLIDER, Fluid.NONE, CollisionContext.empty());
        }

        @Override
        public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
            return state.is(BlockTags.LEAVES)
                    ? Shapes.empty()
                    : super.getBlockShape(state, level, pos);
        }
    }
}
