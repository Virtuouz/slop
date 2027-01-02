package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class FlailArenaGameTest implements FabricGameTest {
    private static final ScriptedFighter.Table FLAIL =
            new ScriptedFighter.Table("slop_weapons:flail", 2.31, 1, 1, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "FlailArenaGameTestFlailboss", timeoutTicks = 210)
    public void Flailboss_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_timed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_timed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_timed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_timed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_timed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            batch = "FlailArenaGameTestFlailgroup",
            timeoutTicks = 210)
    public void Flailgroup_blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, FLAIL, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }
}
