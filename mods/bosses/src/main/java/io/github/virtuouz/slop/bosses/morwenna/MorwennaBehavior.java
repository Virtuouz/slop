package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.follower.Followers;
import io.github.virtuouz.slop.bosses.pillar.Pillar;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Morwenna's fight. She is slow and solemn, never chases, and takes the ground from the players.
 *
 * <p><b>The dance.</b> She lifts her arms, then waves one hand after the other in a steady beat,
 * and each wave calls a pillar. Everything is counted in the server's ticks, and the animation is
 * started anew with each pair of waves, so that hand and pillar stay together when the server lags.
 */
public final class MorwennaBehavior extends BossBehavior {
    private enum Move {
        NONE,
        DANCE_START,
        DANCE,
        DANCE_END,
        RECOVER,
        RAISE,
        RAISED
    }

    // The lengths of her animations, and when both hands are up in the last one.
    private static final int START_TICKS = 20;
    private static final int END_TICKS = 24;
    private static final int RING_TICK = 7;
    // The loop dance has a wave of each hand, made for this beat.
    private static final int MADE_BEAT = 16;
    // From this phase on the beat quickens and each wave calls two.
    static final int LATE_PHASE = 2;
    private static final float TURN = 3;
    private static final float SLOW_TURN = 2;
    // Where someone is heading is taken from the last moments, and no farther than this.
    private static final int TRAIL = 6;
    // In so long, the damage done to her up close is forgotten.
    private static final int FORGET_TICKS = 100;
    private static final double LEAD = 8;
    // Raising a nun: the stoop and the last heave, and the loop between them, which is begun anew
    // as often as needed.
    private static final int STOOP_TICKS = 12;
    private static final int HEAVE_TICKS = 6;
    private static final int RAISING_LOOP_TICKS = 32;
    // The drowned hands of the chain.
    private static final int HAND_RISE_TICKS = 28;
    private static final int HAND_SINK_TICKS = 20;

    private Move move = Move.NONE;
    private int tick;
    // The closing ring alone, drawn in close: her answer when she can't leave.
    private boolean answering;
    private int cycle;
    private int cycles;
    private int beat = MADE_BEAT;
    private int pause = -1;
    private int turnOf;
    private final List<Pillar> pillars = new ArrayList<>();
    private final Map<UUID, Deque<Vec3>> trails = new HashMap<>();
    // Whose next pillar goes where they are heading, and not where they are.
    private final Set<UUID> ahead = new HashSet<>();
    // How long a nun has lain dead.
    private int deadTicks;
    @Nullable private VeilThread thread;
    // Until when each player can't be slowed again.
    private final Map<UUID, Long> slowRest = new HashMap<>();
    private final Teleport teleport = new Teleport();
    private int teleportPause;
    // How long someone has been close, and what she lost to them lately.
    private int closeTicks;
    private float harm;
    private float health = -1;
    @Nullable private MorwennaConfig testConfig;

    private MorwennaConfig config() {
        return testConfig != null ? testConfig : BossConfig.get().morwenna();
    }

