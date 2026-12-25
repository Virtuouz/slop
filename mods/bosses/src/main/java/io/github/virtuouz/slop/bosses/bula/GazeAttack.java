package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
final class GazeAttack extends Attack {
    /** As long as the clips {@code gaze_open} and {@code gaze_close}. */
    private static final int OPEN_TICKS = 40;

    private static final int CLOSE_TICKS = 34;
    // The eye is half open when the ray comes out.
    private static final int RAY_TICK = 14;
    private static final double ASIDE = 9;

    private final BulaConfig.Gaze gaze = config.gaze();
    private final int warn = ticks(gaze.warnSeconds());
    private final int end = warn + ticks(gaze.seconds());
    private final Map<UUID, Integer> seen = new HashMap<>();
    private Vec3 spot;
    private Vec3 speed = Vec3.ZERO;
    private Spell ray;

    GazeAttack(BulaFight fight, Boss boss) {
        super(fight, boss);
    }

    @Override
    Instrument instrument() {
        return Instrument.EYE;
    }

    @Override
    void begin() {
        boss.play("gaze_open", warn, (float) OPEN_TICKS / warn);
        boss.loop("gaze");
        sound(Bula.eye(boss, 1), SoundEvents.WARDEN_LISTENING, 4, 0.5F);
    }

    /** Whom it hunts now: from the second phase on, one after another. */
    private LivingEntity prey() {
        List<LivingEntity> prey = fight.prey(boss);
        if (prey.isEmpty()) {
            return null;
        }
        int turn =
                boss.phase() == 0
                        ? 0
                        : Math.max(0, tick - warn) / Math.max(1, ticks(gaze.switchSeconds()));
        return prey.get(turn % prey.size());
    }

    @Override
    void act() {
        LivingEntity prey = prey();
        if (tick == RAY_TICK) {
            Vec3 at =
                    prey == null
                            ? boss.position()
                                    .add(Vec3.directionFromRotation(0, boss.yBodyRot).scale(14))
                            : prey.position();
            Vec3 way = at.subtract(boss.position()).multiply(1, 0, 1).normalize();
            double side = boss.getRandom().nextBoolean() ? ASIDE : -ASIDE;
            spot = Terrain.on(level, at.add(way.z * side, 0, -way.x * side));
            CompoundTag shape = new CompoundTag();
            shape.putInt("warn", warn - tick);
            shape.putInt("end", end - tick);
            shape.putFloat("radius", (float) gaze.radius());
            ray = show(Spell.Kind.GAZE, reach(), end - tick + 12, shape);
        }
        if (tick == warn) {
            sound(ray.position(), SoundEvents.BEACON_ACTIVATE, 3, 1.6F);
        }
        if (tick > warn && tick <= end) {
            hunt(prey);
            strike();
        }
        if (ray != null && tick <= end) {
            Vec3 to = reach();
            ray.setPos(to.x, to.y, to.z);
        }
        if (tick == end) {
            boss.loop("");
            boss.play("gaze_close", CLOSE_TICKS);
            sound(Bula.eye(boss, 1), SoundEvents.BEACON_DEACTIVATE, 3, 1.2F);
        }
        if (tick >= end + CLOSE_TICKS) {
            finish();
        }
    }

    private void hunt(LivingEntity prey) {
        double most = gaze.acceleration() / 400;
        Vec3 wanted = Vec3.ZERO;
        double near = spot.y;
        if (prey != null) {
            Vec3 way = prey.position().subtract(spot).multiply(1, 0, 1);
            // Straight at them, and it doesn't slow down before it is there.
            wanted = way.lengthSqr() < 0.01 ? speed : way.normalize().scale(gaze.speed() / 20);
            near = prey.getY();
        }
        Vec3 change = wanted.subtract(speed);
        speed = change.length() <= most ? wanted : speed.add(change.normalize().scale(most));
        Vec3 to = spot.add(speed);
        double height = Terrain.height(level, to.x, to.z, near);
        spot = new Vec3(to.x, Double.isNaN(height) ? spot.y : height, to.z);
    }

    /** Where the ray ends: on the spot, or on what stands before it. */
    private Vec3 reach() {
        Vec3 eye = Bula.eye(boss, 1);
        Vec3 aim = spot.add(0, 0.1, 0);
        HitResult hit = level.clip(new ThroughLeaves(eye, aim));
        return hit.getType() == HitResult.Type.MISS ? aim : hit.getLocation();
    }

    private void strike() {
        Vec3 eye = Bula.eye(boss, 1);
        Vec3 to = reach();
        int free = ticks(gaze.freeSeconds());
        int again = Math.max(1, ticks(gaze.hitSeconds()));
        AABB way = new AABB(eye, to).inflate(gaze.radius());
        List<LivingEntity> in =
                victims(way).stream()
                        .filter(one -> {
                            AABB box = one.getBoundingBox().inflate(gaze.radius());
                            return box.contains(to) || box.clip(eye, to).isPresent();
                        })
                        .toList();
        seen.keySet().removeIf(id -> in.stream().noneMatch(one -> one.getUUID().equals(id)));
        for (LivingEntity one : in) {
            int ticks = seen.merge(one.getUUID(), 1, Integer::sum) - free - 1;
            if (ticks >= 0 && ticks % again == 0) {
                double damage = gaze.damage() + gaze.damageGrowth() * (ticks / again);
                hurt(one, "all_seeing_gaze", damage, null);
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
