package io.github.virtuouz.slop.weapons.impl.arrow;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;

public final class Arrows {
    public static final DataComponentType<ArrowParts> PARTS =
            DataComponentType.<ArrowParts>builder().persistent(ArrowParts.CODEC).build();
    public static final DataComponentType<ResourceLocation> RARITY =
            DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC)
                    .build();

    public static final Item BUNDLE =
            new Item(
                    new Item.Properties()
                            .component(
                                    PARTS,
                                    new ArrowParts(
                                            id("broadhead"), id("iron"), Optional.empty()))) {
                @Override
                public void appendHoverText(
                        ItemStack stack,
                        TooltipContext context,
                        List<Component> lines,
                        TooltipFlag flag) {
                    describe(stack, context.registries(), lines);
                }
            };
    public static final Item ARROW =
            new ArrowItem(
                    new Item.Properties()
                            .component(
                                    PARTS,
                                    new ArrowParts(
                                            id("broadhead"),
                                            id("iron"),
                                            Optional.of(id("wood"))))) {
                @Override
                public void appendHoverText(
                        ItemStack stack,
                        TooltipContext context,
                        List<Component> lines,
                        TooltipFlag flag) {
                    describe(stack, context.registries(), lines);
                }
            };
    public static final Item QUIVER =
            new Item(new Item.Properties().stacksTo(1).component(RARITY, id("common"))) {
                @Override
                public void appendHoverText(
                        ItemStack stack,
                        TooltipContext context,
                        List<Component> lines,
                        TooltipFlag flag) {
                    ResourceLocation rarity = stack.get(RARITY);
                    if (rarity == null || context.registries() == null) return;
                    WeaponRegistries.get(context.registries(), WeaponRegistries.RARITIES, rarity)
                            .ifPresentOrElse(
                                    r ->
                                            lines.add(
                                                    name("rarity", rarity)
                                                            .copy()
                                                            .withColor(r.color().getValue())),
                                    () -> lines.add(unknown(rarity)));
                }
            };

    private Arrows() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    public static void register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("arrow_parts"), PARTS);
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("quiver_rarity"), RARITY);
        Registry.register(BuiltInRegistries.ITEM, id("arrowheads"), BUNDLE);
        Registry.register(BuiltInRegistries.ITEM, id("arrow"), ARROW);
        Registry.register(BuiltInRegistries.ITEM, id("quiver"), QUIVER);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("fletching"), Fletching.TYPE);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    entries.accept(BUNDLE);
                    entries.accept(ARROW);
                    entries.accept(QUIVER);
                });
        var table = ResourceKey.create(Registries.LOOT_TABLE, id("archery"));
        LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
            if (key.equals(BuiltInLootTables.SIMPLE_DUNGEON))
                builder.withPool(
                        LootPool.lootPool().add(NestedLootTable.lootTableReference(table)));
        });
    }

    public static Optional<ArrowParts> bundle(ItemStack stack) {
        return stack.is(BUNDLE)
                ? Optional.ofNullable(stack.get(PARTS)).filter(p -> p.shaft().isEmpty())
                : Optional.empty();
    }

    public static Optional<ItemStack> upgrade(
            ItemStack stack, ResourceLocation material, HolderLookup.Provider registries) {
        return bundle(stack)
                .filter(p -> p.effect(registries).isPresent())
                .map(p -> new ArrowParts(p.head(), material, Optional.empty()))
                .filter(p -> p.effect(registries).isPresent())
                .map(parts -> {
                    stack.set(PARTS, parts);
                    return stack;
                });
    }

    private static Component name(String kind, ResourceLocation id) {
        return Component.translatableWithFallback(id.toLanguageKey(kind), id.toString());
    }

    private static Component unknown(ResourceLocation id) {
        return Component.translatable("tooltip.slop_weapons.unknown.arrow_part", id.toString())
                .withStyle(ChatFormatting.RED);
    }

    private static String seconds(int ticks) {
        return BigDecimal.valueOf(ticks * 5L, 2).stripTrailingZeros().toPlainString();
    }

    private static void describe(
            ItemStack stack, HolderLookup.Provider registries, List<Component> lines) {
        ArrowParts p = stack.get(PARTS);
        if (p == null || registries == null) return;
        lines.add(
                Component.translatable(
                        "tooltip.slop_weapons.arrow_head",
                        name("material", p.material()),
                        name("arrow_head", p.head())));
        p.shaft().ifPresent(id -> lines.add(name("shaft", id)));
        if (WeaponRegistries.get(registries, WeaponRegistries.ARROW_HEADS, p.head()).isEmpty())
            lines.add(unknown(p.head()));
        if (WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, p.material()).isEmpty())
            lines.add(unknown(p.material()));
        p.effect(registries)
                .ifPresent(effect -> {
                    if (effect.damage() > 0)
                        lines.add(
                                Component.translatable(
                                        "tooltip.slop_weapons.broadhead", effect.damage()));
                    if (effect.slow() > 0)
                        lines.add(
                                Component.translatable(
                                        "tooltip.slop_weapons.hook",
                                        effect.slow(),
                                        seconds(effect.ticks()),
                                        seconds(effect.bossTicks())));
                });
        p.shaft()
                .ifPresent(id ->
                        WeaponRegistries.get(registries, WeaponRegistries.SHAFTS, id)
                                .ifPresentOrElse(
                                        shaft -> {
                                            if (shaft.lessDrop() == 0 && shaft.lessDamage() == 0)
                                                lines.add(
                                                        Component.translatable(
                                                                "tooltip.slop_weapons.normal_flight"));
                                            else
                                                lines.add(
                                                        Component.translatable(
                                                                "tooltip.slop_weapons.shaft",
                                                                shaft.lessDrop(),
                                                                shaft.lessDamage()));
                                        },
                                        () -> lines.add(unknown(id))));
    }
}
