package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class ChakramArenaGameTest implements FabricGameTest {
    private static final ChakramArena.Table ROW =
            new ChakramArena.Table("slop_weapons:chakram", 1.55, 2, 0, 4);

    private static final ChakramArena.Table SWORD =
            new ChakramArena.Table("minecraft:iron_sword", 1.55, 0, 0, 4);

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWskilled0(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 0, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWtimed0(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 0, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWmasher0(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 0, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWblocks0(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 0, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWskilled1(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 1, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWtimed1(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 1, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWmasher1(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 1, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWblocks1(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 1, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWskilled2(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 2, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWtimed2(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 2, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWmasher2(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 2, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWblocks2(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 2, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWskilled3(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 3, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWtimed3(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 3, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWmasher3(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 3, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWblocks3(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 3, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWskilled4(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 4, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWtimed4(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 4, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWmasher4(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 4, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupROW",
            timeoutTicks = 210)
    public void groupROWblocks4(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 4, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDskilled0(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 0, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDtimed0(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 0, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDmasher0(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 0, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDblocks0(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 0, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDskilled1(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 1, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDtimed1(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 1, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDmasher1(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 1, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDblocks1(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 1, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDskilled2(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 2, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDtimed2(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 2, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDmasher2(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 2, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDblocks2(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 2, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDskilled3(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 3, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDtimed3(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 3, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDmasher3(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 3, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDblocks3(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 3, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDskilled4(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 4, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDtimed4(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 4, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDmasher4(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 4, true);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestgroupSWORD",
            timeoutTicks = 210)
    public void groupSWORDblocks4(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWskilled0(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWtimed0(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWmasher0(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWblocks0(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWskilled1(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWtimed1(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWmasher1(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWblocks1(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWskilled2(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWtimed2(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWmasher2(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWblocks2(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWskilled3(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWtimed3(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWmasher3(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWblocks3(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWskilled4(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.SKILLED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWtimed4(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.TIMED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWmasher4(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.MASHER, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "ChakramArenaGameTestbossROW", timeoutTicks = 210)
    public void bossROWblocks4(GameTestHelper test) {
        ChakramArena.fight(test, ROW, ChakramArena.Mode.BLOCKS, 4, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDskilled0(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 0, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDtimed0(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 0, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDmasher0(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 0, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDblocks0(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 0, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDskilled1(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 1, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDtimed1(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 1, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDmasher1(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 1, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDblocks1(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 1, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDskilled2(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 2, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDtimed2(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 2, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDmasher2(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 2, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDblocks2(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 2, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDskilled3(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 3, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDtimed3(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 3, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDmasher3(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 3, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDblocks3(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 3, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDskilled4(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.SKILLED, 4, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDtimed4(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.TIMED, 4, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDmasher4(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.MASHER, 4, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "ChakramArenaGameTestbossSWORD",
            timeoutTicks = 210)
    public void bossSWORDblocks4(GameTestHelper test) {
        ChakramArena.fight(test, SWORD, ChakramArena.Mode.BLOCKS, 4, false);
    }
}
