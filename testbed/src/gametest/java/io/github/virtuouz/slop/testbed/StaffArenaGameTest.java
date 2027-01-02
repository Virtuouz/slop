package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class StaffArenaGameTest implements FabricGameTest {
    private static final ScriptedFighter.Table STAFF =
            new ScriptedFighter.Table("slop_magic:force_staff", 3.4, 0, 2, 2);
    private static final ScriptedFighter.Table SWORD =
            new ScriptedFighter.Table("minecraft:iron_sword", 2.1, 0, 0, 3);

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffskilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstafftimed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffmasher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffblocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffskilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstafftimed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffmasher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffblocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffskilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstafftimed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffmasher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffblocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffskilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstafftimed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffmasher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffblocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffskilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstafftimed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffmasher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupstaff", timeoutTicks = 210)
    public void groupstaffblocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordskilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordtimed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordmasher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordblocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordskilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordtimed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordmasher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordblocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordskilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordtimed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordmasher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordblocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordskilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordtimed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordmasher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordblocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordskilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordtimed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordmasher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "groupsword", timeoutTicks = 210)
    public void groupswordblocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.GROUP);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffskilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstafftimed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffmasher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffblocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffskilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstafftimed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffmasher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffblocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffskilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstafftimed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffmasher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffblocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffskilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstafftimed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffmasher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffblocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffskilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstafftimed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffmasher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bossstaff", timeoutTicks = 210)
    public void bossstaffblocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, STAFF, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordskilled0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordtimed0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordmasher0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordblocks0(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 0, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordskilled1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordtimed1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordmasher1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordblocks1(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 1, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordskilled2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordtimed2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordmasher2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordblocks2(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 2, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordskilled3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordtimed3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordmasher3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordblocks3(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 3, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordskilled4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.SKILLED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordtimed4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.TIMED, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordmasher4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.MASHER, 4, ScriptedFighter.Arena.BOSS);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosssword", timeoutTicks = 210)
    public void bossswordblocks4(GameTestHelper test) {
        ScriptedFighter.fight(
                test, SWORD, ScriptedFighter.Mode.BLOCKS, 4, ScriptedFighter.Arena.BOSS);
    }
}
