package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Arc;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.HandPose;
import io.github.virtuouz.slop.combat.impl.pose.SwingPose;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.DoubleStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Plays the attack key against a server that is some way off, and looks at every tick's pose. */
class AttackKeyTest {
    private static final ResourceLocation SWORD = ResourceLocation.parse("test:sword");
    private static final double SPEED = 1.6;
    private static final int HOLD = 6;
    private static final int TICKS = 100;

    private static final Attack SWING = new Attack(new Arc(3, 90, 3), 0.15, 1, 1, 0);
    private static final Attack BACK = new Attack(new Arc(3, 70, 3), 0.15, 0.9, 1, 0);
    private static final Attack LAST = new Attack(new Arc(3, 60, 3), 0.15, 1.2, 1, 0);
    private static final Attack HEAVY = new Attack(new Arc(3, 90, 3), 0.2, 1.6, 1.8, 15);

    private static final Moveset WEAPON =
            new Moveset(
                    false,
                    0.6,
                    List.of(SWING, BACK, LAST),
                    Optional.of(HEAVY),
                    Optional.empty(),
                    1);

    /** A swing as it was seen: which one, and its pose in each of its ticks. */
    private record Seen(int step, boolean heavy, long start, List<Frame> frames) {}

    /** The player's game and the server, as far as the attack key goes. */
    private static final class Game {
        final int delay;
        final AttackKey key = new AttackKey();
        final SwingTimer timer = new SwingTimer();
        final HandPose hand = new HandPose();
        final List<Seen> own = new ArrayList<>();

        final SwingTimer server = new SwingTimer();
        final Map<Long, Boolean> asked = new HashMap<>();
        int refused;

        // Another player, who hears of a swing from the server.
        final HandPose watched = new HandPose();
        final List<Seen> others = new ArrayList<>();
        final Map<Long, Seen> told = new HashMap<>();

        long tick;
        long heldSince = -1;

        Game(int delay) {
            this.delay = delay;
        }

        /** One tick, with the key clicked so often before it, and down or up as it ends. */
        void tick(int clicks, boolean down) {
            if (clicks > 0 || down) {
                key.press(tick + 1, clicks, () -> false, true);
            }
            tick++;
            key.tick(tick, down, false, HOLD);
            AttackKey.Kind wanted = key.wanted();
            if (wanted != null && timer.free(tick, 0)) {
                key.forget();
                swing(wanted == AttackKey.Kind.HEAVY);
            }
            hold();
            Boolean heavy = asked.remove(tick);
            if (heavy != null) {
                start(server, 1, tick, heavy)
                        .ifPresentOrElse(
                                swing ->
                                        told.put(
                                                tick + delay,
                                                new Seen(
                                                        swing.step(),
                                                        heavy,
                                                        tick + delay,
                                                        new ArrayList<>())),
                                () -> refused++);
            }
            Seen news = told.remove(tick);
            if (news != null) {
                others.add(news);
                watched.swing(tick, watched.at(tick), pose(news.step, news.heavy), news.heavy);
            }
            look(own, hand);
            look(others, watched);
        }

        private void look(List<Seen> seen, HandPose pose) {
            if (!seen.isEmpty()) {
                seen.getLast().frames.add(pose.at(tick));
            }
        }

        private static Optional<SwingTimer.Swing> start(
                SwingTimer timer, double early, long tick, boolean heavy) {
            return heavy
                    ? timer.startHeavy(tick, early, WEAPON, SPEED)
                    : timer.start(tick, early, SWORD, WEAPON, SPEED);
        }

        private static SwingPose pose(int step, boolean heavy) {
            Attack attack = heavy ? HEAVY : WEAPON.light().get(step);
            return SwingPose.of(attack, step, heavy, SwingTimer.length(attack, SPEED), false)
                    .orElseThrow();
        }

        private void swing(boolean heavy) {
            SwingTimer.Swing swing = start(timer, 0, tick, heavy).orElseThrow();
            key.busy(
                    tick + swing.length(), swing.length() - swing.attack().hitTick(swing.length()));
            hand.swing(tick, hand.at(tick), pose(swing.step(), heavy), heavy);
            heldSince = -1;
            own.add(new Seen(swing.step(), heavy, tick, new ArrayList<>()));
            asked.put(tick + delay, heavy);
        }

        private void hold() {
            if (!key.coming()) {
                heldSince = -1;
                hand.release(tick);
                return;
            }
            heldSince = heldSince < 0 ? tick : heldSince;
            hand.hold(
                    tick,
                    heldSince,
                    pose(timer.nextStep(tick, SWORD, WEAPON), false),
                    key.wanted() == AttackKey.Kind.LIGHT ? null : pose(0, true),
                    HOLD);
        }

