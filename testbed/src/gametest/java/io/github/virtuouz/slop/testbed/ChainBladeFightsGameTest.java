package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** The same inputs against a single target, a group and an immovable target. */
public final class ChainBladeFightsGameTest implements FabricGameTest {
    private static final ScriptedFighter.Table ROW =
            new ScriptedFighter.Table("slop_weapons:chain_blade", 4.9, 0, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void skilled0(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void timed0(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void masher0(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void blocks0(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void skilled1(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void timed1(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void masher1(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void blocks1(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void skilled2(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void timed2(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void masher2(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void blocks2(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void skilled3(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void timed3(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void masher3(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void blocks3(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void skilled4(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void timed4(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void masher4(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChainBladeFightsGameTest", timeoutTicks = 210)
    public void blocks4(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "groupChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void group_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_timed0(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_timed1(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_timed2(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_timed3(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_timed4(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "bossChainBladeFightsGameTest",
            timeoutTicks = 210)
    public void boss_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }
}
