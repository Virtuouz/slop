package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class GlaiveArenasGameTest implements FabricGameTest {
    private static final ScriptedFighter.Table GLAIVE =
            new ScriptedFighter.Table("slop_weapons:glaive", 1.85, 2, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveskilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivetimed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivemasher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveblocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveskilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivetimed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivemasher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveblocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveskilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivetimed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivemasher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveblocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveskilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivetimed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivemasher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveblocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveskilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivetimed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaivemasher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupglaive", timeoutTicks = 210)
    public void groupglaiveblocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveskilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivetimed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivemasher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveblocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveskilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivetimed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivemasher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveblocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveskilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivetimed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivemasher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveblocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveskilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivetimed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivemasher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveblocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveskilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivetimed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaivemasher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossglaive", timeoutTicks = 210)
    public void bossglaiveblocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GLAIVE, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }
}
