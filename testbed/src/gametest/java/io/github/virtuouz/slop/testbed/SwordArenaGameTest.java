package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Same input policies and seeds as the common single-target trial. */
public final class SwordArenaGameTest implements FabricGameTest {
    private static final ScriptedFighter.Table ROW =
            new ScriptedFighter.Table("minecraft:iron_sword", 2.1, 0, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupSkilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupTimed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupMasher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupBlocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupSkilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupTimed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupMasher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupBlocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupSkilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupTimed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupMasher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupBlocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupSkilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupTimed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupMasher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupBlocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupSkilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupTimed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupMasher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordGROUP", timeoutTicks = 210)
    public void groupBlocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossSkilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossTimed0(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossMasher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossBlocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossSkilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossTimed1(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossMasher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossBlocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossSkilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossTimed2(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossMasher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossBlocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossSkilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossTimed3(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossMasher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossBlocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossSkilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossTimed4(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossMasher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "swordBOSS", timeoutTicks = 210)
    public void bossBlocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }
}
