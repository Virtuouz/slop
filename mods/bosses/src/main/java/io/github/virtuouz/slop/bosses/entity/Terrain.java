package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.bosses.beast.BeastBehavior;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One movement owner at a time. Paths and landings are short lived, never saved with a fight. */
public final class Terrain {
    public enum Reason {
        NONE,
        DELIBERATE_PAUSE,
        ENCLOSED,
        NO_PATH,
        REPEATED_FAILURE,
        WEDGED,
        NO_LEGAL_ATTACK,
        SUBMERGED_BANK
    }

    public enum Response {
        WAIT,
        ATTACK,
        APPROACH,
        ANGLE,
        SWIM,
        BREAK_OUT,
        JUMP,
        RETARGET,
        RETURN
    }

    private static final int RETRY = 10;
    private static final int[] RADII = {2, 4, 6};
    private static final int WARN = 12;
    private static final int AIR = 14;
    private static final int RECOVER = 10;
    final Barricade wall = new Barricade();
    private Reason reason = Reason.NONE;
    private Response response = Response.WAIT;
    private int stalled;
    private int blocked;
    private double closest = Double.MAX_VALUE;
    private int failures;
    private int retry;
    private int queries;
    private int lastAttack;
    private long nanos;
    private boolean measuring;

    private int retreat;
    private int remaining;
    private int failedAt;
    private double depth;
    private double best = Double.MAX_VALUE;
    @Nullable private Vec3 goal;
    @Nullable private Vec3 failed;
    @Nullable private Vec3 previous;
    @Nullable private Leap leap;

    /** Opt in to wall-clock timing for a fixture. Ordinary fights never read the clock. */
    public void measure() {
        measuring = true;
    }

    public long nanos() {
        return nanos;
    }

    public String describe(Boss boss) {
        return "terrain "
                + reason
                + ", "
                + response
                + ", stalled "
                + stalled
                + " ticks, path nodes left "
                + remaining
                + ", water "
                + Math.round(depth * 10) / 10.0
                + ", last opening "
                + (lastAttack == 0 ? "none" : (boss.tickCount - lastAttack) + " ticks ago")
                + ", path requests "
                + queries;
    }

    public Reason reason() {
        return reason;
    }

    public Response response() {
        return response;
    }

    public int queries() {
        return queries;
    }

    public boolean jumping() {
        return leap != null;
    }

    public boolean returning() {
        return retreat > 0;
    }

    public boolean committed() {
        return jumping() || wall.busy();
    }

    public boolean steering() {
        return committed() || response == Response.ANGLE || response == Response.SWIM;
    }

    public boolean mobile(Boss boss) {
        return !boss.kind().rooted()
                && !boss.hasNoBody()
                && (boss.behavior() instanceof Bula
                        || boss.behavior() instanceof BeastBehavior
                        || !boss.behavior().hovers() && boss.behavior().chases(boss));
    }

    public boolean clear(Boss boss, Vec3 from, LivingEntity target) {
        Vec3 eye = from.add(0, boss.getEyeHeight(), 0);
        return boss.level()
                        .clip(
                                new ClipContext(
                                        eye,
                                        target.getBoundingBox().getCenter(),
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        boss))
                        .getType()
                == HitResult.Type.MISS;
    }

    private boolean reaches(Boss boss, Vec3 from, LivingEntity target) {
        // Unarmed models only keep company with the player.
        if (boss.attacks() == null) {
            return from.distanceTo(target.position()) <= 3 + boss.getBbWidth()
                    && clear(boss, from, target);
        }
        return boss.attacks().reaches(from, target);
    }

    void reset() {
        wall.cancel();
        leap = null;
        goal = previous = failed = null;
        best = Double.MAX_VALUE;
        stalled = retry = failures = retreat = blocked = 0;
        closest = Double.MAX_VALUE;
        response = Response.WAIT;
        reason = Reason.NONE;
    }

    void tick(Boss boss, LivingEntity target) {
        long start = measuring ? System.nanoTime() : 0;
        plan(boss, target);
        if (measuring) {
            nanos += System.nanoTime() - start;
        }
    }

