package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.bolt.Bolt;
import io.github.virtuouz.slop.bosses.bolt.BoltSpec;
import io.github.virtuouz.slop.bosses.bolt.Bolts;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.config.LightningSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Look;
import io.github.virtuouz.slop.bosses.fight.Fight;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Her quick attack. She points a finger, a ring shows on the ground there, and lightning strikes
 * it. One at a time at first, by a wave of the hand on that side. Later several in a row at where
 * players are heading, which she conducts like an orchestra with both hands, each strike cued by
 * the other hand than the one before, and never two waiting for the same player. Whether it is its
 * turn is for {@link CelophaneFight}.
 *
 * <p>The moment a finger arrives is a cue: the tick in which the ring appears. Her clips begin and
 * end with cues and strikes, and are stretched to the time between them. They are made in {@code
 * art/scripts/celophane_lightning.mjs}, which says what each of them shows.
 */
public final class LightningStrikes {
    /** What the names of all her clips for this begin with. */
    static final String CLIPS = "lightning_";

    // How long the clips take, in ticks. The first begins by blending out of how she stands.
    private static final int RAISE = 30 + Look.blendTicks(CLIPS + "wave_right");
    private static final int BEAT = 16;
    private static final int DOWN = 42;
    private static final int CUT = 56;
    // How long a clip's last pose is held if what comes next is late.
    private static final int HOLD = 40;
    // How fast she turns to where she strikes, in degrees a tick, and how quickly she gets there.
    private static final float TURN = 4;
    private static final float TURN_GAIN = 0.25F;
    // Closer to straight ahead than this, either hand will do, and they take turns.
    private static final float AHEAD = 25;
    // A step this long in one tick is not running, so nobody is led by it.
    private static final double JUMP = 1.5;

    private enum Hands {
        HOME,
        /** One of them is on its way to a cue. */
        COMING,
        /** The last one cued is about to strike, and nothing is cued after it. */
        HOLDING,
        SINKING
    }

    @Nullable private LightningSettings override;
    // Those not struck yet, by the player each was aimed at.
    private final Map<UUID, Bolt> pending = new HashMap<>();
    // Where each was a tick ago, and how far they came since the one before.
    private final Map<UUID, Vec3> last = new HashMap<>();
    private final Map<UUID, Vec3> heading = new HashMap<>();
    @Nullable private UUID aimed;
    // Until the next turn's first ring.
    private int wait = -1;
    // Strikes of the current turn that are still to be cast.
    private int left;
    // Whether this turn is a row, aimed ahead of who runs.
    private boolean row;
    // Places given by the command, which go first.
    private final Deque<Vec3> asked = new ArrayDeque<>();

    private int now;
    private Hands hands = Hands.HOME;
    // When the hands are home again.
    private int handsDone;
    // Whether both work, and which one then gives the beat.
    private boolean both;
    private boolean leadRight;
    private boolean first;
    // The hand that points next, or did last, when, and at whom, if not at a place asked for.
    private boolean rightHand;
    private int cue;
    @Nullable private UUID cued;
    // When the last one cast strikes.
    private int falls;
    @Nullable private Vec3 facing;
    private float yaw;
    private float turning;

    public LightningSettings settings() {
        return override != null ? override : BossConfig.get().lightning();
    }

    /** For tests: these numbers in place of the settings file's. */
    public void setSettings(@Nullable LightningSettings settings) {
        override = settings;
        wait = -1;
    }

    /** Her hands are home, so that another move can have them. */
    boolean handsFree() {
        return hands == Hands.HOME;
    }

