package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class RopeDartComparisonGameTest implements FabricGameTest {
    private static final RopeDartArena.Table ROW =
            new RopeDartArena.Table("slop_weapons:rope_dart", 1.9, 0, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartskilled0(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdarttimed0(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartmasher0(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartblocks0(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartskilled1(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdarttimed1(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartmasher1(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartblocks1(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartskilled2(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdarttimed2(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartmasher2(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartblocks2(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartskilled3(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdarttimed3(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartmasher3(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartblocks3(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartskilled4(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdarttimed4(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartmasher4(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupdart", timeoutTicks = 210)
    public void groupdartblocks4(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordskilled0(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordtimed0(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordmasher0(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordblocks0(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordskilled1(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordtimed1(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordmasher1(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordblocks1(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordskilled2(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordtimed2(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordmasher2(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordblocks2(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordskilled3(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordtimed3(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordmasher3(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordblocks3(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordskilled4(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordtimed4(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordmasher4(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartgroupsword", timeoutTicks = 210)
    public void groupswordblocks4(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartskilled0(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdarttimed0(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartmasher0(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartblocks0(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartskilled1(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdarttimed1(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartmasher1(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartblocks1(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartskilled2(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdarttimed2(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartmasher2(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartblocks2(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartskilled3(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdarttimed3(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartmasher3(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartblocks3(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartskilled4(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.SKILLED, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdarttimed4(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.TIMED, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartmasher4(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.MASHER, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbossdart", timeoutTicks = 210)
    public void bossdartblocks4(GameTestHelper test) {
        RopeDartArena.fight(test, ROW, RopeDartArena.Mode.BLOCKS, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordskilled0(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordtimed0(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordmasher0(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordblocks0(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordskilled1(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordtimed1(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordmasher1(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordblocks1(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordskilled2(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordtimed2(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordmasher2(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordblocks2(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordskilled3(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordtimed3(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordmasher3(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordblocks3(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordskilled4(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.SKILLED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordtimed4(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.TIMED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordmasher4(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.MASHER,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "RopeDartbosssword", timeoutTicks = 210)
    public void bossswordblocks4(GameTestHelper test) {
        RopeDartArena.fight(
                test,
                new RopeDartArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                RopeDartArena.Mode.BLOCKS,
                4,
                true);
    }
}
