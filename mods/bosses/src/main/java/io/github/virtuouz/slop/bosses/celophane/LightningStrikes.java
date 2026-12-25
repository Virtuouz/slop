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
 * Her quick attack. She lifts a hand, a ring shows on the ground, and lightning strikes there. One
 * at a time at first, later several in a row at where players are heading, one hand handing over to
 * the other, and never two waiting for the same player. Whether it is its turn is for {@link
 * CelophaneFight}.
 *
 * <p>Only the bolts are quick. Her hands go up before the first ring and home after the last
 * strike, and between two strikes the clip of the next begins where the last one ended, stretched
 * to end with the bolt. The clips are made in {@code art/scripts/celophane_lightning.mjs}.
 */
public final class LightningStrikes {
    /** What the names of all her clips for this begin with. */
    static final String CLIPS = "lightning_";

    // How long the clips take, in ticks. The raise begins by blending out of how she stands.
    private static final int RAISE = 30 + Look.blendTicks(CLIPS + "raise");
    private static final int BEAT = 16;
    private static final int DOWN = 42;
    // How long a clip's last pose is held if what comes next is late.
    private static final int HOLD = 40;
    // How fast she turns to where she strikes, in degrees a tick, and how quickly she gets there.
    private static final float TURN = 4;
    private static final float TURN_GAIN = 0.25F;
    // A step this long in one tick is not running, so nobody is led by it.
    private static final double JUMP = 1.5;

    private enum Hands {
        HOME,
        RISING,
        UP,
        SINKING
    }

    @Nullable private LightningSettings override;
    // Those not struck yet, by the player each was aimed at.
    private final Map<UUID, Bolt> pending = new HashMap<>();
    // Where each was a tick ago, and how far they came since the one before.
    private final Map<UUID, Vec3> last = new HashMap<>();
    private final Map<UUID, Vec3> heading = new HashMap<>();
    @Nullable private UUID aimed;
    private int wait = -1;
    private int gap;
    // Strikes of the current turn that are still to be cast.
    private int left;
    // Places given by the command, which go first.
    private final Deque<Vec3> asked = new ArrayDeque<>();

