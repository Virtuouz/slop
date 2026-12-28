package io.github.virtuouz.slop.packs.impl;

import io.github.virtuouz.slop.packs.SlopPacks;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeSerializer;

/** What the mod adds to the game's lists. */
public final class PackItems {
    public static final DataComponentType<PackContents> CONTENTS =
            DataComponentType.<PackContents>builder()
                    .persistent(PackContents.CODEC)
                    .networkSynchronized(PackContents.STREAM_CODEC)
                    .cacheEncoding()
                    .build();
    public static final MenuType<PackMenu> MENU =
            new ExtendedScreenHandlerType<>(PackMenu::new, PackMenu.Opened.STREAM_CODEC);
    static final RecipeSerializer<PackUpgrade> UPGRADE = new PackUpgrade.Serializer();
    private static final Map<PackKind, PackItem> ITEMS = new EnumMap<>(PackKind.class);

    /** For other things that hold things. Shulker boxes and packs need no tag. */
    private static final TagKey<Item> NOT_IN_PACKS =
            TagKey.create(Registries.ITEM, SlopPacks.id("not_in_packs"));

    private PackItems() {}

    public static void register() {
        Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE, SlopPacks.id("contents"), CONTENTS);
        for (PackKind kind : PackKind.ALL) {
            Item.Properties properties = new Item.Properties().stacksTo(1);
            if (kind == PackKind.NETHERITE) {
                properties.fireResistant();
            }
            ITEMS.put(
                    kind,
                    Registry.register(
                            BuiltInRegistries.ITEM,
                            SlopPacks.id(kind.id() + "_pack"),
                            new PackItem(kind, properties)));
        }
        Registry.register(BuiltInRegistries.MENU, SlopPacks.id("pack"), MENU);
        Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER, SlopPacks.id("pack_upgrade"), UPGRADE);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> ITEMS.values().forEach(entries::accept));
    }

    public static PackItem item(PackKind kind) {
        return ITEMS.get(kind);
    }

    /**
     * Whether it may go into a pack. Nothing that holds things itself, as space can't be nested.
     */
    static boolean fits(ItemStack stack) {
        return stack.getItem().canFitInsideContainerItems()
                && !stack.is(NOT_IN_PACKS)
                && stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                        .equals(ItemContainerContents.EMPTY);
    }
}
