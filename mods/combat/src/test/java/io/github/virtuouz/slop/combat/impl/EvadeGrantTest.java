package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class EvadeGrantTest {
    @Test
    void onlyForThisRollThroughItsExit() {
        EvadeGrant grant = new EvadeGrant(19, 345, 8);
        assertFalse(grant.live(19, -1));
        for (int age = 0; age <= 8; age++) {
            assertTrue(grant.live(19, age));
            assertFalse(grant.live(20, age));
        }
        assertFalse(grant.live(19, 9));
    }

    @Test
    void ownerLearnsWhichRollWhichBlowAndWhenItEnds() {
        EvadeGrant grant = new EvadeGrant(199, 345, 8);
        FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
        try {
            EvadeGrant.CODEC.encode(wire, grant);
            assertEquals(grant, EvadeGrant.CODEC.decode(wire));
            assertFalse(wire.isReadable());
        } finally {
            wire.release();
        }
    }
}
