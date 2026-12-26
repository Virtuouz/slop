package io.github.virtuouz.slop.armor.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.core.api.gear.GearChances;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;

/** Another mod's armor, and what the tests share. */
public final class TestArmor implements ModInitializer {
    static Item shell;

    static final List<EquipmentSlot> SLOTS =
            List.of(
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET);
    static final List<Item> NETHERITE =
            List.of(
                    Items.NETHERITE_HELMET,
                    Items.NETHERITE_CHESTPLATE,
                    Items.NETHERITE_LEGGINGS,
                    Items.NETHERITE_BOOTS);

    @Override
    public void onInitialize() {
        Actions.register(KillZombies.ID, MapCodec.unit(new KillZombies()));
        GemBehaviors.register(NoGem.ID, MapCodec.unit(new NoGem()));
        Holder<ArmorMaterial> material =
                Registry.registerForHolder(
                        BuiltInRegistries.ARMOR_MATERIAL,
                        id("shell"),
                        new ArmorMaterial(
                                Map.of(ArmorItem.Type.CHESTPLATE, 9),
                                10,
                                SoundEvents.ARMOR_EQUIP_TURTLE,
                                () -> Ingredient.of(Items.BONE),
                                List.of(),
                                3,
                                0));
        shell =
                Registry.register(
                        BuiltInRegistries.ITEM,
                        id("shell"),
                        new ArmorItem(
                                material,
                                ArmorItem.Type.CHESTPLATE,
                                new Item.Properties().durability(400)));
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_armor_test", path);
    }

    /** Writes a roll as it is stored, such as {@code {tier:4}}. */
    static ItemStack rolled(Item item, String roll) {
        ItemStack stack = new ItemStack(item);
        CustomData.update(
                DataComponents.CUSTOM_DATA,
                stack,
                tag -> {
                    try {
                        tag.put("slop_armor:roll", TagParser.parseTag(roll));
                    } catch (CommandSyntaxException e) {
                        throw new IllegalStateException(e);
                    }
                });
        return stack;
    }

    static String effect(String name, double share) {
        return "{effects:[{id:'"
                + (name.contains(":") ? name : "slop_armor:" + name)
                + "',share:"
                + share
                + "d}]}";
    }

    static void near(GameTestHelper helper, double found, double wanted, String what) {
        helper.assertTrue(
                Math.abs(found - wanted) < 0.01, what + ": " + found + " instead of " + wanted);
    }

    /** A player in survival mode who can be hurt. Nobody ticks them but the test. */
    // The mock server player is what menus and equipment need.
    @SuppressWarnings("removal")
    static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> test) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.experienceLevel = 100;
        player.setInvulnerable(false);
        try {
            for (int i = 0; i < 70; i++) {
                player.tick();
            }
            test.accept(player);
        } finally {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            player.getInventory().clearContent();
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    /** Runs with every chance at this, and puts the settings back. */
    static void with(double chance, Runnable test) {
        ArmorConfig before = ArmorConfig.file().get();
        try {
            ArmorConfig.file()
                    .save(
                            new ArmorConfig(
                                    before.version(),
                                    true,
                                    before.found(),
                                    before.effects(),
                                    new GearChances(
                                            chance, chance, chance, chance, chance, chance, "rare"),
                                    before.excluded(),
                                    before.gemsPerPiece(),
                                    before.rerollMaterials(),
                                    before.rerollLevels(),
                                    before.weight(),
                                    before.trims(),
                                    before.freePieces(),
                                    before.gemChests()));
            test.run();
        } finally {
            ArmorConfig.file().save(before);
        }
    }

    /** A gem that does nothing. */
    private record NoGem() implements GemBehavior {
        private static final ResourceLocation ID = id("nothing");

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public List<Component> describe() {
            return List.of();
        }
    }

    /** What an action of another mod may do: a kill that counts as the player's own hit. */
    private record KillZombies() implements Action {
        private static final ResourceLocation ID = id("kill_zombies");

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public void run(EffectContext context) {
            context.target()
                    .filter(target -> target.getType() == EntityType.ZOMBIE)
                    .ifPresent(target ->
                            target.hurt(
                                    target.damageSources().playerAttack(context.owner()), 1000));
        }

        @Override
        public Component describe(double strength) {
            return Component.literal("dies");
        }
    }
}
