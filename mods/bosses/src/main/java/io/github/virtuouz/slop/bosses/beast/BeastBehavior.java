package io.github.virtuouz.slop.bosses.beast;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The beast of the eclipse. She is on her prey all the time: she runs in, stops dead, goes round it
 * and comes again. What she does is in {@link BeastAttacks}. Here is how she moves between it, whom
 * she hunts, and what she remembers.
 */
public final class BeastBehavior extends BossBehavior {
    /** Out of a pool, one after another in no fixed order, but each as often as the others. */
    enum Exit {
        UPPERCUT,
        SWIPE,
        DASH
    }

    private enum Gait {
        STILL,
        CIRCLE
    }

    // Farther than this she runs in.
    private static final double FAR = 7;
    // As near as this she stops running in.
    private static final double NEAR = 4;
    private static final int PATH_TICKS = 5;
    private static final float TURN = 25;
    // A mob on the ground goes its speed to the square times this, in blocks a second.
    private static final double GROUND_SPEED = 43.2;
    // Above or below her by this much, her blades don't reach them.
    private static final double HEIGHT = 3.5;

    // How often she has turned to each of them.
    private final Map<UUID, Integer> turns = new HashMap<>();
    @Nullable private UUID prey;
    private int preyTicks;
    private final List<Exit> exits = new ArrayList<>();
    @Nullable private Exit lastExit;
    private Gait gait = Gait.STILL;
    private int gaitLeft;
    private int circling = 1;
    private boolean runs;
    private int stuck;
    private Vec3 before = Vec3.ZERO;
    private final Boxes boxes = new Boxes();
    private final BeastEffects effects = new BeastEffects();

    @Override
    public boolean hasFightFile() {
        return true;
    }

    /** Only the part of a burst she can take before locking the blade counts. */
    public static boolean reaches(Boss boss, Object settings, Vec3 from, LivingEntity target) {
        if (!(settings instanceof SwipesAttack.Numbers swipe)) {
            return true;
        }
        Vec3 across = target.position().subtract(from).multiply(1, 0, 1);
        double burst = swipe.burstSpeed() * (swipe.warnSeconds() - swipe.lockSeconds());
        return target.getBoundingBox().minY < from.y + Arc.HIGH
                && target.getBoundingBox().maxY > from.y + Arc.LOW
                && across.length()
                        <= swipe.reach() * boss.getScale()
                                + Ground.way(
                                        boss,
                                        from,
                                        across.normalize(),
                                        Math.min(burst, across.length()));
    }

    /** She moves by herself, below. */
    @Override
    public boolean chases(Boss boss) {
        return false;
    }

    @Override
    public boolean facesAhead() {
        return true;
    }

    @Override
    public boolean perform(Boss boss, String name) {
        return boss.attacks().cast(name) == null;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    // Whom she hunts

    /** Those she may turn to: whoever is down only if nobody stands. */
    static List<ServerPlayer> standing(Boss boss) {
        return Downed.standingFirst(
                boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL));
    }

    /**
     * Turns to another one, if there is one: whom she has hunted least, and of those the nearest.
     */
    void nextPrey(Boss boss) {
        List<ServerPlayer> standing = standing(boss);
        // Whoever comes later isn't hunted until they have caught up.
        int least =
                standing.stream().mapToInt(p -> turns.getOrDefault(p.getUUID(), 0)).min().orElse(0);
        standing.stream()
                .filter(player -> standing.size() == 1 || !player.getUUID().equals(prey))
                .min(
                        Comparator.<ServerPlayer>comparingInt(
                                        p -> turns.getOrDefault(p.getUUID(), 0))
                                .thenComparingDouble(boss::distanceToSqr))
                .ifPresent(next -> {
                    turns.merge(next.getUUID(), 1, Integer::sum);
                    turns.replaceAll((id, count) -> Math.max(count, least));
                    prey = next.getUUID();
                    preyTicks = 0;
                });
        aim(boss, standing);
    }

    /** The boss itself would turn to whoever hurts it most. */
    private void aim(Boss boss, List<ServerPlayer> standing) {
        standing.stream()
                .filter(player -> player.getUUID().equals(prey))
                .findFirst()
                .ifPresent(boss::setTarget);
    }

    private void hunt(Boss boss) {
        List<ServerPlayer> standing = standing(boss);
        if (standing.isEmpty()) {
            prey = null;
            return;
        }
        preyTicks++;
        boolean gone = standing.stream().noneMatch(player -> player.getUUID().equals(prey));
        boolean tired = preyTicks >= ticks(BeastNumbers.of(boss).preySeconds());
        if (gone || tired && !boss.attacks().isBusy()) {
            nextPrey(boss);
        } else {
            aim(boss, standing);
        }
    }