        /** Clicks {@code perSecond} times a second, each half a tick long. */
        void click(double perSecond, int ticks) {
            double gap = 20 / perSecond;
            int done = 0;
            for (int i = 0; i < ticks; i++) {
                int until = (int) Math.ceil((i + 1) / gap);
                tick(until - done, false);
                done = until;
            }
        }
    }

    private static void same(Frame a, Frame b, String what) {
        assertNotNull(a, what);
        assertNotNull(b, what);
        double[] first = numbers(a);
        double[] second = numbers(b);
        for (int i = 0; i < first.length; i++) {
            assertEquals(first[i], second[i], 1.0E-6, what + ", number " + i);
        }
    }

    // Both views are in here: the hand and blade in one's own, the rest as others see it.
    private static double[] numbers(Frame frame) {
        return DoubleStream.concat(
                        DoubleStream.of(frame.twist(), frame.lean(), frame.weight()),
                        List.of(
                                        frame.hand(),
                                        frame.blade(),
                                        frame.face(),
                                        frame.arm(),
                                        frame.tool(),
                                        frame.toolFace())
                                .stream()
                                .flatMapToDouble((Vec3 v) -> DoubleStream.of(v.x, v.y, v.z)))
                .toArray();
    }

    /** From when the last pose has turned into the swing, up to when a new press counts. */
    private static void sameSwings(List<Seen> rhythm, List<Seen> fast) {
        for (int i = 0; i < Math.min(rhythm.size(), fast.size()) - 1; i++) {
            Seen a = rhythm.get(i);
            Seen b = fast.get(i);
            assertEquals(a.step, b.step, "swing " + i);
            assertFalse(b.heavy, "a light attack");
            double length = SwingTimer.length(WEAPON.light().get(a.step), SPEED);
            for (int t = (int) HandPose.BLEND; t < length - AttackKey.GRACE; t++) {
                same(a.frames.get(t), b.frames.get(t), "swing " + i + ", tick " + t);
            }
        }
    }

    @Test
    void fastClicksShowTheSameSwingsAsClicksInRhythm() {
        fastClicks(0);
    }

    @Test
    void alsoWithTheServer100MillisecondsAway() {
        fastClicks(2);
    }

    @Test
    void alsoWithTheServer250MillisecondsAway() {
        fastClicks(5);
    }

    private static void fastClicks(int delay) {
        Game rhythm = new Game(delay);
        rhythm.click(1.55, TICKS);
        // The swings aren't equally long, and still none of these clicks is lost.
        assertEquals(Math.ceil(TICKS * 1.55 / 20), rhythm.own.size(), "a swing for every click");
        for (double perSecond : new double[] {5, 8, 10, 12, 13.7, 15, 20, 30}) {
            Game fast = new Game(delay);
            fast.click(perSecond, TICKS);
            assertEquals(0, fast.refused, "refused at " + perSecond);
            assertTrue(fast.own.size() >= 7, fast.own.size() + " swings at " + perSecond);
            sameSwings(rhythm.own, fast.own);
            sameSwings(rhythm.others, fast.others);
        }
    }

    @Test
    void aPressDuringASwingDoesNothingEvenLater() {
        for (int at = 1; at < 12.5 - AttackKey.GRACE; at++) {
            Game game = new Game(0);
            game.tick(1, false);
            for (int t = 1; t < 60; t++) {
                // Pressed at one moment of the swing, and held for long after it.
                game.tick(t == at ? 1 : 0, t >= at && t < 40);
            }
            assertEquals(1, game.own.size(), "pressed at " + at);
        }
    }

    @Test
    void aClickInTheLastMomentOfASwingCounts() {
        Game game = new Game(0);
        game.tick(1, false);
        for (int t = 2; t < 12; t++) {
            game.tick(0, false);
        }
        // Tick 12 of 12.5.
        game.tick(1, false);
        game.tick(0, false);
        assertEquals(1, game.own.size());
        game.tick(0, false);
        assertEquals(2, game.own.size());
        assertEquals(1, game.own.getLast().step);
    }

    @Test
    void holdingSwingsAHeavyAttackAsBefore() {
        Game game = new Game(0);
        game.tick(1, true);
        for (int t = 1; t < HOLD; t++) {
            game.tick(0, true);
        }
        assertEquals(1, game.own.size());
        assertTrue(game.own.getFirst().heavy);
        assertEquals(HOLD, game.own.getFirst().start);
        for (int t = 0; t < 60; t++) {
            game.tick(0, true);
        }
        assertEquals(1, game.own.size(), "holding on doesn't repeat");
    }

