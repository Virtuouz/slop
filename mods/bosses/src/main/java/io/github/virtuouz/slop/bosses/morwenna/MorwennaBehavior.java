package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.fx.Fx;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Morwenna. She is slow and solemn, never chases, and takes the ground from the players. What she
 * does is in {@link MorwennaAttacks}; here is what she remembers between it, and what her nuns ask
 * of her.
 */
public final class MorwennaBehavior extends BossBehavior {
    // The loop dance has a wave of each hand, made for this beat.
    static final int MADE_BEAT = 16;
    static final float TURN = 3;
    private static final float SLOW_TURN = 2;
    // From this phase on the beat quickens, each wave calls more, all the dead are raised at once,
    // and false pools open.
    private static final int LATE_PHASE = 2;
    // Where someone is heading is taken from the last moments.
    private static final int TRAIL = 6;
    // In so long, the damage done to her up close is forgotten.
    private static final int FORGET_TICKS = 100;

    @Nullable private Fx.Handle sun;
    private boolean dancing;
    // Of the last dance.
    private int beat = MADE_BEAT;
    private int turnOf;
    private final Map<UUID, Deque<Vec3>> trails = new HashMap<>();
    // How long a nun has lain dead.
    private int deadTicks;
    @Nullable private VeilThread thread;
    // Until when each player can't be slowed again.
    private final Map<UUID, Long> slowRest = new HashMap<>();
    private final OwnPool pool = new OwnPool();
    // The last one she left.
    @Nullable private LeftPool left;
    // How long someone has been close, and what she lost to them lately.
    private int closeTicks;
    private float harm;
    private float health = -1;
    // What a test gave her, until the next tick.
    @Nullable private Consumer<Boss> change;

    @Override
    public boolean hasFightFile() {
        return true;
    }

    /** Other numbers than her file's, for this one. For tests. */
    public void setConfig(@Nullable MorwennaConfig config) {
        change =
                boss ->
                        boss.attacks()
                                .setRules(
                                        config == null
                                                ? null
                                                : FightFiles.with(
                                                        SlopBosses.id(boss.kind().name()),
                                                        OldSettings.all(config).toString()));
    }

    // She stands still anyway, so there is nothing else to take from her.
    @Override
    public boolean attacksWithoutAi() {
        return true;
    }

    @Override
    public boolean chases(Boss boss) {
        return false;
    }

    @Override
    public boolean perform(Boss boss, String name) {
        return boss.attacks().cast(name) == null;
    }

    // What her attacks ask

    static boolean late(Boss boss) {
        return boss.phase() >= LATE_PHASE;
    }

