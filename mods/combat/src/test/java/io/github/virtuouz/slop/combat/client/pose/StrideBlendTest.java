package io.github.virtuouz.slop.combat.client.pose;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class StrideBlendTest {
    @Test
    void knockbackKeepsTheGuideHandButRidingCrouchingOrUsingInterrupts() {
        assertTrue(WaitingPose.chainGuard(false, false, false));
        assertFalse(WaitingPose.chainGuard(true, false, false));
        assertFalse(WaitingPose.chainGuard(false, true, false));
        assertFalse(WaitingPose.chainGuard(false, false, true));
    }

    @Test
    void firstBackwardStrideAndStopTakeSeveralTicks() {
        float stride = 0;
        for (int i = 0; i < 24; i++) {
            float prior = stride;
            stride = WaitingPose.advanceStride(stride, 1, .25f / 8);
            assertTrue(stride >= prior && stride - prior < .05f);
        }
        assertEquals(1f, stride);
        for (int i = 0; i < 24; i++) {
            float prior = stride;
            stride = WaitingPose.advanceStride(stride, 0, .25f / 8);
            assertTrue(stride <= prior && prior - stride < .05f);
        }
        assertEquals(0f, stride);
    }
}