    private void plan(Boss boss, LivingEntity target) {
        if (boss.isNoAi()
                || boss.isWeak()
                || boss.isChanging()
                || boss.isGone()
                || boss.behavior().isOccupied(boss)
                || MoveDriver.busy(boss)
                || boss.attacks() != null && boss.attacks().isBusy()) {
            reason = Reason.DELIBERATE_PAUSE;
            leap = null;
            wall.cancel();
            response = Response.WAIT;
            boss.getNavigation().stop();
            return;
        }
        if (wall.busy()) {
            wall.tick(boss, target);
            if (!wall.busy()) reset();
            return;
        }
        if (leap != null) {
            leap.tick(boss);
            return;
        }
        if (boss.attacks() != null && boss.attacks().resting()) {
            reason = Reason.DELIBERATE_PAUSE;
            if (boss.behavior().chases(boss)
                    && !boss.behavior().hovers()
                    && boss.distanceTo(target) > 3 + boss.getBbWidth()
                    && boss.getNavigation().isDone()
                    && --retry <= 0) {
                retry = RETRY;
                queries++;
                boss.getNavigation().moveTo(target, 1);
            }
            return;
        }
        Vec3 here = boss.position();
        depth = boss.getFluidHeight(FluidTags.WATER);
        boolean bank = depth > 0 && target.getY() > boss.getY() + 0.5;
        if (!bank && reaches(boss, here, target)) {
            reset();
            lastAttack = boss.tickCount;
            response = Response.ATTACK;
            if (boss.behavior().chases(boss)) {
                boss.getNavigation().stop();
            }
            return;
        }
        Path path = boss.getNavigation().getPath();
        int left = path == null ? 0 : path.getNodeCount() - path.getNextNodeIndex();
        double distance = here.distanceTo(goal == null ? target.position() : goal);
        if (previous != null
                && here.distanceTo(previous) >= 0.35
                && (distance < best - 0.2
                        || left > 0 && left < remaining
                        || bank && here.y > previous.y + 0.3)) {
            stalled = failures = 0;
            reason = Reason.NONE;
            previous = here;
            best = distance;
        }
        if (previous == null) {
            previous = here;
            best = distance;
        }
        remaining = left;
        stalled++;
        if (bank) {
            reason = Reason.SUBMERGED_BANK;
            response = Response.SWIM;
            if (depth > 0.6) {
                Vec3 motion = boss.getDeltaMovement();
                boss.setDeltaMovement(motion.x, 0.22, motion.z);
            }
        } else if (stalled >= 20) {
            reason =
                    left > 0
                            ? Reason.WEDGED
                            : failures > 1 ? Reason.REPEATED_FAILURE : Reason.NO_LEGAL_ATTACK;
        } else if (reason == Reason.NONE || reason == Reason.DELIBERATE_PAUSE) {
            reason = Reason.NO_LEGAL_ATTACK;
        }
        if (stalled == 20 || stalled == 60) {
            for (LivingEntity other :
                    boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL)) {
                if (other != target && reaches(boss, here, other)) {
                    boss.setTarget(other);
                    response = Response.RETARGET;
                    return;
                }
            }
        }
        // Circling inside a cage can shorten a path to a succession of different goals.
        // Only count progress towards the fighter while the wall still cuts off the attack.
        if (wall.tracked() && !bank && !clear(boss, here, target)) {
            if (here.distanceTo(target.position()) < closest - 0.5) {
                closest = here.distanceTo(target.position());
                blocked = 0;
            }
            blocked++;
        } else {
            blocked = 0;
            closest = Double.MAX_VALUE;
        }
        int stuck = Math.max(stalled, blocked);
        if (!bank
                && stuck >= 40
                && (stuck % 10 == 0 || stalled >= 90)
                && (stalled >= 90 || left == 0 && (goal == null || !boss.behavior().hovers()))
                && wall.begin(boss, target)) {
            reason = Reason.ENCLOSED;
            response = Response.BREAK_OUT;
            goal = null;
            return;
        }
        if (stalled >= 90) {
            Reason why = reason;
            boss.giveUp();
            reason = why;
            response = Response.RETURN;
            retreat = 100;
            signal(boss);
            return;
        }
        if (left > 0
                && boss.horizontalCollision
                && !boss.level().noBlockCollision(boss, body(boss, path.getNextEntityPos(boss)))) {
            boss.getNavigation().stop();
            reason = Reason.WEDGED;
            left = 0;
        }
        if (--retry > 0) {
            return;
        }
        retry = RETRY;
        if (boss.behavior().hovers()) {
            fly(boss, target);
            return;
        }
        if (stalled < 20 && !bank) {
            if (left > 0
                    && response == Response.ANGLE
                    && goal != null
                    && safe(boss, goal)
                    && reaches(boss, goal, target)) {
                return;
            }
            if (boss.behavior().chases(boss)
                    && (response == Response.ANGLE
                            || left == 0
                            || goal == null
                            || goal.distanceTo(target.position()) > 2)) {
                queries++;
                goal = target.position();
                response = Response.APPROACH;
                if (!boss.getNavigation().moveTo(target, 1)) {
                    reason = Reason.NO_PATH;
                    failures++;
                }
            }
            return;
        }
        if (bank && depth > 0.8) {
            return;
        }
        if (goal != null && stalled >= 20) {
            failed = goal;
            failedAt = boss.tickCount;
        }
        seek(boss, target, bank);
    }

    /** Try both sides without asking ground navigation to walk a flying boss. */
    private void fly(Boss boss, LivingEntity target) {
        response = Response.ANGLE;
        Vec3 here = boss.position();
        Vec3 ahead = target.position().subtract(here).multiply(1, 0, 1).normalize();
        goal = null;
        for (float angle : new float[] {1.2F, -1.2F, 0.5F, -0.5F}) {
            Vec3 step = ahead.yRot(angle).scale(4);
            Vec3 at = here.add(step);
            if (!boss.level().isLoaded(BlockPos.containing(at))
                    || !boss.level().noCollision(boss, body(boss, here).expandTowards(step))) {
                continue;
            }
            if (reaches(boss, at, target)) {
                goal = at;
                return;
            }
            if (goal == null && clear(boss, at, target)) {
                goal = at;
            }
        }
        if (goal == null) {
            reason = Reason.NO_PATH;
        }
    }

    Vec3 flight(Boss boss, double speed) {
        if (goal == null) {
            return Vec3.ZERO;
        }
        Vec3 step = goal.subtract(boss.position()).multiply(1, 0, 1).normalize().scale(speed);
        return boss.level().noCollision(boss, boss.getBoundingBox().expandTowards(step))
                ? step
                : Vec3.ZERO;
    }

    void home(Boss boss, boolean walking) {
        if (retreat > 0) {
            if (!walking || retreat > 1) {
                retreat--;
            }
            if (boss.tickCount % 20 == 0) {
                smoke(boss);
            }
        }
    }

    private static void smoke(Boss boss) {
        ((ServerLevel) boss.level())
                .sendParticles(
                        ParticleTypes.SQUID_INK,
                        boss.getX(),
                        boss.getY() + 1.6,
                        boss.getZ(),
                        45,
                        0.7,
                        0.8,
                        0.7,
                        0.03);
        ((ServerLevel) boss.level())
                .sendParticles(
                        ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        boss.getX(),
                        boss.getY() + 1,
                        boss.getZ(),
                        12,
                        0.6,
                        0.5,
                        0.6,
                        0.03);
    }

    static void signal(Boss boss) {
        smoke(boss);
        boss.playSound(SoundEvents.IRON_GOLEM_DEATH, 1, 0.7F);
    }

    private record Option(Vec3 feet, double cost) {}

    /** At most two path queries per retry. Recheck the chosen route when the world changes. */
    private void seek(Boss boss, LivingEntity target, boolean bank) {
        List<Option> choices = new ArrayList<>();
        Vec3 here = boss.position();
        Vec3 center = bank ? here : target.position();
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            for (int r : RADII) {
                BlockPos column =
                        BlockPos.containing(
                                center.add(r * Math.cos(angle), 0, r * Math.sin(angle)));
                for (int dy = 3; dy >= -2; dy--) {
                    Vec3 feet = Vec3.atBottomCenterOf(column.above(dy));
                    if (feet.distanceToSqr(here) < 1 || !safe(boss, feet)) {
                        continue;
                    }
                    if (bank ? feet.y <= here.y : !reaches(boss, feet, target)) {
                        continue;
                    }
                    double cost = here.distanceTo(feet) + feet.distanceTo(target.position()) * 0.4;
                    if (failed != null
                            && boss.tickCount - failedAt < 40
                            && failed.distanceTo(feet) < 1) {
                        cost += 20;
                    }
                    if (!boss.level()
                            .noBlockCollision(boss, body(boss, feet).inflate(0.6, 0, 0.6))) {
                        cost += 2;
                    }
                    choices.add(new Option(feet, cost));
                    break;
                }
            }
        }
        choices.sort(Comparator.comparingDouble(Option::cost));
        response = bank ? Response.SWIM : Response.ANGLE;
        Path preferred = null;
        double bestCost = Double.MAX_VALUE;
        for (int i = 0; i < Math.min(2, choices.size()) && (!bank || stalled < 30); i++) {
            Vec3 feet = choices.get((failures * 2 + i) % choices.size()).feet();
            queries++;
            Path path = boss.getNavigation().createPath(BlockPos.containing(feet), 0);
            if (path == null || !path.canReach() || path.getNodeCount() == 0) {
                continue;
            }
            Vec3 end = path.getEntityPosAtNode(boss, path.getNodeCount() - 1);
            double cost = path.getNodeCount() + end.distanceTo(target.position());
            if (cost < bestCost && safe(boss, end) && (bank || reaches(boss, end, target))) {
                preferred = path;
                bestCost = cost;
                goal = end;
            }
        }
        if (preferred != null && boss.getNavigation().moveTo(preferred, 1)) {
            best = here.distanceTo(goal);
            return;
        }
        failures++;
        reason =
                bank
                        ? Reason.SUBMERGED_BANK
                        : failures > 1 ? Reason.REPEATED_FAILURE : Reason.NO_PATH;
        if (stalled >= 30 && stalled <= 60 && (boss.onGround() || bank && depth < 0.8)) {
            for (Option option : choices) {
                if (here.distanceTo(option.feet()) > 6 || option.feet().y < here.y - 1) {
                    continue;
                }
                Leap jump = new Leap(here, option.feet());
                if (jump.free(boss)) {
                    boss.getNavigation().stop();
                    leap = jump;
                    response = Response.JUMP;
                    boss.playSound(SoundEvents.IRON_GOLEM_STEP, 1, 0.6F);
                    break;
                }
            }
        }
    }

    private static AABB body(Boss boss, Vec3 at) {
        return boss.getBoundingBox().move(at.subtract(boss.position())).deflate(0.001);
    }

    private static boolean safe(Boss boss, Vec3 feet) {
        BlockPos ground = BlockPos.containing(feet).below();
        if (!boss.level().isLoaded(ground)) {
            return false;
        }
        var floor = boss.level().getBlockState(ground);
        if (!floor.isFaceSturdy(boss.level(), ground, Direction.UP)
                || NodeEvaluator.isBurningBlock(floor)
                || floor.is(Blocks.CACTUS)) {
            return false;
        }
        AABB box = body(boss, feet);
        return boss.level().getWorldBorder().isWithinBounds(box)
                && boss.level().noCollision(boss, box)
                && !boss.level().containsAnyLiquid(box)
                && !NodeEvaluator.isBurningBlock(boss.level().getBlockState(ground.above()))
                && boss.level().getEntities(boss, box, LivingEntity.class::isInstance).isEmpty();
    }

    /** Check each swept body before takeoff, then again as it moves. Never force a position. */
    private final class Leap {
        private final Vec3 from;
        private final Vec3 to;
        private int age = -WARN;

        Leap(Vec3 from, Vec3 to) {
            this.from = from;
            this.to = to;
        }

        private Vec3 at(int tick) {
            double t = (double) tick / AIR;
            double rise = to.y - from.y;
            double arc = 2 + Math.max(0, rise) * 0.5;
            Vec3 point = from.lerp(to, Math.clamp((t - 0.3) / 0.6, 0, 1));
            return new Vec3(point.x, from.y + t * rise + 4 * arc * t * (1 - t), point.z);
        }

        private boolean open(Boss boss, Vec3 a, Vec3 b) {
            return boss.level().noCollision(boss, body(boss, a).minmax(body(boss, b)));
        }

        boolean free(Boss boss) {
            for (int i = 1; i <= AIR; i++) {
                if (!open(boss, at(i - 1), at(i))) {
                    return false;
                }
            }
            return true;
        }

        void tick(Boss boss) {
            boss.setZza(0);
            if (age < AIR && (!safe(boss, to) || age < 0 && !free(boss))) {
                leap = null;
                boss.setDeltaMovement(Vec3.ZERO);
                return;
            }
            if (age < 0) {

                ((ServerLevel) boss.level())
                        .sendParticles(
                                ParticleTypes.CRIT,
                                to.x,
                                to.y + 0.15,
                                to.z,
                                12,
                                0.45,
                                0.1,
                                0.45,
                                0.1);
                boss.setDeltaMovement(Vec3.ZERO);
            } else if (age < AIR) {
                Vec3 next = at(age + 1);
                if (boss.position().distanceTo(at(age)) > 0.5
                        || !open(boss, boss.position(), next)) {
                    leap = null;
                    boss.setDeltaMovement(Vec3.ZERO);
                    return;
                }
                boss.resetFallDistance();
                boss.setDeltaMovement(next.subtract(boss.position()));
            } else if (age == AIR) {
                boss.setDeltaMovement(Vec3.ZERO);
                boss.playSound(SoundEvents.IRON_GOLEM_STEP, 1, 1);
            }
            if (++age >= AIR + RECOVER) {
                leap = null;
                retry = 0;
            }
        }
    }
}