    private int now;
    private Hands hands = Hands.HOME;
    // When the hands are up or home.
    private int handsDone;
    // The hand of the clip that plays now, or played last.
    private boolean rightHand;
    // The tick at whose strike the clip of now ends, or -1 when none has begun since they rose.
    private int beatEnds = -1;
    // Whether that strike is cast already, or only expected.
    private boolean beatCast;
    // When the strikes after it fall.
    private final Deque<Integer> strikes = new ArrayDeque<>();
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
            left = 0;
            return;
        }
        if (settings.pauseSeconds() > 0 && asked.isEmpty()) {
            turn(boss, targets, settings, wanted);
        }
        if (!asked.isEmpty()) {
            if (hands == Hands.HOME) {
                raise(boss, asked.getFirst());
            } else if (hands == Hands.UP && pending.isEmpty()) {
                cast(boss, UUID.randomUUID(), asked.removeFirst(), settings);
            }
        }
        conduct(boss, settings, !targets.isEmpty(), wanted);
        face(boss);
    }

    private void turn(
            Boss boss, List<ServerPlayer> targets, LightningSettings settings, boolean wanted) {
        if (wait < 0) {
            wait = ticks(settings.pauseSeconds());
        }
        if (left == 0) {
            if (wait > 0) {
                wait--;
            }
            boolean risen = hands != Hands.HOME && beatEnds < 0;
            if (targets.isEmpty() || wanted && !risen) {
                return;
            }
            if (hands == Hands.HOME && wait <= RAISE) {
                ServerPlayer first = next(targets);
                if (first != null) {
                    raise(boss, first.position());
                }
            }
            if (wait > 0 || hands != Hands.UP) {
                return;
            }
            left = boss.phase() >= settings.volleyPhase() ? settings.volley() : 1;
            gap = 0;
        }
        if (targets.isEmpty()) {
            left = 0;
        } else if (gap > 0) {
            gap--;
        } else {
            strike(boss, targets, settings);
        }
    }

    private void raise(Boss boss, Vec3 toward) {
        rightHand = !rightHand;
        hands = Hands.RISING;
        handsDone = now + RAISE;
        beatEnds = -1;
        if (facing == null) {
            yaw = boss.getYRot();
            turning = 0;
        }
        facing = toward;
        play(boss, "raise", RAISE + HOLD, 1);
    }

    /** Has her hands do what the strikes ask for. */
    private void conduct(Boss boss, LightningSettings settings, boolean anyone, boolean wanted) {
        if (hands == Hands.RISING && now >= handsDone) {
            hands = Hands.UP;
        } else if (hands == Hands.SINKING && now >= handsDone) {
            hands = Hands.HOME;
        }
        if (hands != Hands.UP || now < beatEnds) {
            return;
        }
        boolean first = beatEnds < 0;
        int next = nextStrike(settings, anyone && !wanted);
        if (next >= 0) {
            if (!first) {
                rightHand = !rightHand;
            }
            beatCast = !strikes.isEmpty();
            if (beatCast) {
                strikes.removeFirst();
            }
            beatEnds = next;
            int time = Math.max(1, next - now);
            play(boss, first ? "first" : "pass", time + HOLD, (float) BEAT / time);
        } else if (first) {
            // Nobody is left to strike. Only waiting for the first ring is no reason to give up.
            if (!anyone && left == 0 && asked.isEmpty()) {
                rest();
                boss.stopAnimation();
            }
        } else {
            hands = Hands.SINKING;
            handsDone = now + DOWN + 1;
            facing = null;
            play(boss, "down", DOWN + 1, 1);
        }
    }

    /**
     * The tick of the strike the next clip is for, or -1 if her hands should come down. Unless it
     * is cast already it is a guess, so that the clip can begin at once and nothing stands still.
     */
    private int nextStrike(LightningSettings settings, boolean goesOn) {
        if (!strikes.isEmpty()) {
            return strikes.getFirst();
        }
        if (beatEnds < 0) {
            return -1;
        }
        int warning = ticks(settings.warningSeconds());
        if (left > 0 || !asked.isEmpty()) {
            return now + Math.max(1, gap) + warning;
        }
        // Too short a pause to bring them home and lift them again: they stay up, and move slowly.
        boolean stay = goesOn && settings.pauseSeconds() > 0 && wait < DOWN + RAISE;
        return stay ? now + Math.max(1, wait) + warning : -1;
    }

    private void play(Boss boss, String clip, int ticks, float pace) {
        boss.play(CLIPS + clip + (rightHand ? "_right" : "_left"), ticks, pace);
    }

    private void strike(Boss boss, List<ServerPlayer> targets, LightningSettings settings) {
        ServerPlayer target = next(targets);
        if (target == null) {
            return;
        }
        boolean row = boss.phase() >= settings.volleyPhase() && settings.volley() > 1;
        Vec3 at = target.position();
        if (row) {
            Vec3 way = heading.getOrDefault(target.getUUID(), Vec3.ZERO);
            at = at.add(way.scale(ticks(settings.warningSeconds()) * settings.lead()));
        }
        aimed = target.getUUID();
        left--;
        gap = ticks(settings.gapSeconds()) - 1;
        cast(boss, target.getUUID(), at, settings);
        if (left == 0) {
            double pause = row ? settings.volleyPauseSeconds() : settings.pauseSeconds();
            wait = ticks(settings.warningSeconds()) + ticks(pause);
        }
    }

    /** So many strikes at a place, one after the other, whoever's turn it is: for the command. */
    void ask(Vec3 at, int count) {
        for (int i = 0; i < count; i++) {
            asked.add(at);
        }
    }

    private void cast(Boss boss, UUID waiting, Vec3 at, LightningSettings settings) {
        BoltSpec spec =
                new BoltSpec(
                        "lightning",
                        settings.width(),
                        settings.warningSeconds(),
                        settings.damage());
        Bolt bolt = Bolts.call(boss, at, spec);
        if (bolt != null) {
            pending.put(waiting, bolt);
            facing = bolt.position();
            int falls = now + bolt.warnTicks();
            if (now < beatEnds && !beatCast) {
                // The clip that was begun for it.
                beatCast = true;
                beatEnds = falls;
            } else {
                strikes.add(falls);
            }
        }
    }

    /** She turns to where she strikes, as slowly as someone of her size does. */
    private void face(Boss boss) {
        if (facing == null) {
            return;
        }
        Vec3 way = facing.subtract(boss.position());
        if (way.horizontalDistanceSqr() >= 1) {
            float goal = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
            float wish = Mth.clamp(Mth.wrapDegrees(goal - yaw) * 0.15F, -TURN, TURN);
            turning += (wish - turning) * TURN_GAIN;
            yaw = Mth.wrapDegrees(yaw + turning);
        }
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
    }

    /** The next after the one aimed at last, out of those no bolt is waiting for. */
    @Nullable
    private ServerPlayer next(List<ServerPlayer> targets) {
        List<ServerPlayer> free = new ArrayList<>(targets);
        free.removeIf(player -> pending.containsKey(player.getUUID()));
        free.sort(Comparator.comparing(ServerPlayer::getUUID));
        return free.stream()
                .filter(player -> aimed != null && player.getUUID().compareTo(aimed) > 0)
                .findFirst()
                .orElse(free.isEmpty() ? null : free.getFirst());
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
        left = 0;
        wait = -1;
        rest();
        if (boss.animation().startsWith(CLIPS)) {
            boss.stopAnimation();
        }
    }

    /** Her hands belong to something else now. The model blends out of wherever they are. */
    private void rest() {
        hands = Hands.HOME;
        beatEnds = -1;
        strikes.clear();
        facing = null;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }
}