    /** The next way out of a pool. */
    Exit nextExit(RandomSource random) {
        if (exits.isEmpty()) {
            exits.addAll(List.of(Exit.values()));
            for (int i = exits.size() - 1; i > 0; i--) {
                Collections.swap(exits, i, random.nextInt(i + 1));
            }
            if (exits.get(0) == lastExit) {
                Collections.swap(exits, 0, 1 + random.nextInt(2));
            }
        }
        lastExit = exits.remove(0);
        return lastExit;
    }

    // How she moves

    /** She has had no way to her prey for a while. */
    boolean isStuck(Boss boss) {
        return stuck >= ticks(BeastNumbers.of(boss).stuckSeconds());
    }

    void freed() {
        stuck = 0;
    }

    @Override
    public void arrived(Boss boss) {
        // Slopes are no hindrance to her, nor is a fall.
        boss.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.1);
        boss.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER).setBaseValue(0);
    }

    @Override
    public void tick(Boss boss) {
        boxes.tick(boss, boss.kind().parts());
        effects.tick(boss);
        if (boss.isArriving() || !boss.fight().engaged()) {
            stuck = 0;
            return;
        }
        hunt(boss);
        LivingEntity target = boss.getTarget();
        if (target == null || boss.isNoAi() || boss.isWeak() || boss.isGone()) {
            return;
        }
        watch(boss, target);
        if (boss.attacks().isBusy()) {
            // Her attacks move her.
            runs = false;
            gaitLeft = 0;
            return;
        }
        if (!boss.terrain().steering()) {
            move(boss, target);
        }
    }

    private void watch(Boss boss, LivingEntity target) {
        double moved = boss.position().subtract(before).horizontalDistance();
        before = boss.position();
        double across = boss.position().subtract(target.position()).horizontalDistance();
        boolean away = across > FAR || Math.abs(target.getY() - boss.getY()) > HEIGHT;
        boolean swims = boss.isInLava() || boss.getFluidHeight(FluidTags.WATER) > 1.5;
        // Something has been built or has fallen where she stands.
        boolean walled = boss.isInWall();
        if (swims || walled || away && moved < 0.05 && !boss.attacks().isBusy()) {
            stuck++;
        } else {
            stuck = Math.max(0, stuck - 1);
        }
    }

    private void move(Boss boss, LivingEntity target) {
        BeastNumbers numbers = BeastNumbers.of(boss);
        double across = boss.position().subtract(target.position()).horizontalDistance();
        if (across > FAR) {
            runs = true;
        }
        if (runs) {
            if (across <= NEAR) {
                // Out of a run she stands at once.
                runs = false;
                stand(boss, numbers);
            } else if (boss.tickCount % PATH_TICKS == 0) {
                go(boss, target.position(), numbers.runSpeed());
            }
            return;
        }
        if (--gaitLeft <= 0) {
            if (gait == Gait.STILL && numbers.circleSeconds() > 0) {
                gait = Gait.CIRCLE;
                gaitLeft = Math.max(1, ticks(numbers.circleSeconds()));
                circling = boss.getRandom().nextBoolean() ? 1 : -1;
                circle(boss, target, numbers);
            } else {
                stand(boss, numbers);
            }
        }
        if (gait == Gait.STILL) {
            turn(boss, target.position(), TURN);
        } else if (gaitLeft % PATH_TICKS == 0) {
            circle(boss, target, numbers);
        }
    }

    private void stand(Boss boss, BeastNumbers numbers) {
        gait = Gait.STILL;
        gaitLeft = Math.max(1, ticks(numbers.stillSeconds()));
        halt(boss);
    }

    /** To a place a little farther on around them. */
    private void circle(Boss boss, LivingEntity target, BeastNumbers numbers) {
        Vec3 out = boss.position().subtract(target.position()).multiply(1, 0, 1);
        out = out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize();
        Vec3 to = target.position().add(out.yRot(circling * 1.1F).scale(numbers.circleDistance()));
        go(boss, to, numbers.runSpeed());
    }

    private static void go(Boss boss, Vec3 to, double speed) {
        double own = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
        boss.getNavigation()
                .moveTo(to.x, to.y, to.z, Math.sqrt(speed * boss.getScale() / GROUND_SPEED) / own);
    }

    /** She stops dead. */
    static void halt(Boss boss) {
        boss.getNavigation().stop();
        boss.setZza(0);
        boss.setDeltaMovement(0, Math.min(0, boss.getDeltaMovement().y), 0);
    }

    static void turn(Boss boss, Vec3 to, float most) {
        Vec3 way = to.subtract(boss.position());
        if (way.horizontalDistanceSqr() > 0.01) {
            face(boss, Mth.approachDegrees(boss.getYRot(), yaw(way), most));
        }
    }

    static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
    }

    static void face(Boss boss, float yaw) {
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
    }

    @Override
    public void weakStarted(Boss boss) {
        halt(boss);
    }

    @Override
    public void reset(Boss boss) {
        turns.clear();
        prey = null;
        preyTicks = 0;
        exits.clear();
        lastExit = null;
        stuck = 0;
        runs = false;
    }
}
