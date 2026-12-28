package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.bolt.Bolt;
import io.github.virtuouz.slop.bosses.bolt.BoltSpec;
import io.github.virtuouz.slop.bosses.bolt.Bolts;
import io.github.virtuouz.slop.bosses.config.LightningSettings;
import io.github.virtuouz.slop.bosses.entity.Look;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Her quick attack. A ring shows on the ground, and in the time until lightning strikes there, her
 * hand is carried up from below, palm up, and offers the strike with a finger. One at a time at
 * first, by the hand on that side. Later several in a row at where players are heading, which she
 * conducts like an orchestra: one hand calls every strike, the other keeps the beat. Two never wait
 * for the same player.
 *
 * <p>Her clips join at rings and strikes and are stretched to the time between them. In a row they
 * go from strike to strike, for with several players the next ring shows before the last strike.
 * They are made in {@code art/scripts/celophane_lightning.mjs}, which says what each of them shows.
 *
 * <p>It lets go once the last one has struck, and her hands sink by themselves. The next one can
 * take them on their way, but nothing else.
 */
final class LightningAttack extends Attack<LightningAttack.Numbers> {
    /**
     * @param warningSeconds from the first sign to the strike
     * @param width of the ring and of what it hurts, in blocks
     * @param damage of one strike, before armor
     * @param strikes how many she casts in a row
     * @param gapSeconds at least between two strikes of a row
     * @param lead how far ahead of a running player a strike of a row is aimed: 1 is where they are
     *     when it lands if they go on, 0 where they are now
     */
    record Numbers(
            double warningSeconds,
            double width,
            double damage,
            int strikes,
            double gapSeconds,
            double lead) {
        private static final Numbers USUAL = usual(LightningSettings.DEFAULT);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warning_seconds", 0.2, 10, USUAL.warningSeconds)
                                                .forGetter(Numbers::warningSeconds),
                                        number("width", 0.5, 16, USUAL.width)
                                                .forGetter(Numbers::width),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        Settings.setting(
                                                        "strikes",
                                                        Codec.intRange(1, 20),
                                                        USUAL.strikes)
                                                .forGetter(Numbers::strikes),
                                        number("gap_seconds", 0, 10, USUAL.gapSeconds)
                                                .forGetter(Numbers::gapSeconds),
                                        number("lead", 0, 3, USUAL.lead).forGetter(Numbers::lead))
                                .apply(i, Numbers::new));

        private static Numbers usual(LightningSettings old) {
            return new Numbers(
                    old.warningSeconds(),
                    old.width(),
                    old.damage(),
                    1,
                    old.gapSeconds(),
                    old.lead());
        }

        private static com.mojang.serialization.MapCodec<Double> number(
                String name, double min, double max, double usual) {
            return Settings.setting(name, Codec.doubleRange(min, max), usual);
        }
    }

    /** What the names of all her clips for this begin with. */
    static final String CLIPS = "lightning_";

    /** Her hands, which sink for a while after she could do something else. */
    static final String HANDS = "hands";

    // How long the clips take, in ticks. The first begins by blending out of how she stands.
    static final int RAISE = 30 + Look.blendTicks(CLIPS + "wave_right");
    private static final int BEAT = 16;
    private static final int DOWN = 42;
    private static final int FADE = 72;
    // How long a clip's last pose is held if what comes next is late.
    private static final int HOLD = 40;
    // How fast she turns to where she strikes, in degrees a tick, and how quickly she gets there.
    private static final float TURN = 4;
    private static final float TURN_GAIN = 0.25F;
    // Closer to straight ahead than this, either hand will do, and they take turns.
    private static final float AHEAD = 25;
    // So far over to her other side a hand points.
    private static final float ACROSS = 8;
    // Her hand points at nothing nearer than this, in blocks: it would hang down.
    private static final double NEAREST = 34;

    /** Where and in which tick a strike falls. */
    private record Ring(Vec3 at, int falls) {}

    private enum Hands {
        /** There is a ring to come. */
        COMING,
        /** The last ring of the turn shows, and is not struck yet. */
        HOLDING,
        SINKING,
        /** They are home, or something else took them. */
        HOME
    }

    private final CelophaneFight fight = (CelophaneFight) boss.behavior();
    private final LightningStrikes hers = fight.lightning();
    private Hands hands = Hands.COMING;
    // Strikes that are still to be cast.
    private int left;
    // Whether this is a row, aimed ahead of who runs.
    private boolean row;
    // Whether both hands work, as they do for a row.
    private boolean both;
    // The hand that calls the strikes.
    private boolean rightHand;
    // When the last ring that shows is struck, and when her hands are home again.
    private int lastFalls;
    private int handsDone;
    // From the last strike to the next first ring. While her hand goes round it is the last one's.
    private int pause;
    // The next ring: when, and for whom, if not at a place asked for.
    private int cue;
    @Nullable private UUID cued;
    // The rings that show, in the order in which they are struck.
    private final Deque<Ring> rings = new ArrayDeque<>();
    // In a row, whether the lift to its first strike has begun, whether the last strike was the
    // outer one, and whether her last lift has begun.
    private boolean risen;
    private boolean outside = true;
    private boolean lastLift;
    // When the hand, having struck, turns to the next place.
    private int turns;
    @Nullable private Vec3 facing;
    private float yaw = boss.getYRot();
    private float turning;

    LightningAttack(Start<Numbers> start) {
        super(start);
    }

    /** Her hands rise, so that the first ring shows when the pause ends. */
    @Override
    protected boolean begin() {
        List<ServerPlayer> targets = CelophaneFight.fighters(boss);
        if (targets.isEmpty() && hers.asked().isEmpty() && isOrdered()) {
            // An operator who isn't in the fight wants to see it.
            List<LivingEntity> near = everyone();
            if (!near.isEmpty()) {
                hers.ask(near.getFirst().position(), settings.strikes());
            }
        }
        if (!hers.asked().isEmpty()) {
            both = hers.asked().size() > 1;
        } else if (targets.isEmpty()) {
            return false;
        } else {
            row = settings.strikes() > 1;
            both = row;
            left = settings.strikes();
        }
        plan(targets, RAISE);
        rightHand = handFor(place(targets));
        hers.takeHand(rightHand);
        String clip = both ? "upbeat" : boss.getRandom().nextInt(3) == 0 ? "reach" : "wave";
        boss.play(CLIPS + clip + side(), RAISE + HOLD);
        approach(targets);
        face();
        return true;
    }

    @Override
    protected void act() {
        List<ServerPlayer> targets = CelophaneFight.fighters(boss);
        if (hands == Hands.HOME) {
            // What is cast already falls all the same.
            if (hers.pending().isEmpty()) {
                finish();
            }
            return;
        }
        if (fight.isOccupied(boss)) {
            // Her cry at the change of phase.
            goHome();
            return;
        }
        if (both && hands != Hands.SINKING) {
            conduct();
        }
        switch (hands) {
            case COMING -> approach(targets);
            case HOLDING -> {
                if (tick >= lastFalls) {
                    struck(targets);
                }
            }
            case SINKING -> {
                if (!isFree()) {
                    letGoFor(pause, HANDS);
                }
                if (tick > handsDone) {
                    finish();
                }
            }
            case HOME -> {}
        }
        face();
    }

    /**
     * Her hands belong to something else now. The model blends out of wherever they are. The next
     * strikes come when they would have, but for the time that this takes.
     */
    private void goHome() {
        if (!isFree()) {
            letGoFor(hands == Hands.HOLDING ? lastFalls - tick + pause + 1 : pause);
        } else {
            letGo();
        }
        hands = Hands.HOME;
        facing = null;
    }

    @Override
    protected void ended(Ending ending) {
        // Without a cue it has never begun.
        if (ending != Ending.WHOLE && cue > 0) {
            if (ending == Ending.UNLOADED) {
                hers.leave(level.getServer());
            } else {
                hers.drop();
            }
            if (boss.animation().startsWith(CLIPS)) {
                boss.stopAnimation();
            }
        }
    }

    /** The hand on the side of a place. Straight ahead it is the other one than last time. */
    private boolean handFor(Vec3 at) {
        float aside = Mth.wrapDegrees(yawTo(at) - boss.getYRot());
        return Math.abs(aside) < AHEAD ? !hers.rightHand() : aside > 0;
    }

    /**
     * Whom the next cue is for and when it comes: whoever's turn it is among those for whom no bolt
     * waits by then.
     *
     * @param least the ticks until then at least
     */
    private void plan(List<ServerPlayer> targets, int least) {
        Map<UUID, Bolt> pending = hers.pending();
        cued = null;
        cue = tick + least;
        if (!hers.asked().isEmpty()) {
            for (Bolt bolt : pending.values()) {
                cue = Math.max(cue, free(bolt));
            }
            return;
        }
        int soonest = Integer.MAX_VALUE;
        for (ServerPlayer player : hers.inTurn(targets)) {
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
        return tick + bolt.warnTicks() - bolt.tickCount + 1;
    }

    /** Where the next cue points now, or null if there is nobody to point at. */
    @Nullable
    private Vec3 place(List<ServerPlayer> targets) {
        if (cued == null) {
            return hers.asked().peekFirst();
        }
        ServerPlayer target =
                targets.stream()
                        .filter(player -> player.getUUID().equals(cued))
                        .findFirst()
                        .orElse(null);
        if (target == null) {
            return null;
        }
        Vec3 way = row ? hers.heading(cued) : Vec3.ZERO;
        return target.position().add(way.scale(ticks(settings.warningSeconds()) * settings.lead()));
    }

    /** Her aim follows whom it is meant for, until the ring appears. */
    private void approach(List<ServerPlayer> targets) {
        Vec3 at = place(targets);
        if (at == null) {
            // Whoever it was is gone: the next one, if there is any.
            int before = cue;
            plan(targets, 0);
            cue = Math.max(cue, before);
            at = place(targets);
        }
        if (at == null) {
            goHome();
            boss.stopAnimation();
            return;
        }
        if (rings.isEmpty() && tick >= turns) {
            point(at);
        }
        facing = both ? middle(targets, at) : at;
        Map<UUID, Bolt> pending = hers.pending();
        boolean waits = cued == null ? !pending.isEmpty() : pending.containsKey(cued);
        if (tick >= cue && !waits) {
            strike(targets, at);
        }
    }

    /**
     * Has the hand point at a place, as far as that looks well. One that is on her other side it
     * only points towards, for an arm across her would hide her face, and to one at her feet it
     * doesn't reach down: she offers the strike with an open hand.
     */
    private void point(Vec3 at) {
        Vec3 way = at.subtract(boss.position());
        if (way.horizontalDistance() < 1) {
            way = Vec3.directionFromRotation(0, boss.getYRot()).add(0, way.y, 0);
        }
        float aside = Mth.wrapDegrees(yawTo(boss.position().add(way)) - boss.getYRot());
        float over = (rightHand ? -aside : aside) - ACROSS;
        if (over > 0) {
            way = way.yRot((rightHand ? -over : over) * Mth.DEG_TO_RAD);
        }
        double near = NEAREST * boss.getScale() / way.horizontalDistance();
        if (near > 1) {
            way = way.multiply(near, 1, near);
        }
        boss.aim(rightHand, boss.position().add(way));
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

    /** The ring appears, and the lift to the strike begins, unless a row is under way already. */
    private void strike(List<ServerPlayer> targets, Vec3 at) {
        int warning = ticks(settings.warningSeconds());
        if (cued == null) {
            hers.asked().removeFirst();
        } else {
            hers.aimedAt(cued);
            left--;
        }
        if (left == 0 && hers.asked().isEmpty()) {
            pause = pauseAfter();
        }
        BoltSpec spec =
                new BoltSpec(
                        "lightning",
                        settings.width(),
                        settings.warningSeconds(),
                        settings.damage());
        Bolt bolt = Bolts.call(boss, at, spec);
        if (bolt != null) {
            hers.pending().put(cued == null ? UUID.randomUUID() : cued, bolt);
            at = bolt.position();
        }
        lastFalls = tick + warning;
        rings.add(new Ring(at, lastFalls));
        if (rings.size() == 1 && tick >= turns) {
            point(at);
        }
        if (!risen) {
            risen = both;
            stretch((both ? "rise" : "lift") + side(), warning);
        }
        if (both && (left > 0 && !targets.isEmpty() || !hers.asked().isEmpty())) {
            plan(targets, Math.max(1, ticks(settings.gapSeconds())));
        } else {
            left = 0;
            hands = Hands.HOLDING;
        }
    }

    /** With a strike in a row, her hands go on to the next one. */
    private void conduct() {
        if (!rings.isEmpty() && tick == turns) {
            point(rings.getFirst().at());
        }
        if (rings.isEmpty() || tick < rings.getFirst().falls()) {
            return;
        }
        int coming = hands == Hands.HOLDING ? 0 : cued == null ? hers.asked().size() : left;
        if (rings.size() + coming < 2) {
            // That was the last one.
            return;
        }
        rings.removeFirst();
        Ring next = rings.peekFirst();
        int falls = next == null ? cue + ticks(settings.warningSeconds()) : next.falls();
        turns = tick + (falls - tick) / 2;
        lastLift = rings.size() + coming == 1;
        String clip =
                lastLift
                        ? "last" + side() + (outside ? "_out" : "_in")
                        : (outside ? "inward" : "outward") + side();
        outside = !outside;
        stretch(clip, falls - tick);
    }

    /**
     * The last one strikes: her hands come home. If the pause is too short for that, her hand goes
     * round for the next lift.
     */
    private void struck(List<ServerPlayer> targets) {
        rings.clear();
        if (!both) {
            boolean soon =
                    !isOff()
                            && !attacks.isAwaited()
                            && !targets.isEmpty()
                            && settings.strikes() == 1
                            && pause < DOWN + RAISE;
            if (soon || !hers.asked().isEmpty()) {
                if (hers.asked().isEmpty()) {
                    row = false;
                    left = 1;
                }
                plan(targets, Math.max(BEAT, left > 0 ? pause : 0));
                hands = Hands.COMING;
                stretch("again" + side(), cue - tick);
                return;
            }
        }
        // A row whose players are gone before its last lift ends like a single strike.
        int time = lastLift ? FADE : DOWN;
        hands = Hands.SINKING;
        handsDone = tick + time + 1;
        facing = null;
        boss.play(CLIPS + (lastLift ? "fade" : "down") + side(), time + 1);
    }

    private String side() {
        return rightHand ? "_right" : "_left";
    }

    /** Plays a clip made for a beat in the time there is. */
    private void stretch(String clip, int time) {
        boss.play(CLIPS + clip, time + HOLD, (float) BEAT / Math.max(1, time));
    }

    /** She turns to where she strikes, as slowly as someone of her size does. */
    private void face() {
        if (facing == null) {
            return;
        }
        if (facing.subtract(boss.position()).horizontalDistanceSqr() >= 1) {
            float goal = yawTo(facing);
            float wish = Mth.clamp(Mth.wrapDegrees(goal - yaw) * 0.15F, -TURN, TURN);
            turning += (wish - turning) * TURN_GAIN;
            yaw = Mth.wrapDegrees(yaw + turning);
        }
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
    }

    private float yawTo(Vec3 at) {
        Vec3 way = at.subtract(boss.position());
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
    }
}
