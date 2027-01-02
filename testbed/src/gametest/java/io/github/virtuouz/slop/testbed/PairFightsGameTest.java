package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

// The standard policies and warning seeds against both fixtures.
public final class PairFightsGameTest implements FabricGameTest {
    private static final ScriptedFighter.Table IRON_SWORD =
            new ScriptedFighter.Table("minecraft:iron_sword", 2.1, 0, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_group", timeoutTicks = 210)
    public void iron_sword_group_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_iron_sword_boss", timeoutTicks = 210)
    public void iron_sword_boss_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, IRON_SWORD, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }

    private static final ScriptedFighter.Table GREAT_HAMMER =
            new ScriptedFighter.Table("slop_weapons:great_hammer", 2.4, 1, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_group", timeoutTicks = 210)
    public void great_hammer_group_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_great_hammer_boss", timeoutTicks = 210)
    public void great_hammer_boss_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, GREAT_HAMMER, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }

    // Keep the wide sweeps in reach of the row while stepping out for counters.
    private static final ScriptedFighter.Table WIDE_SCYTHE =
            new ScriptedFighter.Table("slop_weapons:scythe", 1.65, 0, 2, 3);
    private static final ScriptedFighter.Table SCYTHE =
            new ScriptedFighter.Table("slop_weapons:scythe", 2.2, 0, 2, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, WIDE_SCYTHE, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, WIDE_SCYTHE, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, WIDE_SCYTHE, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, WIDE_SCYTHE, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, WIDE_SCYTHE, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_group", timeoutTicks = 210)
    public void scythe_group_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_scythe_boss", timeoutTicks = 210)
    public void scythe_boss_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SCYTHE, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }
}
