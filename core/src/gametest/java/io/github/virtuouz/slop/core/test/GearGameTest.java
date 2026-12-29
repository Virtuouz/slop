package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.CoreConfig;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.core.impl.trait.Metals;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** Gear of another mod, with the core alone. */
public final class GearGameTest implements FabricGameTest {
    private static final ResourceLocation USE =
            ResourceLocation.fromNamespaceAndPath("slop_weapons", "use");
    private static final BlockPos TARGET = new BlockPos(2, 2, 2);

    /** What is registered in the core reaches servers whose players have no mods at all. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theCoreAloneAddsNothingToTheGame(GameTestHelper helper) {
        helper.assertFalse(FabricLoader.getInstance().isModLoaded("slop_weapons"), "Weapons");
        List<String> own = List.of("slop_core", "slop_weapons");
        BuiltInRegistries.REGISTRY.forEach(registry ->
                registry.keySet().stream()
                        .filter(key -> own.contains(key.getNamespace()))
                        .findFirst()
                        .ifPresent(key -> helper.fail(registry.key().location() + " has " + key)));
        helper.getLevel()
                .registryAccess()
                .registries()
                .filter(entry -> own.contains(entry.key().location().getNamespace()))
                // Data of a pack, which a game without the mod skips, and nothing at all is sent
                // without a trait. Here are some for other tests.
                .filter(entry -> !entry.key().equals(Metals.TRAITS))
                .findFirst()
                .ifPresent(entry -> helper.fail("A registry " + entry.key().location()));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEffectInAnArmorSlotActs(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET);
        wear(player, EquipmentSlot.CHEST, TestGear.piece(chest(), "thorn", 4, "jab", 3));

        Effects.fire(USE, player, pig);
        health(helper, pig, 6);

        // A swing with a bare hand does 1, and the core's own hook adds the effect.
        // Ticked first, so that the swing is a full one.
        for (int i = 0; i < 20; i++) {
            player.doTick();
        }
        pig.invulnerableTime = 0;
        player.attack(pig);
        health(helper, pig, 2);
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSameEffectOnASecondPieceCountsHalf(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET);
        wear(
                player,
                EquipmentSlot.HEAD,
                TestGear.piece(new ItemStack(Items.LEATHER_HELMET), "thorn", 2));
        wear(player, EquipmentSlot.CHEST, TestGear.piece(chest(), "thorn", 4, "vigor", 4));
        wear(
                player,
                EquipmentSlot.LEGS,
                TestGear.piece(new ItemStack(Items.LEATHER_LEGGINGS), "vigor", 6));
        // Once, with 4 and half of 2.
        Effects.fire(USE, player, pig);
        health(helper, pig, 5);
        helper.runAfterDelay(
                2,
                () -> {
                    // 20, and 6 and half of 4.
                    health(helper, player.getMaxHealth(), 28);
                    wear(player, EquipmentSlot.LEGS, ItemStack.EMPTY);
                    helper.runAfterDelay(
                            2,
                            () -> {
                                health(helper, player.getMaxHealth(), 24);
                                done(helper, player);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEffectForAnotherSlotSleeps(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        wear(
                player,
                EquipmentSlot.FEET,
                TestGear.piece(new ItemStack(Items.LEATHER_BOOTS), "head_only", 8));
        helper.runAfterDelay(
                2,
                () -> {
                    health(helper, player.getMaxHealth(), 20);
                    wear(
                            player,
                            EquipmentSlot.HEAD,
                            TestGear.piece(new ItemStack(Items.LEATHER_HELMET), "head_only", 8));
                    helper.runAfterDelay(
                            2,
                            () -> {
                                health(helper, player.getMaxHealth(), 28);
                                done(helper, player);
                            });
                });
    }

    // A batch of its own: it changes the config.
    @GameTest(template = EMPTY_STRUCTURE, batch = "gear_gems")
    public void gemsInArmorHaveTheirOwnLimit(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        // Nothing hurts a player who has just joined.
        for (int i = 0; i < 70; i++) {
            player.tick();
        }
        wear(player, EquipmentSlot.HEAD, gem(new ItemStack(Items.LEATHER_HELMET), "first"));
        wear(player, EquipmentSlot.CHEST, gem(chest(), "second"));
        wear(player, EquipmentSlot.LEGS, gem(new ItemStack(Items.LEATHER_LEGGINGS), "third"));
        count(helper, player, 2);
        // Both that work halve it: the core's own hook hands them the damage.
        player.invulnerableTime = 0;
        player.hurt(player.damageSources().genericKill(), 0);
        player.hurt(player.damageSources().magic(), 8);
        health(helper, player.getHealth(), 18);

        CoreConfig before = SlopCore.CONFIG.get();
        SlopCore.CONFIG.save(new CoreConfig(before.debugLogging(), before.gates(), 1));
        try {
            count(helper, player, 1);
        } finally {
            SlopCore.CONFIG.save(before);
        }

        // The same gem works once, and a weapon's gem doesn't work in armor.
        wear(player, EquipmentSlot.CHEST, gem(chest(), "first"));
        wear(
                player,
                EquipmentSlot.LEGS,
                gem(new ItemStack(Items.LEATHER_LEGGINGS), "weapons_only"));
        count(helper, player, 1);
        done(helper, player);
    }

    private static ItemStack chest() {
        return new ItemStack(Items.LEATHER_CHESTPLATE);
    }

    private static ItemStack gem(ItemStack stack, String gem) {
        return TestGear.gems(stack, TestGear.id(gem));
    }

    private static void count(GameTestHelper helper, ServerPlayer player, int count) {
        int active = GemBehaviors.active(player).size();
        helper.assertTrue(active == count, active + " gems at work, not " + count);
    }

    private static void health(GameTestHelper helper, LivingEntity entity, float health) {
        health(helper, entity.getHealth(), health);
    }

    private static void health(GameTestHelper helper, float found, float wanted) {
        helper.assertTrue(Math.abs(found - wanted) < 1e-3, "Health " + found + ", not " + wanted);
    }

    @SuppressWarnings("removal")
    private static ServerPlayer join(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static void wear(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
        player.setItemSlot(slot, stack);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTagSaysWhatIsSpecial(GameTestHelper helper) {
        helper.assertTrue(Gear.isSpecial(new ItemStack(Items.MACE)), "A mace is special");
        helper.assertFalse(Gear.isSpecial(new ItemStack(Items.IRON_SWORD)), "A sword is not");
        helper.assertFalse(Gear.isSpecial(ItemStack.EMPTY), "Nothing is not");
        helper.succeed();
    }
}
