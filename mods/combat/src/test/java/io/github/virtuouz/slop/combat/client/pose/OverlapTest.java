package io.github.virtuouz.slop.combat.client.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Actor;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.UUID;
import java.util.function.DoubleFunction;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class OverlapTest {
    private static final Overlap FULL = new Overlap(1, 1, 1, 1);

    private static Overlap.Sample stop(double tick) {
        float x = (float) Math.min(1, tick);
        return new Overlap.Sample(
                new Vector3f(x, 0, 0),
                new Vector3f(0, 0, 1),
                new Vector3f(x, 1, 0),
                new Quaternionf().rotationY(x),
                new Quaternionf());
    }

    @Test
    void lagThenOvershootThenSettleRegardlessOfRenderOrder() {
        var late = FULL.at(3, 1, 1, OverlapTest::stop);
        var early = FULL.at(1, 1, 1, OverlapTest::stop);
        assertTrue(
                early.weapon().y < 0
                        && early.head().y < 0
                        && early.arm().x < 0
                        && early.torso().y < 0);
        assertTrue(
                late.weapon().y > 0 && late.head().y > 0 && late.arm().x > 0 && late.torso().y > 0);
        assertEquals(late, FULL.at(3, 1, 1, OverlapTest::stop));
        assertEquals(FULL.at(0, 1, 1, OverlapTest::stop), FULL.at(10, 1, 1, OverlapTest::stop));
    }

    @Test
    void sharedFistTurnsWithShaftAndIndependentWeaponStaysPut() {
        var delta = FULL.at(.75, 1, 1, OverlapTest::stop);
        var first =
                new OwnHold(new Vector3f(.1f, 0, -.4f), new Vector3f(1, 0, 0), new Quaternionf());
        var second =
                new OwnHold(
                        new Vector3f(first.fist()).add(0, 0, .2f), first.forearm(), first.weapon());
        OwnHold[] hands = {first, second};
        var main = delta.apply(hands, true, Overlap.Grip.SHARED);
        var other = delta.apply(hands, false, Overlap.Grip.SHARED);
        assertEquals(first.fist(), main.fist());
        assertEquals(0, main.weapon().z, 1e-6);
        assertEquals(
                0, new Vector3f(main.fist()).fma(.2f, main.blade()).distance(other.fist()), 1e-6);
        assertSame(second, delta.apply(hands, false, Overlap.Grip.PAIR));
        assertTrue(delta.apply(hands, false, Overlap.Grip.FREE).fist().x < second.fist().x);
    }

    @Test
    void keepWaistAndWristsAndLagTheDirectlyDrawnArm() {
        var wrist = new Quaternionf().rotationX(.3f);
        var hand = new Stance.Hand(new Vector3f(), new Vector3f(1, 0, 0), new Quaternionf(), wrist);
        var foot = new Stance.Foot(new Vector3f(), new Vector3f(0, 0, 1));
        var waist = new Quaternionf().rotationY(.4f);
        var pose =
                new Stance(
                        new Vector3f(),
                        new Quaternionf(),
                        new Quaternionf(),
                        new Quaternionf(),
                        hand,
                        hand,
                        foot,
                        foot,
                        waist,
                        .6f);
        var result = FULL.at(1, 1, 16, OverlapTest::stop).apply(pose, Overlap.Grip.SHARED);
        assertEquals(waist, result.waistTurn());
        assertEquals(.6f, result.spineWeight());
        assertEquals(wrist, result.main().wrist());
        assertEquals(wrist, result.other().wrist());

        DoubleFunction<Limb> drawing =
                t -> new Limb(new Vector3f(), stop(t).chest(), new Bend(.5f, 4, 0));
        Limb free = drawing.apply(1);
        Limb lagged = FULL.balance(1, free, drawing);
        assertSame(free.bend(), lagged.bend());
        assertTrue(lagged.turn().y < free.turn().y);
        assertTrue(FULL.balance(3, drawing.apply(3), drawing).turn().y > free.turn().y);
    }

    @Test
    void mirrorAndPureRoll() {
        var forward = FULL.at(.8, 1, 1, OverlapTest::stop);
        var mirrored =
                FULL.at(
                        .8,
                        1,
                        1,
                        t -> {
                            var sample = stop(t);
                            sample.fist().x *= -1;
                            sample.other().x *= -1;
                            sample.chest().y *= -1;
                            return sample;
                        });
        assertEquals(-forward.weapon().y, mirrored.weapon().y, 1e-6);
        assertEquals(-forward.torso().y, mirrored.torso().y, 1e-6);
        assertEquals(-forward.arm().x, mirrored.arm().x, 1e-6);
        var roll =
                FULL.at(
                        2,
                        1,
                        1,
                        t -> {
                            var hand =
                                    new OwnHold(
                                            new Vector3f(),
                                            new Vector3f(1, 0, 0),
                                            new Quaternionf().rotationZ((float) t));
                            return Overlap.Sample.own(new OwnHold[] {hand, hand});
                        });
        assertEquals(new Quaternionf(), roll.weapon());
    }

    @Test
    void onlyRequestedChannelsAndValidStrengths() {
        var settings = Overlap.parse(JsonParser.parseString("{\"arm\":0.7}").getAsJsonObject());
        assertEquals(new Overlap(0, .7f, 0, 0), settings);
        for (String json :
                new String[] {
                    "{\"arms\":1}", "{\"arm\":-1}", "{\"head\":1e100}", "{\"weapon\":1.1}"
                }) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> Overlap.parse(JsonParser.parseString(json).getAsJsonObject()));
        }
    }

    @Test
    void markedStopScalesOnlyTheHoldAndReleasesIntoTheLiveSpring() {
        var settings =
                Overlap.parse(
                        JsonParser.parseString(
                                        """
                                        {"pin":{"at":11,"ticks":0.75,"release":2}}
                                        """)
                                .getAsJsonObject());
        var pin = settings.pin();
        assertEquals(11, pin.at());
        assertEquals(0, pin.weight(-.01, 2, 1));
        assertEquals(0, pin.weight(0, 0, 1));
        assertEquals(0, pin.weight(0, 2, 0));
        assertEquals(1, pin.weight(1.5, 2, 1));
        assertEquals(.5, pin.weight(2.5, 2, 1));
        assertEquals(.5, pin.weight(1.75, 2, .5));
        assertEquals(0, pin.weight(3.5, 2, 1));
        assertEquals(1, pin.weight(0, 1, 1));
        for (String fields :
                new String[] {
                    "{}",
                    "{'ticks':1,'release':0}",
                    "{'ticks':-1,'release':1}",
                    "{'ticks':1,'release':1,'at':-1}",
                    "{'ticks':1e999,'release':1}"
                }) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> WeaponPin.parse(JsonParser.parseString(fields).getAsJsonObject()));
        }
    }

    @Test
    void clockCorrectionKeepsContactButLoopingBackDoesNot() {
        Actor actor = new Actor(new UUID(0, 1), 1);
        Visit cut = new Visit(actor, 1, 2, 3);
        assertTrue(WeaponPin.same(cut, cut, 7, 6));
        assertFalse(WeaponPin.same(cut, new Visit(actor, 1, 2, 4), 7, 7));
        assertFalse(WeaponPin.same(null, null, 7, 6));
    }

    @Test
    void joinedHandsKeepSpreadAndDeliberateReleaseAfterTheSpring() {
        var main =
                new Stance.Hand(
                        new Vector3f(4, 5, 6),
                        new Vector3f(0, 1, 0),
                        new Quaternionf().rotationY(1));
        var off = main.holding(new Vector3f(3, 9, 8), new Quaternionf());
        var foot = new Stance.Foot(new Vector3f(), new Vector3f(0, 0, 1));
        var pose =
                new Stance(
                        new Vector3f(),
                        new Quaternionf(),
                        new Quaternionf(),
                        new Quaternionf(),
                        main,
                        off,
                        foot,
                        foot);
        var sprung = FULL.at(.75, 1, 16, OverlapTest::stop).apply(pose, Overlap.Grip.SHARED);
        var joined = WeaponPin.grip(sprung, new Vector3f(0, 0, -7));
        var point = new Vector3f(main.fist()).fma(-7, joined.main().blade());
        assertEquals(0, point.distance(joined.other().fist()), 1e-5);
        var open = WeaponPin.grip(sprung, new Vector3f(2, 0, -7));
        assertEquals(2, point.distance(open.other().fist()), 1e-5);
    }
}
