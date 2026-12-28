package io.github.virtuouz.slop.metals.impl;

import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.anvil.MetalAnvil;
import java.util.LinkedHashMap;
import java.util.List;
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
     * changes no fight.
     */
    private enum MetalTier implements Tier {
        COPPER("copper", 190, 5, 1, 13),
        STEEL("steel", 700, 7, 2, 12);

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
                            .component(
                                    DataComponents.TOOL, new Tool(List.of(), 1, 0)));

    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private MetalContent() {}

    public static void register() {
        ore("tin", MapColor.STONE, 3);
        ore("silver", MapColor.STONE, 3);
        metal("tin", MapColor.WOOL, 3);
        metal("silver", MapColor.METAL, 4);
        item("bronze_blend");
        metal("bronze", MapColor.COLOR_ORANGE, 4);
        item("steel_blend");
        metal("steel", MapColor.COLOR_GRAY, 6);
        // As a stone and an iron axe, which strike as hard as each other at their own pace.
        tools("copper", MetalTier.COPPER, 7, -3.2F, -1, -2);
        tools("steel", MetalTier.STEEL, 6, -3.1F, -2, -1);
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

    private static void ore(String metal, MapColor color, float hardness) {
        block(metal + "_ore", rock(color).strength(hardness, 3));
        block(
                "deepslate_" + metal + "_ore",
                rock(MapColor.DEEPSLATE).strength(hardness * 1.5F, 3).sound(SoundType.DEEPSLATE));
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
