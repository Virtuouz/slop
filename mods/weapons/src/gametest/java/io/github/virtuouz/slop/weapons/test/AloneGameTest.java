package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** This mod's own tests run it with only the core, which shows that it stands alone. */
public final class AloneGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void startsWithoutTheOtherMods(GameTestHelper helper) {
        FabricLoader loader = FabricLoader.getInstance();
        helper.assertTrue(loader.isModLoaded("slop_weapons"), "Slop Weapons should be loaded");
        helper.assertFalse(loader.isModLoaded("slop_mob_affixes"), "Mob Affixes is loaded");
        helper.assertFalse(CombatSignals.isActive(), "No engine, so no combat signals");
        helper.succeed();
    }
}
