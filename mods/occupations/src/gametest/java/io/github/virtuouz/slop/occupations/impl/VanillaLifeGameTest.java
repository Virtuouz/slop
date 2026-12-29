package io.github.virtuouz.slop.occupations.impl;

import static io.github.virtuouz.slop.occupations.impl.TestMobs.GRAVEDIGGER;
import static io.github.virtuouz.slop.occupations.impl.TestMobs.GUARD;
import static io.github.virtuouz.slop.occupations.impl.TestMobs.MARKSMAN;

import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** What the game lets these mobs do still works for one with an occupation. */
public final class VanillaLifeGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_raid")
    public void raidersStayInTheirRaid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 0, 4));
        Raid raid = new Raid(545, level, pos);
        OccupationConfig before = SlopOccupations.CONFIG.get();
        Vindicator vindicator = EntityType.VINDICATOR.create(level);
        Pillager captain = EntityType.PILLAGER.create(level);
        try {
            SlopOccupations.CONFIG.save(
                    new OccupationConfig(
                            OccupationConfig.DEFAULT.version(),
                            true,
                            0,
                            true,
                            0,
                            0,
                            100,
                            4,
                            GearRules.DEFAULT,
                            Spawns.DEFAULT,
                            Mining.DEFAULT));
            raid.joinRaid(1, vindicator, pos, false);
            captain.setPatrolLeader(true);
            raid.setLeader(1, captain);
            raid.joinRaid(1, captain, pos, false);
        } finally {
            SlopOccupations.CONFIG.save(before);
        }
        helper.assertTrue(
                Occupied.of(vindicator).equals(Optional.of(GUARD)), "A raid without a guard");
        helper.assertTrue(Occupied.of(captain).isPresent(), "The captain has no occupation");
        helper.assertTrue(
                captain.getItemBySlot(EquipmentSlot.HEAD).is(Items.WHITE_BANNER),
                "The captain lost the banner");
        helper.assertTrue(captain.isCaptain(), "The captain is none any more");
        for (Raider raider : List.of(vindicator, captain)) {
            helper.assertTrue(
                    raider.getCurrentRaid() == raid && raid.getTotalRaidersAlive() == 2,
                    "The raid lost " + raider);
        }
        captain.discard();
        vindicator.discard();
        helper.succeed();
    }

    /** A raid enchants weapons before the raider appears. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aWeaponThatFitsStays(GameTestHelper helper) {
        Vindicator vindicator = TestMobs.plain(helper, EntityType.VINDICATOR);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        axe.enchant(
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SHARPNESS),
                3);
        vindicator.setItemSlot(EquipmentSlot.MAINHAND, axe.copy());
        Occupied.give(vindicator, GUARD);
        helper.assertTrue(
                ItemStack.matches(vindicator.getMainHandItem(), axe),
                "It holds " + vindicator.getMainHandItem());
        vindicator.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_turns", timeoutTicks = 100)
    public void aZombifiedPiglinIsAGuardNoMore(GameTestHelper helper) {
        Piglin piglin = TestMobs.with(helper, EntityType.PIGLIN, GUARD);
        ItemStack weapon = piglin.getMainHandItem().copy();
        CompoundTag saved = new CompoundTag();
        piglin.save(saved);
        saved.putBoolean("IsImmuneToZombification", false);
        saved.putInt("TimeInOverworld", 299);
        TestMobs.load(helper, piglin, saved);
        helper.succeedWhen(() -> {
            List<ZombifiedPiglin> turned =
                    helper.getEntities(EntityType.ZOMBIFIED_PIGLIN, new BlockPos(4, 0, 4), 5);
            helper.assertTrue(turned.size() == 1, "It didn't turn");
            helper.assertTrue(Occupied.of(turned.getFirst()).isEmpty(), "It is still a guard");
            helper.assertTrue(
                    ItemStack.matches(turned.getFirst().getMainHandItem(), weapon),
                    "It lost its weapon");
            turned.getFirst().discard();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoTurnsIntoAMobOfTheFileKeepsIt(GameTestHelper helper) {
        Husk husk = TestMobs.with(helper, EntityType.HUSK, GRAVEDIGGER);
        Zombie zombie = husk.convertTo(EntityType.ZOMBIE, true);
        helper.assertTrue(
                Occupied.of(zombie).equals(Optional.of(GRAVEDIGGER)), "It should go on digging");
        helper.assertTrue(zombie.getMainHandItem().is(Items.IRON_SHOVEL), "Without a shovel");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_barter", timeoutTicks = 400)
    public void guardsStillBarter(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        Piglin piglin = TestMobs.with(helper, EntityType.PIGLIN, GUARD);
        ItemStack weapon = piglin.getMainHandItem().copy();
        helper.spawnItem(Items.GOLD_INGOT, 4, 0, 3);
        boolean[] admired = {false};
        helper.onEachTick(() -> admired[0] |= piglin.getOffhandItem().is(Items.GOLD_INGOT));
        helper.succeedWhen(() -> {
            helper.assertTrue(admired[0], "It didn't take the gold");
            helper.assertTrue(piglin.getOffhandItem().isEmpty(), "It still looks at the gold");
            List<ItemEntity> given =
                    helper.getLevel()
                            .getEntitiesOfClass(
                                    ItemEntity.class, piglin.getBoundingBox().inflate(8));
            helper.assertTrue(!given.isEmpty(), "It gave nothing for the gold");
            helper.assertTrue(
                    ItemStack.matches(piglin.getMainHandItem(), weapon), "It lost its weapon");
            given.forEach(ItemEntity::discard);
            piglin.discard();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGuardDoesntTakeACrossbowInstead(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        Piglin ordinary = TestMobs.plain(helper, EntityType.PIGLIN);
        ordinary.setItemSlot(EquipmentSlot.MAINHAND, sword.copy());
        helper.assertFalse(
                ordinary.equipItemIfPossible(new ItemStack(Items.CROSSBOW)).isEmpty(),
                "Piglins like crossbows better");
        Piglin guard = TestMobs.plain(helper, EntityType.PIGLIN);
        guard.setItemSlot(EquipmentSlot.MAINHAND, sword.copy());
        Occupied.give(guard, GUARD);
        helper.assertTrue(
                guard.equipItemIfPossible(new ItemStack(Items.CROSSBOW)).isEmpty(),
                "A guard put its sword away");
        helper.assertFalse(
                guard.equipItemIfPossible(new ItemStack(Items.GOLDEN_SWORD)).isEmpty(),
                "Piglins like a golden sword better");
        ordinary.discard();
        guard.discard();
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    /** Two players: gold still calms, and only for the one who wears it. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_gold", timeoutTicks = 200)
    public void goldStillCalms(GameTestHelper helper) {
        TestMobs.walls(helper, 4);
        Party party = new Party(helper);
        ServerPlayer golden = party.join(new Vec3(2.5, 0, 2.5));
        golden.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        ServerPlayer plain = party.join(new Vec3(5.5, 0, 5.5));
        plain.setItemSlot(EquipmentSlot.CHEST, unbreakable(Items.NETHERITE_CHESTPLATE));
        Piglin guard = TestMobs.with(helper, EntityType.PIGLIN, GUARD);
        Piglin marksman = TestMobs.with(helper, EntityType.PIGLIN, MARKSMAN);
        helper.runAtTickTime(
                60,
                () -> {
                    for (Mob mob : List.of(guard, marksman)) {
                        var target = mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET);
                        helper.assertTrue(
                                target.isPresent() && target.get() == plain,
                                "It should be after the one without gold, but has " + target);
                    }
                    // Who comes next, once that one is gone.
                    party.leave(plain);
                });
        helper.runAtTickTime(
                140,
                () -> {
                    for (Mob mob : List.of(guard, marksman)) {
                        helper.assertTrue(
                                mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).isEmpty(),
                                "It attacks somebody with gold");
                        mob.discard();
                    }
                    party.close();
                    helper.succeed();
                });
    }

    private static ItemStack unbreakable(net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        return stack;
    }
}
