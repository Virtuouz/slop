package io.github.virtuouz.slop.combat.impl.move.hit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.combat.impl.move.Graph.Side;
import io.github.virtuouz.slop.combat.impl.move.Profile.Budget;
import org.junit.jupiter.api.Test;

class ActionCreditTest {
    private static final Budget CAP = new Budget(2, 60, 1, .5, .25, 0, 1);

    private static Budget share(double n) {
        return new Budget(n, n, n, n, n, n, n);
    }

    @Test
    void firstNodeCapsEveryOwnerAndChannelAcrossVisits() {
        var action = new ActionCredit(CAP);
        var half = action.take(1, CAP, share(.5));
        assertEquals(new Budget(1, 30, .5, .25, .125, 0, .5), half);
        action.denied(1, half);
        assertEquals(half, action.take(1, CAP, share(.5)));
        assertEquals(half, action.take(2, CAP, share(.5)));
        var quarter = new Budget(.5, 15, .25, .125, .0625, 0, .25);
        assertEquals(quarter, action.take(1, CAP, share(.25)));
        assertEquals(quarter, action.take(1, CAP, share(.25)));
        assertEquals(new Budget(0, 0, 0, 0, 0, 0, 1), action.take(1, share(10), share(.1)));
        assertEquals(half, action.take(2, CAP, share(.5)));
        assertEquals(CAP, new ActionCredit(CAP).take(1, CAP, share(1)));
    }

    @Test
    void handleSpendsHalfDamageAndImpulseWithoutReducingTheNextBlow() {
        var action = new ActionCredit(CAP);
        var handle = action.take(1, CAP, share(.5), .5, .5);
        assertEquals(.5, handle.damage());
        assertEquals(.25, handle.push());
        var next = action.take(1, CAP, share(.75));
        assertEquals(1.5, next.damage());
        assertEquals(.75, next.push());
        assertEquals(CAP, action.take(2, CAP, share(1)));
    }

    @Test
    void handPaysOncePerBlowAcrossCrowd() {
        var action = new ActionCredit(CAP);
        assertEquals(.5, action.wear(Side.MAIN, "half", .5));
        assertEquals(0, action.wear(Side.MAIN, "half", .5));
        assertEquals(.5, action.wear(Side.MAIN, "next", 1));
        assertEquals(1, action.wear(Side.OFF, "other", 2));
    }
}
