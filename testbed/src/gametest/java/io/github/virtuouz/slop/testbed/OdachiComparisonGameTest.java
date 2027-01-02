package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class OdachiComparisonGameTest implements FabricGameTest {
    private static final OdachiArena.Table ROW =
            new OdachiArena.Table("slop_weapons:large_katana", 1.95, 0, 0, 4);

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanaskilled0(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanatimed0(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanamasher0(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanablocks0(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanaskilled1(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanatimed1(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanamasher1(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanablocks1(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanaskilled2(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanatimed2(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanamasher2(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanablocks2(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanaskilled3(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanatimed3(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanamasher3(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanablocks3(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanaskilled4(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanatimed4(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanamasher4(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupkatana", timeoutTicks = 210)
    public void groupkatanablocks4(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordskilled0(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordtimed0(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordmasher0(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordblocks0(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordskilled1(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordtimed1(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordmasher1(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordblocks1(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordskilled2(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordtimed2(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordmasher2(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordblocks2(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordskilled3(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordtimed3(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordmasher3(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordblocks3(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordskilled4(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordtimed4(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordmasher4(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachigroupsword", timeoutTicks = 210)
    public void groupswordblocks4(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanaskilled0(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanatimed0(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanamasher0(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanablocks0(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanaskilled1(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanatimed1(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanamasher1(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanablocks1(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanaskilled2(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanatimed2(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanamasher2(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanablocks2(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanaskilled3(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanatimed3(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanamasher3(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanablocks3(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanaskilled4(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.SKILLED, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanatimed4(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.TIMED, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanamasher4(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.MASHER, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosskatana", timeoutTicks = 210)
    public void bosskatanablocks4(GameTestHelper test) {
        OdachiArena.fight(test, ROW, OdachiArena.Mode.BLOCKS, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordskilled0(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordtimed0(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordmasher0(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordblocks0(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordskilled1(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordtimed1(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordmasher1(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordblocks1(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordskilled2(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordtimed2(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordmasher2(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordblocks2(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordskilled3(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordtimed3(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordmasher3(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordblocks3(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordskilled4(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.SKILLED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordtimed4(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.TIMED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordmasher4(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.MASHER,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Odachibosssword", timeoutTicks = 210)
    public void bossswordblocks4(GameTestHelper test) {
        OdachiArena.fight(
                test,
                new OdachiArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                OdachiArena.Mode.BLOCKS,
                4,
                true);
    }
}