    /**
     * @param wanted another move waits for her hands: no new turn begins, and they come down. If
     *     they are on their way up already, the strikes they rise for still fall
     */
    void tick(Boss boss, boolean wanted) {
        now++;
        LightningSettings settings = settings();
        List<ServerPlayer> targets =
                boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL);
        follow(targets);
        pending.values().removeIf(bolt -> bolt.struck() || bolt.isRemoved());
        if (!boss.animation().isEmpty() && !boss.animation().startsWith(CLIPS)) {
            // Her cry at the change of phase. What is cast already falls all the same.
            rest();
            return;
        }
        if (wait < 0) {
            wait = ticks(settings.pauseSeconds());
        }
        if (left == 0 && wait > 0) {
            wait--;
        }
        switch (hands) {
            case HOME -> begin(boss, targets, settings, wanted);
            case COMING -> approach(boss, targets, settings);
            case HOLDING -> {
                if (now >= falls) {
                    struck(boss, targets, settings, wanted);
                }
            }
            case SINKING -> {
                if (now >= handsDone) {
                    hands = Hands.HOME;
                }
                begin(boss, targets, settings, wanted);
            }
        }
        face(boss);
    }

    /** Lifts her hands if it is time to, so that the first finger arrives when the pause ends. */
    private void begin(
            Boss boss, List<ServerPlayer> targets, LightningSettings settings, boolean wanted) {
        if (!asked.isEmpty()) {
            if (hands != Hands.HOME) {
                return;
            }
            both = asked.size() > 1;
        } else if (due(targets, settings, wanted) && wait <= RAISE) {
            row = isRow(boss, settings);
            both = row;
            left = row ? settings.volley() : 1;
        } else {
            return;
        }
        first = true;
        plan(targets, RAISE);
        Vec3 at = place(targets, settings);
        rightHand = handFor(boss, at);
        leadRight = rightHand;
        hands = Hands.COMING;
        if (facing == null) {
            yaw = boss.getYRot();
            turning = 0;
        }
        String clip = both ? "upbeat" : boss.getRandom().nextInt(3) == 0 ? "reach" : "wave";
        boss.play(CLIPS + clip + side(rightHand), RAISE + HOLD);
        approach(boss, targets, settings);
    }

    private static boolean due(
            List<ServerPlayer> targets, LightningSettings settings, boolean wanted) {
        return settings.pauseSeconds() > 0 && !wanted && !targets.isEmpty();
    }

    private static boolean isRow(Boss boss, LightningSettings settings) {
        return boss.phase() >= settings.volleyPhase() && settings.volley() > 1;
    }

    /** The hand on the side of a place. Straight ahead it is the other one than last time. */
    private boolean handFor(Boss boss, Vec3 at) {
        float aside = Mth.wrapDegrees(yawTo(boss, at) - boss.getYRot());
        return Math.abs(aside) < AHEAD ? !rightHand : aside > 0;
    }

    /**
     * Whom the next cue is for and when it comes: whoever's turn it is among those for whom no bolt
     * waits by then.
     *
     * @param least the ticks until then at least
     */
    private void plan(List<ServerPlayer> targets, int least) {
        cued = null;
        cue = now + least;
        if (!asked.isEmpty()) {
            for (Bolt bolt : pending.values()) {
                cue = Math.max(cue, free(bolt));
            }
            return;
        }
        int soonest = Integer.MAX_VALUE;
        for (ServerPlayer player : inTurn(targets)) {
            Bolt bolt = pending.get(player.getUUID());
            int ready = bolt == null ? cue : Math.max(cue, free(bolt));
            if (ready < soonest) {
                soonest = ready;
                cued = player.getUUID();
            }
        }
        cue = Math.max(cue, cued == null ? 0 : soonest);
    }

    /** The tick from which nobody waits for a bolt any more. */
    private int free(Bolt bolt) {
        return now + bolt.warnTicks() - bolt.tickCount + 1;
    }

    /** All of them, beginning after the one aimed at last. */
    private List<ServerPlayer> inTurn(List<ServerPlayer> targets) {
        List<ServerPlayer> order = new ArrayList<>(targets);
        order.sort(
                Comparator.comparing((ServerPlayer player) ->
                                aimed != null && player.getUUID().compareTo(aimed) <= 0)
                        .thenComparing(ServerPlayer::getUUID));
        return order;
    }

    /** Where the next cue points now, or null if there is nobody to point at. */
    @Nullable
    private Vec3 place(List<ServerPlayer> targets, LightningSettings settings) {
        if (!asked.isEmpty()) {
            return asked.getFirst();
        }
        ServerPlayer target =
                targets.stream()
                        .filter(player -> player.getUUID().equals(cued))
                        .findFirst()
                        .orElse(null);
        if (target == null) {
            return null;
        }
        Vec3 way = row ? heading.getOrDefault(cued, Vec3.ZERO) : Vec3.ZERO;
        return target.position().add(way.scale(ticks(settings.warningSeconds()) * settings.lead()));
    }

    /** The finger follows whom it is meant for until it arrives, and then the ring appears. */
    private void approach(Boss boss, List<ServerPlayer> targets, LightningSettings settings) {
        Vec3 at = place(targets, settings);
        if (at == null) {
            // Whoever it was is gone: the next one, if there is any.
            int before = cue;
            plan(targets, 0);
            cue = Math.max(cue, before);
            at = place(targets, settings);
        }
        if (at == null) {
            rest();
            boss.stopAnimation();
            return;
        }
        boss.aim(rightHand, at);
        facing = both ? middle(targets, at) : at;
        boolean waits = cued == null ? !pending.isEmpty() : pending.containsKey(cued);
        if (now >= cue && !waits) {
            strike(boss, targets, settings, at);
        }
    }

    private Vec3 middle(List<ServerPlayer> targets, Vec3 at) {
        if (cued == null) {
            return at;
        }
        Vec3 sum = Vec3.ZERO;
        for (ServerPlayer player : targets) {
            sum = sum.add(player.position());
        }
        return sum.scale(1.0 / targets.size());
    }

    /** The ring appears, and her hands go on to what comes next. */
    private void strike(
            Boss boss, List<ServerPlayer> targets, LightningSettings settings, Vec3 at) {
        int warning = ticks(settings.warningSeconds());
        if (cued == null) {
            asked.removeFirst();
        } else {
            aimed = cued;
            left--;
            if (left == 0) {
                double pause = row ? settings.volleyPauseSeconds() : settings.pauseSeconds();
                wait = warning + ticks(pause);
            }
        }
        BoltSpec spec =
                new BoltSpec(
                        "lightning",
                        settings.width(),
                        settings.warningSeconds(),
                        settings.damage());
        Bolt bolt = Bolts.call(boss, at, spec);
        if (bolt != null) {
            pending.put(cued == null ? UUID.randomUUID() : cued, bolt);
            boss.aim(rightHand, bolt.position());
        }
        falls = now + warning;
        boolean more = left > 0 && !targets.isEmpty() || !asked.isEmpty();
        if (!both) {
            hands = Hands.HOLDING;
            stretch(boss, "hold" + side(rightHand), warning);
        } else if (more) {
            plan(targets, Math.max(1, ticks(settings.gapSeconds())));
            String clip = first ? "open" : rightHand == leadRight ? "sweep" : "cross";
            first = false;
            rightHand = !rightHand;
            stretch(boss, clip + side(leadRight), cue - now);
        } else {
            left = 0;
            hands = Hands.HOLDING;
            stretch(boss, "last" + side(leadRight) + struckBy(), warning);
        }
    }

    /** The last one strikes: her hands come home, or point anew if that wouldn't be worth it. */
    private void struck(
            Boss boss, List<ServerPlayer> targets, LightningSettings settings, boolean wanted) {
        if (!both) {
            boolean soon =
                    due(targets, settings, wanted) && !isRow(boss, settings) && wait < DOWN + RAISE;
            if (left > 0 || soon || !asked.isEmpty()) {
                if (left == 0 && asked.isEmpty()) {
                    row = false;
                    left = 1;
                }
                plan(targets, Math.max(BEAT, left > 0 ? wait : 0));
                hands = Hands.COMING;
                stretch(boss, "again" + side(rightHand), cue - now);
                return;
            }
        }
        int time = both ? CUT : DOWN;
        hands = Hands.SINKING;
        handsDone = now + time + 1;
        facing = null;
        String clip = both ? "cut" + side(leadRight) + struckBy() : "down" + side(rightHand);
        boss.play(CLIPS + clip, time + 1);
    }

    /** Of the clips for the end of a row: which of the two hands had the last strike. */
    private String struckBy() {
        return rightHand == leadRight ? "_beat" : "_other";
    }

    private static String side(boolean right) {
        return right ? "_right" : "_left";
    }

    /** Plays a clip made for a beat in the time there is. */
    private static void stretch(Boss boss, String clip, int time) {
        boss.play(CLIPS + clip, time + HOLD, (float) BEAT / Math.max(1, time));
    }

    /** So many strikes at a place, one after the other, whoever's turn it is: for the command. */
    void ask(Vec3 at, int count) {
        for (int i = 0; i < count; i++) {
            asked.add(at);
        }
    }

    /** She turns to where she strikes, as slowly as someone of her size does. */
    private void face(Boss boss) {
        if (facing == null) {
            return;
        }
        if (facing.subtract(boss.position()).horizontalDistanceSqr() >= 1) {
            float goal = yawTo(boss, facing);
            float wish = Mth.clamp(Mth.wrapDegrees(goal - yaw) * 0.15F, -TURN, TURN);
            turning += (wish - turning) * TURN_GAIN;
            yaw = Mth.wrapDegrees(yaw + turning);
        }
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
    }

    private static float yawTo(Boss boss, Vec3 at) {
        Vec3 way = at.subtract(boss.position());
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
    }

    private void follow(List<ServerPlayer> targets) {
        heading.clear();
        Map<UUID, Vec3> now = new HashMap<>();
        for (ServerPlayer player : targets) {
            Vec3 at = player.position();
            Vec3 before = last.get(player.getUUID());
            if (before != null) {
                Vec3 step = at.subtract(before).multiply(1, 0, 1);
                if (step.lengthSqr() <= JUMP * JUMP) {
                    heading.put(player.getUUID(), step);
                }
            }
            now.put(player.getUUID(), at);
        }
        last.clear();
        last.putAll(now);
    }

    /** It isn't its turn: what waits to strike is gone, and it starts over. */
    void stop(Boss boss) {
        pending.values().stream().filter(bolt -> !bolt.struck()).forEach(Bolt::discard);
        pending.clear();
        last.clear();
        asked.clear();
        wait = -1;
        rest();
        if (boss.animation().startsWith(CLIPS)) {
            boss.stopAnimation();
        }
    }

    /** Her hands belong to something else now. The model blends out of wherever they are. */
    private void rest() {
        hands = Hands.HOME;
        left = 0;
        facing = null;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }
}
