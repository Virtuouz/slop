package io.github.virtuouz.slop.bosses.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Bula hovers over the land and drifts across it, day and night. He passes through trees and hills
 * rather than walking around them. Weak, he comes down to the ground.
 */
class Bula extends BossBehavior {
    /** How high the lowest of his cloud hovers. */
    private static final double HOVER = 6;

    /** In blocks a tick. */
    private static final double DRIFT = 0.07;

    private static final double CLOSE_IN = 0.12;
    private static final double LIFT = 0.15;

    /** He keeps this far from the one he is after. */
    private static final double APART = 9;

    private static final float TURN = 3;

    /** Where he drifts to while nobody is there, and for how much longer. */
    private Vec3 goal;

    private int goalTicks;

    @Override
    public boolean hovers() {
        return true;
    }

    @Override
    public void tick(Boss boss) {
        boss.setNoGravity(true);
        boss.noPhysics = true;
        boss.resetFallDistance();
        // The cross and its strings are only there while he possesses someone.
        boss.hideBone("extra_cross", !boss.animation().equals("possess"));
        if (boss.isArriving()) {
            // He comes into being where he hovers.
            double height = ground(boss, boss.position()) + HOVER;
            if (boss.getY() < height) {
                boss.setPos(boss.getX(), height, boss.getZ());
            }
            boss.setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (boss.isNoAi()) {
            return;
        }
        if (boss.isWeak()) {
            double down = ground(boss, boss.position()) - boss.getY();
            boss.setDeltaMovement(0, Mth.clamp(down, -LIFT, LIFT), 0);
            return;
        }
        Vec3 way = Vec3.ZERO;
        LivingEntity target = boss.getTarget();
        if (target != null) {
            Vec3 across = target.position().subtract(boss.position()).multiply(1, 0, 1);
            if (across.length() > APART) {
                way = across.normalize().scale(CLOSE_IN);
            }
            face(boss, across);
        } else {
            if (--goalTicks <= 0 || goal == null) {
                wander(boss);
            }
            Vec3 across = goal.subtract(boss.position()).multiply(1, 0, 1);
            if (across.length() > 1) {
                way = across.normalize().scale(DRIFT);
                face(boss, across);
            }
        }
        // The hills ahead count too, so that he is up before he is over them.
        Vec3 ahead = boss.position().add(way.normalize().scale(6));
        double height =
                Math.max(ground(boss, boss.position()), ground(boss, ahead)) + HOVER;
        double climb = Mth.clamp((height - boss.getY()) * 0.05, -LIFT, LIFT);
        boss.setDeltaMovement(way.x, climb, way.z);
    }

    @Override
    public void died(Boss boss) {
        boss.setDeltaMovement(Vec3.ZERO);
    }

    private void wander(Boss boss) {
        var random = boss.getRandom();
        double turn = random.nextDouble() * Math.PI * 2;
        double far = 12 + random.nextDouble() * 24;
        goal = boss.position().add(Math.cos(turn) * far, 0, Math.sin(turn) * far);
        // Some of the time he only hangs there.
        goalTicks = 200 + random.nextInt(400);
    }

    private static void face(Boss boss, Vec3 way) {
        float wanted = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        float yaw = Mth.approachDegrees(boss.yBodyRot, wanted, TURN);
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
    }

    /** The top of the land there, without leaves; where he is now if it isn't loaded. */
    private static double ground(Boss boss, Vec3 at) {
        int x = Mth.floor(at.x);
        int z = Mth.floor(at.z);
        if (!boss.level().hasChunk(x >> 4, z >> 4)) {
            return boss.getY() - HOVER;
        }
        return boss.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }
}
