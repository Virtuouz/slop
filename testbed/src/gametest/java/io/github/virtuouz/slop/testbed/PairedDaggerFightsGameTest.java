package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class PairedDaggerFightsGameTest implements FabricGameTest {
    private static final ScriptedFighter.Table ROW =
            new ScriptedFighter.Table("slop_weapons:dagger", 1.35, 1, 0, 1);

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void skilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void timed0(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void masher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void blocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void skilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void timed1(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void masher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void blocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void skilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void timed2(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void masher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void blocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void skilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void timed3(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void masher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void blocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void skilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void timed4(GameTestHelper test) {
        ScriptedFighter.fight(test, ROW, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void masher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.PAIR);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "PairedDaggerFightsGameTest", timeoutTicks = 210)
    public void blocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, ROW, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.PAIR);
    }
}
