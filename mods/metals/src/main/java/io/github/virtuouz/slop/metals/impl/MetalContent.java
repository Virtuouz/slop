package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.anvil.MetalAnvil;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/** Every item and block of the mod. What they mean is data. */
public final class MetalContent {
    /**
     * Between the game's tiers in durability and speed. They hit like the tier below, so the chain
     * changes no fight. Those on the level of diamond hit like it and mine like it: cobalt is
     * quicker and wears sooner, bloodiron slower and takes enchantments well.
     */
    private enum MetalTier implements Tier {
        COPPER("copper", 190, 5, 1, 13),
        STEEL("steel", 700, 7, 2, 12),
        COBALT("cobalt", 1250, 9, 3, 10),
        BLOODIRON("bloodiron", 1400, 7.5F, 3, 16);

        private final TagKey<Block> incorrect;
        private final TagKey<Item> ingots;
        private final int uses;
        private final float speed;
        private final float damage;
        private final int enchantment;

        MetalTier(String name, int uses, float speed, float damage, int enchantment) {
            this.incorrect =
                    TagKey.create(
                            Registries.BLOCK, SlopMetals.id("incorrect_for_" + name + "_tool"));
            this.ingots = TagKey.create(Registries.ITEM, SlopMetals.id(name + "_tool_materials"));
            this.uses = uses;
            this.speed = speed;
            this.damage = damage;
            this.enchantment = enchantment;
        }

        @Override
        public int getUses() {
            return uses;
        }

        @Override
        public float getSpeed() {
            return speed;
        }

        @Override
        public float getAttackDamageBonus() {
            return damage;
        }

        @Override
        public TagKey<Block> getIncorrectBlocksForDrops() {
            return incorrect;
        }

        @Override
        public int getEnchantmentValue() {
            return enchantment;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(ingots);
        }
    }

    public static final Item SMITHING_HAMMER =
            new Item(
                    new Item.Properties()
                            .stacksTo(1)
                            .component(DataComponents.TOOL, new Tool(List.of(), 1, 0)));

    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private MetalContent() {}

    public static void register() {
        ore("tin", MapColor.STONE);
        ore("silver", MapColor.STONE);
        // High mountains have no deepslate, and lava lies deeper than plain stone.
        block("cobalt_ore", rock(MapColor.STONE).strength(3, 3));
        raw("cobalt", MapColor.COLOR_BLUE);
        block("deepslate_bloodiron_ore", deepslate());
        raw("bloodiron", MapColor.COLOR_RED);
        metal("tin", MapColor.WOOL, 3);
        metal("silver", MapColor.METAL, 4);
        item("bronze_blend");
        metal("bronze", MapColor.COLOR_ORANGE, 4);
        item("steel_blend");
        metal("steel", MapColor.COLOR_GRAY, 6);
        metal("cobalt", MapColor.COLOR_BLUE, 6);
        metal("bloodiron", MapColor.COLOR_RED, 6);
        // As a stone and an iron axe, which strike as hard as each other at their own pace.
        tools("copper", MetalTier.COPPER, 7, -3.2F, -1, -2);
        tools("steel", MetalTier.STEEL, 6, -3.1F, -2, -1);
        for (MetalTier tier : List.of(MetalTier.COBALT, MetalTier.BLOODIRON)) {
            String name = tier.name().toLowerCase(Locale.ROOT);
            // Like the diamond ones.
            tools(name, tier, 5, -3, -3, 0);
            Item.Properties sword =
                    new Item.Properties().attributes(SwordItem.createAttributes(tier, 3, -2.4F));
            item(name + "_sword", new SwordItem(tier, sword));
        }
        block("nether_fired_furnace", NetherFiredFurnace.BLOCK);
        block("steel_anvil", MetalAnvil.STEEL);
        Registry.register(
                BuiltInRegistries.BLOCK, SlopMetals.id("netherite_anvil"), MetalAnvil.NETHERITE);
        item(
                "netherite_anvil",
                new BlockItem(MetalAnvil.NETHERITE, new Item.Properties().fireResistant()));
        // Only ever seen, in the hand of whoever works at an anvil. Nobody can have one.
        Registry.register(
                BuiltInRegistries.ITEM, SlopMetals.id("smithing_hammer"), SMITHING_HAMMER);
        Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                SlopMetals.id("metals"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.slop_metals"))
                        .icon(() -> new ItemStack(ITEMS.get("steel_pickaxe")))
                        .displayItems(
                                (parameters, output) -> ITEMS.values().forEach(output::accept))
                        .build());
    }

    private static void ore(String metal, MapColor color) {
        block(metal + "_ore", rock(color).strength(3, 3));
        block("deepslate_" + metal + "_ore", deepslate());
        raw(metal, color);
    }

    private static BlockBehaviour.Properties deepslate() {
        return rock(MapColor.DEEPSLATE).strength(4.5F, 3).sound(SoundType.DEEPSLATE);
    }

    private static void raw(String metal, MapColor color) {
        block("raw_" + metal + "_block", rock(color).strength(5, 6));
        item("raw_" + metal);
    }

    private static BlockBehaviour.Properties rock(MapColor color) {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops();
    }

    private static void metal(String name, MapColor color, float hardness) {
        item(name + "_ingot");
        item(name + "_nugget");
        block(
                name + "_block",
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .requiresCorrectToolForDrops()
                        .strength(hardness, 6)
                        .sound(SoundType.METAL));
    }

    private static void tools(
            String name, Tier tier, float axe, float axeSpeed, float hoe, float hoeSpeed) {
        Item.Properties pickaxe =
                new Item.Properties().attributes(DiggerItem.createAttributes(tier, 1, -2.8F));
        item(name + "_pickaxe", new PickaxeItem(tier, pickaxe));
        Item.Properties axes =
                new Item.Properties().attributes(DiggerItem.createAttributes(tier, axe, axeSpeed));
        item(name + "_axe", new AxeItem(tier, axes));
        Item.Properties shovel =
                new Item.Properties().attributes(DiggerItem.createAttributes(tier, 1.5F, -3));
        item(name + "_shovel", new ShovelItem(tier, shovel));
        Item.Properties hoes =
                new Item.Properties().attributes(DiggerItem.createAttributes(tier, hoe, hoeSpeed));
        item(name + "_hoe", new HoeItem(tier, hoes));
    }

    private static void block(String name, BlockBehaviour.Properties properties) {
        block(name, new Block(properties));
    }

    private static void block(String name, Block block) {
        Registry.register(BuiltInRegistries.BLOCK, SlopMetals.id(name), block);
        item(name, new BlockItem(block, new Item.Properties()));
    }

    private static void item(String name) {
        item(name, new Item(new Item.Properties()));
    }

    private static void item(String name, Item item) {
        ITEMS.put(name, Registry.register(BuiltInRegistries.ITEM, SlopMetals.id(name), item));
    }
}
