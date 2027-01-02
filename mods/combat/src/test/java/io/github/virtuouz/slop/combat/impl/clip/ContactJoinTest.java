package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ContactJoinTest {
    @Test
    void terminalReturnDoesNotPreemptTheNextPlant() {
        DrawnMotion.contacts("test:relay", n -> 0);
        assertEquals(false, DrawnMotion.canRecoverEarly("test:relay", true));
        assertEquals(true, DrawnMotion.canRecoverEarly("test:relay", false));
        assertEquals(true, DrawnMotion.canRecoverEarly("test:ordinary", true));
    }

    @Test
    void pickupHasOneTurnEvenWhenTheWristRolls() {
        var from = new org.joml.Quaternionf().rotationY(.2f);
        var to = new org.joml.Quaternionf().rotationY(1.6f);
        for (float u : new float[] {0, .25f, .5f, .75f, 1}) {
            var wrist = new org.joml.Quaternionf().rotationX(3 * u);
            var local =
                    wrist.invert(new org.joml.Quaternionf())
                            .mul(
                                    DrawnMotion.pickupTurn(
                                            from, to, new org.joml.Vector3f(0, 0, 1), u));
            assertEquals(
                    1,
                    wrist.mul(local).dot(new org.joml.Quaternionf().rotationY(.2f + 1.4f * u)),
                    1e-5);
        }
    }

    @Test
    void blockedBracesFadeInsteadOfDroppingAtOneDistance() {
        assertEquals(1, DrawnMotion.correction(.5));
        assertEquals(1, DrawnMotion.correction(.83)); // full extension during the release
        assertEquals(.5, DrawnMotion.correction(1.3), 1e-6);
        assertEquals(0, DrawnMotion.correction(1.7));
        assertEquals(DrawnMotion.correction(.899), DrawnMotion.correction(.901), .004);
    }

    @Test
    void rollCannotSendTheShaftRoundTheLongWay() {
        var axis = new org.joml.Vector3f(0, 0, 1);
        for (float roll : new float[] {3.13f, 3.15f}) {
            var to = new org.joml.Quaternionf().rotationY(1.2f).rotateZ(roll);
            var half = DrawnMotion.pickupTurn(new org.joml.Quaternionf(), to, axis, .5f);
            assertEquals(.6, axis.angle(half.transform(new org.joml.Vector3f(axis))), .0001);
        }
    }

    @Test
    void theContinuingLegStaysAttachedToThePlantedHip() {
        var bend = io.github.virtuouz.slop.combat.impl.pose.Bend.NONE;
        var plant =
                new io.github.virtuouz.slop.combat.impl.pose.Limb(
                        new org.joml.Vector3f(0, 2, 0), new org.joml.Quaternionf(), bend);
        var moving =
                new io.github.virtuouz.slop.combat.impl.pose.Limb(
                        new org.joml.Vector3f(0, 3, 0),
                        new org.joml.Quaternionf().rotationX(.5f),
                        bend);
        var joined = DrawnMotion.carried(plant, moving);
        assertEquals(plant.at(), joined.at());
        assertEquals(moving.turn(), joined.turn());
    }

    @Test
    void changingTheOrdinaryHandCannotReverseAHalfTurn() {
        var pickup = new DrawnMotion.Pickup();
        var axis = new org.joml.Vector3f(0, 0, 1);
        var target = new org.joml.Quaternionf().rotationZ(3.14f);
        var a = pickup.at(new org.joml.Quaternionf(), target, axis, 1f / 3);
        var b = pickup.at(new org.joml.Quaternionf().rotationZ(-.01f), target, axis, 2f / 3);
        assertEquals(Math.cos(3.14 / 6), a.dot(b), 1e-5);
    }

    @Test
    void approachDoesNotSpendTheNextStepsTravelOnEntry() {
        assertEquals(0, DrawnMotion.engage(1, 0));
        assertEquals(.5, DrawnMotion.engage(1, .5));
        assertEquals(1, DrawnMotion.engage(1, 1));
        assertEquals(1, DrawnMotion.engage(0, 0));
        assertEquals(1, DrawnMotion.engage(2.5, 0));
    }

    @Test
    void travelAndFacingPayOnlyTheTimeLeft() {
        assertEquals(.25, DrawnMotion.remaining(1, .75, 5));
        assertEquals(0, DrawnMotion.remaining(1, 2, 5));
        assertEquals(4, DrawnMotion.remaining(Double.POSITIVE_INFINITY, 2, 4));
    }

    @Test
    void braceHasABoundedReleaseAndNoDefault() {
        DrawnMotion.braces("test:ground", node -> node.equals("rise") ? 7 : 0);
        assertEquals(0, DrawnMotion.brace("test:other", "rise", 1));
        assertEquals(0, DrawnMotion.brace("test:ground", "walk", 1));
        assertEquals(1, DrawnMotion.brace("test:ground", "rise", 7));
        assertEquals(.5, DrawnMotion.brace("test:ground", "rise", 9));
        assertEquals(0, DrawnMotion.brace("test:ground", "rise", 11));
    }

    @Test
    void onlyTheRegisteredEntryIsCapped() {
        DrawnMotion.contacts("test:brace", n -> n.equals("load") ? 2 : Double.POSITIVE_INFINITY);
        assertEquals(5, DrawnMotion.limit(5, DrawnMotion.contact("test:other", "load"), false));
        assertEquals(5, DrawnMotion.limit(5, DrawnMotion.contact("test:brace", "cut"), false));
        double deadline = 10 + DrawnMotion.contact("test:brace", "load");
        assertEquals(12, DrawnMotion.limit(15, deadline, false));
        assertEquals(11, DrawnMotion.limit(11, deadline, false));
        assertEquals(15, DrawnMotion.limit(15, deadline, true));
    }
}
