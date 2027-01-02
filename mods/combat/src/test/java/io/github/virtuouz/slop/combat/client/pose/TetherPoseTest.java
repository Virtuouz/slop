package io.github.virtuouz.slop.combat.client.pose;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TetherPoseTest {
    @Test
    void onlyTheTwoTetherWeaponsKeepTheirGripWhileMoving() {
        assertTrue(WaitingPose.carriesTether(ResourceLocation.parse("slop_weapons:harpoon")));
        assertTrue(WaitingPose.carriesTether(ResourceLocation.parse("slop_weapons:rope_dart")));
        assertFalse(WaitingPose.carriesTether(ResourceLocation.parse("slop_weapons:chakram")));
        assertFalse(WaitingPose.carriesTether(ResourceLocation.parse("slop_testbed:rope_dart")));
    }
}