    static List<ServerPlayer> fighters(Boss boss) {
        return boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL);
    }

    /** Her pillars rise, or are about to. */
    public boolean isDancing() {
        return dancing;
    }

    void setDancing(boolean now) {
        dancing = now;
    }

    /** In ticks from one wave of a hand to the next. */
    int beat() {
        return beat;
    }

    void setBeat(int ticks) {
        beat = ticks;
    }

    /** Whom she turns to with this wave. It goes on from one dance to the next. */
    ServerPlayer next(List<ServerPlayer> fighters) {
        return fighters.get(turnOf % fighters.size());
    }

    void turnPasses() {
        turnOf++;
    }

    /** How far someone gets in so many ticks, by their last moments. */
    Vec3 heading(ServerPlayer player, int ticks) {
        Deque<Vec3> trail = trails.get(player.getUUID());
        if (trail == null || trail.size() < 2) {
            return Vec3.ZERO;
        }
        Vec3 moved = trail.getLast().subtract(trail.getFirst());
        return new Vec3(moved.x, 0, moved.z).scale((double) ticks / (trail.size() - 1));
    }

    OwnPool pool() {
        return pool;
    }

    /** She leaves the pool she stands in, and the one she left before closes. */
    void leavesPool(LeftPool now) {
        remember(now);
        pool.leave();
    }

    void remember(LeftPool now) {
        if (left != null) {
            left.close();
        }
        left = now;
    }

    /**
     * @param aside degrees from there to her right
     */
    static void turn(Boss boss, Vec3 to, float aside, float step) {
        Vec3 way = to.subtract(boss.position());
        float goal = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 + aside;
        float yaw = Mth.approachDegrees(boss.getYRot(), goal, step);
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        Vec3 before = boss.getEyePosition().add(Vec3.directionFromRotation(0, yaw).scale(8));
        boss.getLookControl().setLookAt(before.x, before.y, before.z, 10, 40);
    }

    // What makes her leave, or raise a nun

    boolean wantsToLeave(Boss boss) {
        MorwennaNumbers numbers = MorwennaNumbers.of(boss);
        return closeTicks >= ticks(numbers.closeSeconds())
                || harm >= numbers.closeDamageShare() * boss.getMaxHealth();
    }

    void forgetCrowd() {
        closeTicks = 0;
        harm = 0;
    }

    boolean wantsToRaise(Boss boss) {
        return deadTicks >= ticks(nuns(boss).reviveDelaySeconds()) && boss.followers().canRevive();
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    @Override
    public void tick(Boss boss) {
        if (change != null) {
            change.accept(boss);
            change = null;
        }
        updateSun(boss);
        follow(fighters(boss));
        if (!boss.isArriving()) {
            pool.tick(boss);
        }
    }

    // Only the two study looks have an empty eclipse bone.
    private void updateSun(Boss boss) {
        boolean broken = boss.look().equals("refusal");
        if (!broken && !boss.look().equals("bride")) {
            if (sun != null) {
                sun.stop();
                sun = null;
            }
            return;
        }
        if (sun == null || !sun.live()) {
            sun = Fx.attach(boss, SlopBosses.id("black_sun"));
        }
        sun.set("broken", broken ? 1 : 0);
        sun.strength(boss.isGone() ? 0 : 1);
    }

    private void follow(List<ServerPlayer> fighters) {
        trails.keySet().removeIf(id -> fighters.stream().noneMatch(p -> p.getUUID().equals(id)));
        for (ServerPlayer player : fighters) {
            Deque<Vec3> trail = trails.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
            trail.addLast(player.position());
            if (trail.size() > TRAIL) {
                trail.removeFirst();
            }
        }
    }

    @Override
    public void beforeChoice(Boss boss) {
        MorwennaNumbers numbers = MorwennaNumbers.of(boss);
        boolean close =
                fighters(boss).stream()
                        .anyMatch(player -> boss.distanceTo(player) <= numbers.closeRange());
        closeTicks = close ? closeTicks + 1 : Math.max(0, closeTicks - 2);
        float most = (float) (numbers.closeDamageShare() * boss.getMaxHealth());
        harm = Math.max(0, harm - most / FORGET_TICKS);
        if (close && health >= 0) {
            harm += Math.max(0, health - boss.getHealth());
        }
        health = boss.getHealth();
        deadTicks = boss.followers().anyDead() ? deadTicks + 1 : 0;
    }

    @Override
    public void waits(Boss boss) {
        turn(boss, boss.getTarget().position(), 0, SLOW_TURN);
    }

    @Override
    public void weakStarted(Boss boss) {
        if (boss.followers().isReviving()) {
            boss.stopAnimation();
        }
    }

    @Override
    public void reviveEnded(Boss boss, boolean done) {
        deadTicks = 0;
    }

    // What her nuns do

    static NunSettings nuns(Boss boss) {
        return MorwennaNumbers.of(boss).nuns();
    }

    boolean canSlow(LivingEntity player, long now) {
        return now >= slowRest.getOrDefault(player.getUUID(), 0L);
    }

    void slowed(LivingEntity player, long until) {
        slowRest.put(player.getUUID(), until);
    }

    /** Drowned hands that reach out of a marked circle for as long as they hold. */
    void hands(Boss boss, Vec3 middle, double radius, int hold) {
        for (int i = 0; i < 4; i++) {
            double angle = (i + 0.5) * Mth.HALF_PI;
            double out = radius * (i % 2 == 0 ? 0.6 : 0.35);
            BossProp hand =
                    boss.addProp(
                            "hand",
                            middle.add(out * Math.cos(angle), 0, out * Math.sin(angle)),
                            (float) (angle * Mth.RAD_TO_DEG) + 90);
            if (hand != null) {
                hand.play("rise", LeftPool.HAND_RISE_TICKS);
                hand.play("sink", LeftPool.HAND_SINK_TICKS, hold);
                hand.removeAfter(hold + LeftPool.HAND_SINK_TICKS);
            }
        }
    }

    void veiled(VeilThread cast) {
        thread = cast;
    }

    // Orange, as all that she casts: not the blue of soul fire.
    @Override
    public ParticleOptions reviveThread() {
        return ParticleTypes.SMALL_FLAME;
    }

    @Override
    public float damageTaken(Boss boss, float amount) {
        return thread == null || thread.isRemoved() ? amount : amount * (1 - thread.share());
    }

    @Override
    public void reset(Boss boss) {
        pool.reset(boss);
        forgetCrowd();
        health = -1;
        deadTicks = 0;
        slowRest.clear();
        thread = null;
        trails.clear();
        turnOf = 0;
    }

    @Override
    public void save(CompoundTag tag) {
        tag.putInt("dead_ticks", deadTicks);
        tag.putFloat("share", pool.share());
    }

    @Override
    public void load(CompoundTag tag) {
        deadTicks = tag.getInt("dead_ticks");
        pool.setShare(tag.contains("share") ? tag.getFloat("share") : 1);
    }
}