    /** Other numbers than the config's, for this one. For tests. */
    public void setConfig(@Nullable MorwennaConfig config) {
        testConfig = config;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    public boolean isDancing() {
        return move == Move.DANCE_START || move == Move.DANCE || move == Move.DANCE_END;
    }

    @Override
    public boolean chases(Boss boss) {
        return false;
    }

    @Override
    public boolean perform(Boss boss, String name) {
        if (move != Move.NONE || teleport.isMoving() || !free(boss)) {
            return false;
        }
        if (name.equals("dance")) {
            startDance(boss);
            return true;
        }
        if (name.equals("revive")) {
            return startRaising(boss);
        }
        return name.equals("teleport") && startTeleport(boss, fighters(boss));
    }

    NunSettings nuns() {
        return config().nuns();
    }

    // What her nuns do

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
                hand.play("rise", HAND_RISE_TICKS);
                hand.play("sink", HAND_SINK_TICKS, hold);
                hand.removeAfter(hold + HAND_SINK_TICKS);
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

    // Raising them

    /** Stoops over a fallen cloak, if one can be raised now. In the last phase, all of them. */
    private boolean startRaising(Boss boss) {
        Followers troop = boss.followers();
        if (!(late(boss) ? troop.reviveAll() : troop.revive())) {
            return false;
        }
        move = Move.RAISE;
        tick = 0;
        boss.play("revive_start", STOOP_TICKS);
        return true;
    }

    private void raising(Boss boss) {
        tick++;
        Followers troop = boss.followers();
        List<Follower> cloaks = troop.reviving();
        if (!cloaks.isEmpty()) {
            turn(boss, yawTo(boss, cloaks.get(0).position()), TURN);
        }
        int left = troop.reviveLeft();
        if (left == HEAVE_TICKS) {
            boss.play("revive_end", 2 * HEAVE_TICKS);
        } else if (left > HEAVE_TICKS
                && tick >= STOOP_TICKS
                && (tick - STOOP_TICKS) % RAISING_LOOP_TICKS == 0) {
            boss.play("revive", RAISING_LOOP_TICKS);
        }
    }

    @Override
    public void reviveEnded(Boss boss, boolean done) {
        deadTicks = 0;
        if (move != Move.RAISE) {
            return;
        }
        if (done) {
            // Her hands are still coming down.
            move = Move.RAISED;
            tick = 0;
        } else {
            boss.stopAnimation();
            move = Move.NONE;
        }
    }

    private static boolean free(Boss boss) {
        return boss.isAlive() && !boss.isArriving() && !boss.isWeak() && !boss.isGone();
    }

    @Override
    public void tick(Boss boss) {
        List<ServerPlayer> fighters = fighters(boss);
        follow(fighters);
        if (boss.isArriving()) {
            return;
        }
        DanceSettings dance = config().dance();
        if (pause < 0) {
            pause = ticks(dance.firstSeconds());
        }
        // Also the pool she left behind, whatever she does now.
        teleport.tick(boss, config().teleport(), fighters);
        crowding(boss, fighters);
        deadTicks = boss.followers().anyDead() ? deadTicks + 1 : 0;
        if (teleport.isMoving()) {
            return;
        }
        // Also one that a restart interrupted.
        if (move == Move.NONE && boss.followers().isReviving()) {
            move = Move.RAISE;
            tick = 0;
        }
        if (isDancing()) {
            boss.followers().hold(2);
        }
        switch (move) {
            case NONE -> wait(boss, dance, fighters);
            case DANCE_START -> {
                sway(boss, fighters, true);
                if (++tick >= START_TICKS) {
                    cycle = 0;
                    startCycle(boss);
                }
            }
            case DANCE -> step(boss, fighters);
            case DANCE_END -> {
                if (tick == RING_TICK) {
                    if (answering) {
                        closeRing(boss);
                    } else {
                        ring(boss);
                    }
                }
                if (++tick >= END_TICKS) {
                    move = answering ? Move.NONE : Move.RECOVER;
                    tick = 0;
                }
            }
            case RAISE -> raising(boss);
            case RAISED -> {
                if (++tick >= HEAVE_TICKS) {
                    move = Move.NONE;
                }
            }
            case RECOVER -> {
                if (++tick >= ticks(dance.recoverySeconds())) {
                    move = Move.NONE;
                    pause = ticks(dance.pauseSeconds());
                }
            }
        }
    }

    private static List<ServerPlayer> fighters(Boss boss) {
        return boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL);
    }

    /** Keeps count of what makes her leave. */
    private void crowding(Boss boss, List<ServerPlayer> fighters) {
        TeleportSettings settings = config().teleport();
        boolean close =
                fighters.stream()
                        .anyMatch(player -> boss.distanceTo(player) <= settings.closeRange());
        closeTicks = close ? closeTicks + 1 : Math.max(0, closeTicks - 2);
        float most = (float) (settings.closeDamageShare() * boss.getMaxHealth());
        harm = Math.max(0, harm - most / FORGET_TICKS);
        if (close && health >= 0) {
            harm += Math.max(0, health - boss.getHealth());
        }
        health = boss.getHealth();
        if (teleportPause > 0) {
            teleportPause--;
        }
    }

    private boolean wantsToLeave(Boss boss) {
        TeleportSettings settings = config().teleport();
        return teleportPause == 0
                && (closeTicks >= ticks(settings.closeSeconds())
                        || harm >= settings.closeDamageShare() * boss.getMaxHealth());
    }

