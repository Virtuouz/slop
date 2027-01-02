package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Same seeds, warnings and policies for the two equipment sets. */
public final class KnightFightsGameTest implements FabricGameTest {
    private static final ScriptedFighter.Table TABLE =
            new ScriptedFighter.Table("minecraft:iron_sword", 2.1, 0, 0, 3);

    private static void compare(
            GameTestHelper test,
            boolean knight,
            boolean boss,
            ScriptedFighter.Mode mode,
            int seed) {
        var table =
                knight ? new ScriptedFighter.Table("minecraft:iron_sword", 1.45, 0, 0, 3) : TABLE;
        var bot = ScriptedFighter.fight(test, table, mode, seed);
        measure(test, bot.actor(), bot.target(), knight, boss, mode.name(), seed);
    }

    static void measure(
            GameTestHelper test,
            net.minecraft.server.level.ServerPlayer player,
            Mob primary,
            boolean knight,
            boolean boss,
            String mode,
            int seed) {
        if (knight) {
            var shield = new ItemStack(Items.SHIELD);
            player.setItemSlot(EquipmentSlot.OFFHAND, shield);
        }
        var foes = new ArrayList<Mob>();
        foes.add(primary);
        if (boss) primary.getAttribute(Attributes.SCALE).setBaseValue(2);
        else
            for (int side : new int[] {-1, 1}) {
                var other = EntityType.HUSK.create(test.getLevel());
                other.moveTo(primary.position().add(side * .85, 0, 0));
                other.setNoAi(true);
                AffixedMobs.assign(other, Tier.NONE, List.of(), false);
                test.getLevel().addFreshEntity(other);
                other.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                other.getAttribute(Attributes.ARMOR).setBaseValue(15);
                other.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                other.setHealth(500);
                foes.add(other);
            }
        test.runAfterDelay(
                165,
                () -> {
                    double damage = foes.stream().mapToDouble(m -> 500 - m.getHealth()).sum();
                    System.out.printf(
                            java.util.Locale.ROOT,
                            "PAIR,%s,%s,%s,%d,%.3f%n",
                            knight ? "knight" : "sword",
                            boss ? "boss" : "group",
                            mode,
                            seed,
                            damage);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightSkilled0(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightSkilled1(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightSkilled2(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightSkilled3(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightSkilled4(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightTimed0(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightTimed1(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightTimed2(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightTimed3(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightTimed4(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightMasher0(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightMasher1(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightMasher2(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightMasher3(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightMasher4(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightBlocks0(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightBlocks1(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightBlocks2(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightBlocks3(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_knight", timeoutTicks = 210)
    public void bossKnightBlocks4(GameTestHelper test) {
        compare(test, true, true, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordSkilled0(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordSkilled1(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordSkilled2(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordSkilled3(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordSkilled4(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordTimed0(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordTimed1(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordTimed2(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordTimed3(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordTimed4(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordMasher0(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordMasher1(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordMasher2(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordMasher3(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordMasher4(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordBlocks0(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordBlocks1(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordBlocks2(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordBlocks3(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_boss_sword", timeoutTicks = 210)
    public void bossSwordBlocks4(GameTestHelper test) {
        compare(test, false, true, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightSkilled0(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightSkilled1(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightSkilled2(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightSkilled3(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightSkilled4(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightTimed0(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightTimed1(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightTimed2(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightTimed3(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightTimed4(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightMasher0(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightMasher1(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightMasher2(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightMasher3(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightMasher4(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightBlocks0(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightBlocks1(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightBlocks2(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightBlocks3(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_knight", timeoutTicks = 210)
    public void groupKnightBlocks4(GameTestHelper test) {
        compare(test, true, false, ScriptedFighter.Mode.BLOCKS, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordSkilled0(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.SKILLED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordSkilled1(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.SKILLED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordSkilled2(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.SKILLED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordSkilled3(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.SKILLED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordSkilled4(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.SKILLED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordTimed0(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.TIMED, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordTimed1(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.TIMED, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordTimed2(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.TIMED, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordTimed3(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.TIMED, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordTimed4(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.TIMED, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordMasher0(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.MASHER, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordMasher1(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.MASHER, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordMasher2(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.MASHER, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordMasher3(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.MASHER, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordMasher4(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.MASHER, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordBlocks0(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.BLOCKS, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordBlocks1(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.BLOCKS, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordBlocks2(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.BLOCKS, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordBlocks3(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.BLOCKS, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "pair_group_sword", timeoutTicks = 210)
    public void groupSwordBlocks4(GameTestHelper test) {
        compare(test, false, false, ScriptedFighter.Mode.BLOCKS, 4);
    }
}
