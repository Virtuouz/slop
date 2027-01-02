package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class RapierComparisonGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierskilled0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                0,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiertimed0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                0,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiermasher0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                0,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierblocks0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                0,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierskilled1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                1,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiertimed1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                1,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiermasher1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                1,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierblocks1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                1,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierskilled2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                2,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiertimed2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                2,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiermasher2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                2,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierblocks2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                2,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierskilled3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                3,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiertimed3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                3,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiermasher3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                3,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierblocks3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                3,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierskilled4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                4,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiertimed4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                4,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapiermasher4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                4,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlerapier", timeoutTicks = 1650)
    public void singlerapierblocks4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                4,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordskilled0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                0,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordtimed0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                0,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordmasher0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                0,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordblocks0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                0,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordskilled1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                1,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordtimed1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                1,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordmasher1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                1,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordblocks1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                1,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordskilled2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                2,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordtimed2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                2,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordmasher2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                2,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordblocks2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                2,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordskilled3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                3,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordtimed3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                3,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordmasher3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                3,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordblocks3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                3,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordskilled4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                4,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordtimed4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                4,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordmasher4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                4,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_singlesword", timeoutTicks = 1650)
    public void singleswordblocks4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                4,
                "single");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierskilled0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                0,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiertimed0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                0,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiermasher0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                0,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierblocks0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                0,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierskilled1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                1,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiertimed1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                1,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiermasher1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                1,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierblocks1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                1,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierskilled2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                2,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiertimed2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                2,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiermasher2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                2,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierblocks2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                2,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierskilled3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                3,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiertimed3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                3,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiermasher3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                3,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierblocks3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                3,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierskilled4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                4,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiertimed4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                4,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapiermasher4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                4,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_grouprapier", timeoutTicks = 1650)
    public void grouprapierblocks4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                4,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordskilled0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                0,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordtimed0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                0,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordmasher0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                0,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordblocks0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                0,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordskilled1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                1,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordtimed1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                1,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordmasher1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                1,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordblocks1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                1,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordskilled2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                2,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordtimed2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                2,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordmasher2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                2,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordblocks2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                2,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordskilled3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                3,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordtimed3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                3,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordmasher3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                3,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordblocks3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                3,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordskilled4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                4,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordtimed4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                4,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordmasher4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                4,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_groupsword", timeoutTicks = 1650)
    public void groupswordblocks4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                4,
                "group");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierskilled0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                0,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiertimed0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                0,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiermasher0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                0,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierblocks0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                0,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierskilled1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                1,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiertimed1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                1,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiermasher1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                1,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierblocks1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                1,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierskilled2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                2,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiertimed2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                2,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiermasher2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                2,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierblocks2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                2,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierskilled3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                3,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiertimed3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                3,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiermasher3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                3,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierblocks3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                3,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierskilled4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                4,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiertimed4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.TIMED,
                4,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapiermasher4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.MASHER,
                4,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bossrapier", timeoutTicks = 1650)
    public void bossrapierblocks4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:rapier", 2.55, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                4,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordskilled0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                0,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordtimed0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                0,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordmasher0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                0,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordblocks0(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                0,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordskilled1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                1,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordtimed1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                1,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordmasher1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                1,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordblocks1(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                1,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordskilled2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                2,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordtimed2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                2,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordmasher2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                2,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordblocks2(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                2,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordskilled3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                3,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordtimed3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                3,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordmasher3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                3,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordblocks3(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                3,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordskilled4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.SKILLED,
                4,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordtimed4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.TIMED,
                4,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordmasher4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.MASHER,
                4,
                "boss");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "rapier_bosssword", timeoutTicks = 1650)
    public void bossswordblocks4(GameTestHelper test) {
        RapierArena.fight(
                test,
                new RapierArena.Table("slop_weapons:sword", 1.45, 0, 0, 3),
                RapierArena.Mode.BLOCKS,
                4,
                "boss");
    }
}
