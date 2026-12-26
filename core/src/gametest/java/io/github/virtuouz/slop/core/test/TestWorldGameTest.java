package io.github.virtuouz.slop.core.test;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Tests start at a random place, so nothing may grow in the world they stand in. */
public final class TestWorldGameTest implements FabricGameTest {
    /**
     * Structures are on for the tests that look for them in the Nether, see the testworld folder.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void noStructureGrowsWhereTestsRun(GameTestHelper helper) {
        var sets = helper.getLevel().getChunkSource().getGeneratorState().possibleStructureSets();
        helper.assertTrue(sets.isEmpty(), "Could grow: " + sets);
        helper.succeed();
    }
}
