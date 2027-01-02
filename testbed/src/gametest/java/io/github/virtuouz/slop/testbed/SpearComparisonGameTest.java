package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class SpearComparisonGameTest implements FabricGameTest {
    private static final SpearArena.Table ROW =
            new SpearArena.Table("slop_weapons:spear", 2.85, 6, 0, 4);

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearskilled0(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspeartimed0(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearmasher0(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearblocks0(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearskilled1(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspeartimed1(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearmasher1(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearblocks1(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearskilled2(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspeartimed2(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearmasher2(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearblocks2(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearskilled3(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspeartimed3(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearmasher3(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearblocks3(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearskilled4(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspeartimed4(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearmasher4(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupspear", timeoutTicks = 210)
    public void groupspearblocks4(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordskilled0(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordtimed0(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordmasher0(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordblocks0(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordskilled1(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordtimed1(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordmasher1(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordblocks1(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                1,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordskilled2(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordtimed2(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordmasher2(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordblocks2(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                2,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordskilled3(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordtimed3(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordmasher3(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordblocks3(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                3,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordskilled4(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordtimed4(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordmasher4(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Speargroupsword", timeoutTicks = 210)
    public void groupswordblocks4(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                4,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearskilled0(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspeartimed0(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearmasher0(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearblocks0(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 0, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearskilled1(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspeartimed1(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearmasher1(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearblocks1(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearskilled2(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspeartimed2(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearmasher2(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearblocks2(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearskilled3(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspeartimed3(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearmasher3(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearblocks3(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearskilled4(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.SKILLED, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspeartimed4(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.TIMED, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearmasher4(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.MASHER, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbossspear", timeoutTicks = 210)
    public void bossspearblocks4(GameTestHelper test) {
        SpearArena.fight(test, ROW, SpearArena.Mode.BLOCKS, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordskilled0(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordtimed0(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordmasher0(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordblocks0(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                0,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordskilled1(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordtimed1(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordmasher1(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordblocks1(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                1,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordskilled2(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordtimed2(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordmasher2(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordblocks2(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                2,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordskilled3(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordtimed3(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordmasher3(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordblocks3(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                3,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordskilled4(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.SKILLED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordtimed4(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.TIMED,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordmasher4(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.MASHER,
                4,
                true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "Spearbosssword", timeoutTicks = 210)
    public void bossswordblocks4(GameTestHelper test) {
        SpearArena.fight(
                test,
                new SpearArena.Table("minecraft:iron_sword", 2.1, 0, 0, 3),
                SpearArena.Mode.BLOCKS,
                4,
                true);
    }
}