    private boolean startTeleport(Boss boss, List<ServerPlayer> fighters) {
        TeleportSettings settings = config().teleport();
        boolean started = teleport.start(boss, settings, fighters);
        // Without a place to go, she asks again in a while and not every tick.
        teleportPause = started ? ticks(settings.pauseSeconds()) : 0;
        if (started) {
            closeTicks = 0;
            harm = 0;
        }
        return started;
    }

    private void wait(Boss boss, DanceSettings dance, List<ServerPlayer> fighters) {
        if (pause > 0) {
            pause--;
        }
        LivingEntity target = boss.getTarget();
        if (target == null || !free(boss)) {
            return;
        }
        if (wantsToLeave(boss)) {
            if (!startTeleport(boss, fighters)) {
                answer(boss);
            }
            return;
        }
        if (deadTicks >= ticks(nuns().reviveDelaySeconds()) && startRaising(boss)) {
            return;
        }
        if (pause == 0 && boss.distanceTo(target) <= dance.range()) {
            startDance(boss);
        } else {
            turn(boss, yawTo(boss, target.position()), SLOW_TURN);
        }
    }

    /** Nowhere to go, so that standing by her is made unsafe in another way. */
    private void answer(Boss boss) {
        move = Move.DANCE_END;
        answering = true;
        tick = 0;
        closeTicks = 0;
        harm = 0;
        teleportPause = ticks(config().teleport().answerPauseSeconds());
        pillars.clear();
        boss.play("dance_end", END_TICKS);
        boss.followers().hold(2);
    }

    /** Pillars at her feet and in two rings around them. */
    private void closeRing(Boss boss) {
        double near = config().teleport().answerRadius() * boss.getScale();
        call(boss, boss.position());
        circle(boss, near, 8);
        circle(boss, near + 2 * boss.getScale(), 13);
    }

    private void startDance(Boss boss) {
        answering = false;
        DanceSettings dance = config().dance();
        move = Move.DANCE_START;
        tick = 0;
        cycles = (int) Math.max(1, Math.round(dance.seconds() / (2 * dance.beatSeconds())));
        pillars.clear();
        ahead.clear();
        boss.play("dance_start", START_TICKS);
        boss.followers().hold(2);
    }

    private boolean late(Boss boss) {
        return boss.phase() >= LATE_PHASE;
    }

    /** Two waves, and the loop of the animation from its start. */
    private void startCycle(Boss boss) {
        DanceSettings dance = config().dance();
        double seconds = dance.beatSeconds();
        if (late(boss) && cycles > 1) {
            seconds = Mth.lerp((double) cycle / (cycles - 1), seconds, dance.fastBeatSeconds());
        }
        beat = Math.max(1, ticks(seconds));
        move = Move.DANCE;
        tick = 0;
        // A little longer than the cycle, so that it holds rather than drops if anything is late.
        boss.play("dance", 2 * beat + 4, (float) MADE_BEAT / beat);
    }

    private void step(Boss boss, List<ServerPlayer> fighters) {
        // Ticks since the loop started.
        tick++;
        boolean left = tick <= beat / 2 || tick > beat / 2 + beat;
        sway(boss, fighters, left);
        // The left hand is up half a beat in, the right one a beat later.
        if (tick == beat / 2 || tick == beat / 2 + beat) {
            wave(boss, fighters);
        }
        if (tick >= 2 * beat) {
            if (++cycle < cycles) {
                startCycle(boss);
            } else {
                move = Move.DANCE_END;
                tick = 0;
                boss.play("dance_end", END_TICKS);
            }
        }
    }

    /** She turns a little aside, so that her next target is on the side of the waving hand. */
    private void sway(Boss boss, List<ServerPlayer> fighters, boolean left) {
        if (fighters.isEmpty()) {
            return;
        }
        Vec3 next = fighters.get(turnOf % fighters.size()).position();
        double aside = config().dance().swayDegrees();
        // Turned to her right, the target is on her left.
        turn(boss, yawTo(boss, next) + (float) (left ? aside : -aside), TURN);
    }