    @Test
    void aSecondClickBeforeTheFirstIsSettledComesDuringItsSwing() {
        AttackKey key = new AttackKey();
        key.press(1, 1, () -> false, true);
        key.tick(1, true, false, HOLD);
        key.press(2, 1, () -> false, true);
        assertEquals(AttackKey.Kind.LIGHT, key.wanted());
        key.tick(2, true, false, HOLD);
        key.forget();
        for (int t = 3; t < 40; t++) {
            assertTrue(key.press(t, 0, () -> true, true), "nor does it mine");
            key.tick(t, true, false, HOLD);
            assertFalse(key.coming());
        }
    }

    @Test
    void miningStaysTheGamesUnlessASwingIsRunning() {
        AttackKey key = new AttackKey();
        assertFalse(key.press(1, 1, () -> true, true));
        assertFalse(key.press(2, 0, () -> false, true), "it goes on until let go");
        key.tick(2, false, false, HOLD);
        key.busy(12, 10);
        assertTrue(key.press(5, 1, () -> true, true));
        key.tick(5, false, false, HOLD);
        assertFalse(key.press(10, 1, () -> true, true));
        assertNull(key.wanted());
    }

    @Test
    void aStoppedPoseFadesInsteadOfJumping() {
        for (int at = 0; at <= 12; at++) {
            HandPose hand = new HandPose();
            hand.swing(0, null, Game.pose(0, false), false);
            Frame before = hand.at(at);
            hand.stop(at);
            Frame after = hand.at(at);
            if (before != null) {
                same(before, after, "stopped at " + at);
                assertTrue(hand.at(at + 1).weight() <= before.weight() / 2 + 1.0E-6);
            }
            assertNull(hand.at(at + HandPose.BLEND));
        }
    }

    /** A click a moment before the attack can begin, and where the attack goes then. */
    private static Steering clicked(Steering before, Steering click, Steering start) {
        AttackKey key = new AttackKey();
        key.steering(before);
        key.press(2, 1, () -> false, false);
        key.steering(click);
        key.steering(Steering.NONE);
        return key.steering(start);
    }

    @Test
    void whatIsHeldAsTheAttackBeginsDirectsIt() {
        Steering left = Steering.of(0, 1);
        Steering back = Steering.of(-1, 0);
        assertEquals(back, clicked(Steering.NONE, left, back));
        assertEquals(back, clicked(Steering.NONE, Steering.NONE, back));
    }

    @Test
    void withNothingHeldThenTheClickDirectsIt() {
        Steering left = Steering.of(0, 1);
        assertEquals(left, clicked(Steering.NONE, left, Steering.NONE));
        // What was held before the click is long over.
        assertEquals(left, clicked(Steering.of(-1, 0), left, Steering.NONE));
    }

    @Test
    void withNothingHeldAtAllNothingDirectsIt() {
        assertEquals(Steering.NONE, clicked(Steering.NONE, Steering.NONE, Steering.NONE));
        assertEquals(Steering.NONE, clicked(Steering.of(0, 1), Steering.NONE, Steering.NONE));
    }

    @Test
    void anotherClickForgetsTheLastDirection() {
        AttackKey key = new AttackKey();
        key.press(2, 1, () -> false, false);
        key.steering(Steering.of(0, 1));
        key.forget();
        key.tick(3, false, false, HOLD);
        key.press(4, 1, () -> false, false);
        assertEquals(Steering.NONE, key.steering(Steering.NONE));
    }

    @Test
    void guardConsumesTheOldHoldUntilUpEvenAcrossAWeaponChange() {
        AttackKey key = new AttackKey();
        key.press(1, 1, () -> false, true);
        key.guard(true);
        key.leave();
        for (int t = 2; t < 20; t++) {
            assertTrue(key.press(t, 0, () -> true, true));
            key.tick(t, true, false, 6);
            assertFalse(key.coming());
        }
        key.tick(20, false, false, 6);
        assertFalse(key.coming());
        key.press(21, 1, () -> false, true);
        assertTrue(key.coming());
    }

    @Test
    void reportsOnlyActualDiscardedClicks() {
        var key = new AttackKey();
        key.buffer(10, 11);
        key.press(8, 1, () -> false, true);
        assertTrue(key.discarded());
        key.press(9, 0, () -> false, true);
        assertFalse(key.discarded());
        key.press(10, 1, () -> false, true);
        assertFalse(key.discarded());
        assertTrue(key.coming());
    }
}
