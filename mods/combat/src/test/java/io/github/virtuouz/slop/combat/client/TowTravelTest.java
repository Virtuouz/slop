package io.github.virtuouz.slop.combat.client;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TowTravelTest {
    @Test
    void onlyTheAuthoredTowLeavesTravelToTheMove() {
        assertFalse(ClientTether.usesWinch(ResourceLocation.parse("slop_weapons:chain_sickle")));
        assertTrue(ClientTether.usesWinch(ResourceLocation.parse("slop_weapons:harpoon")));
        assertTrue(ClientTether.usesWinch(ResourceLocation.parse("example:chain_sickle")));
    }
}