    private static float yawTo(Boss boss, Vec3 at) {
        Vec3 to = at.subtract(boss.position());
        return (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
    }

    private static void turn(Boss boss, float goal, float step) {
        float yaw = Mth.approachDegrees(boss.getYRot(), goal, step);
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        Vec3 before = boss.getEyePosition().add(Vec3.directionFromRotation(0, yaw).scale(8));
        boss.getLookControl().setLookAt(before.x, before.y, before.z, 10, 40);
    }

    /** One pillar, or two late in the fight, going around among the fighters. */
    private void wave(Boss boss, List<ServerPlayer> fighters) {
        if (fighters.isEmpty()) {
            return;
        }
        int count = late(boss) ? 2 : 1;
        for (int i = 0; i < count; i++) {
            ServerPlayer player = fighters.get(turnOf % fighters.size());
            // Nobody is aimed at twice by one wave: one too many goes down near someone.
            if (i < fighters.size()) {
                turnOf++;
                call(boss, aim(player));
            } else {
                double angle = boss.getRandom().nextDouble() * Mth.TWO_PI;
                double away = 3 + 2 * boss.getRandom().nextDouble();
                call(
                        boss,
                        player.position().add(away * Math.cos(angle), 0, away * Math.sin(angle)));
            }
        }
    }

    /** In turn where someone is and where they are heading. */
    private Vec3 aim(ServerPlayer player) {
        boolean heading = ahead.contains(player.getUUID());
        if (!ahead.remove(player.getUUID())) {
            ahead.add(player.getUUID());
        }
        Deque<Vec3> trail = trails.get(player.getUUID());
        if (!heading || trail == null || trail.size() < 2) {
            return player.position();
        }
        Vec3 moved = trail.getLast().subtract(trail.getFirst());
        Vec3 lead = new Vec3(moved.x, 0, moved.z).scale((double) beat / (trail.size() - 1));
        if (lead.length() > LEAD) {
            lead = lead.normalize().scale(LEAD);
        }
        return player.position().add(lead);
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

    private void call(Boss boss, Vec3 at) {
        Pillar pillar = Pillars.call(boss, at, config().dance().pillar().warned(beat / 20.0));
        if (pillar != null) {
            pillars.removeIf(Pillar::isRemoved);
            pillars.add(pillar);
        }
    }

    private void ring(Boss boss) {
        DanceSettings dance = config().dance();
        circle(boss, dance.ringRadius() * boss.getScale(), dance.ringPillars());
    }

    private void circle(Boss boss, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double angle = i * Mth.TWO_PI / count;
            call(boss, boss.position().add(radius * Math.cos(angle), 0, radius * Math.sin(angle)));
        }
    }

    /** Breaks off what she is doing, with the pillars that are still there. */
    private void stop(Boss boss) {
        if (move == Move.NONE) {
            return;
        }
        if (move == Move.RAISE || move == Move.RAISED) {
            boss.stopAnimation();
        } else {
            if (isDancing()) {
                boss.stopAnimation();
                pillars.forEach(Pillar::discard);
            }
            if (!answering) {
                pause = ticks(config().dance().pauseSeconds());
            }
        }
        pillars.clear();
        move = Move.NONE;
    }

    @Override
    public void weakStarted(Boss boss) {
        teleport.cancel(boss, config().teleport());
        stop(boss);
    }

    @Override
    public void died(Boss boss) {
        teleport.stop();
        stop(boss);
    }

    @Override
    public void reset(Boss boss) {
        teleport.reset(boss);
        stop(boss);
        teleportPause = 0;
        closeTicks = 0;
        harm = 0;
        health = -1;
        deadTicks = 0;
        slowRest.clear();
        thread = null;
        trails.clear();
        pause = -1;
        turnOf = 0;
    }

    // A dance isn't taken up again after a restart, only the wait for the next one.
    @Override
    public void save(CompoundTag tag) {
        tag.putInt(
                "dance_pause",
                isDancing() || move == Move.RECOVER
                        ? ticks(config().dance().pauseSeconds())
                        : pause);
        tag.putInt("dead_ticks", deadTicks);
        tag.putInt("teleport_pause", teleportPause);
        teleport.save(tag, config().teleport());
    }

    @Override
    public void load(CompoundTag tag) {
        pause = tag.contains("dance_pause") ? tag.getInt("dance_pause") : -1;
        teleportPause = tag.getInt("teleport_pause");
        deadTicks = tag.getInt("dead_ticks");
        teleport.load(tag);
    }
}
