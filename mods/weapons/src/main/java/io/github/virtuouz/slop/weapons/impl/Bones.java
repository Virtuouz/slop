package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/**
 * The better bones, which vanilla has none of: from wither skeletons and from bosses. How many
 * there are is in the loot tables {@code slop_weapons:wither_bones} and {@code boss_bones}.
 */
final class Bones {
    static final Item WITHER = new Item(new Item.Properties());
    static final Item BOSS = new Item(new Item.Properties().fireResistant());

    private static final ResourceKey<LootTable> WITHER_TABLE = table("wither_bones");
    private static final ResourceKey<LootTable> BOSS_TABLE = table("boss_bones");

    private Bones() {}

    static void register() {
        Registry.register(BuiltInRegistries.ITEM, id("wither_bone"), WITHER);
        Registry.register(BuiltInRegistries.ITEM, id("boss_bone"), BOSS);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS)
                .register(entries -> {
                    entries.accept(WITHER);
                    entries.accept(BOSS);
                });
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            if (key.equals(EntityType.WITHER_SKELETON.getDefaultLootTable())) {
                add(table, WITHER_TABLE);
            } else if (key.equals(EntityType.WITHER.getDefaultLootTable())) {
                add(table, BOSS_TABLE);
            }
        });
        // The bosses of other Slop mods ask for a weapon, and the bones lie next to it.
        LootRequests.addTo(
                id("boss_bones"),
                (request, level, player, random) -> ofBoss(request) ? roll(level) : List.of());
    }

    /** Someone who asks for one kind of item wants only that. */
    private static boolean ofBoss(LootRequest request) {
        return request.source().equals(Optional.of(GearSource.BOSS))
                && request.type().isEmpty()
                && request.pool().isEmpty();
    }

    private static List<ItemStack> roll(ServerLevel level) {
        return level.getServer()
                .reloadableRegistries()
                .getLootTable(BOSS_TABLE)
                .getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY));
    }

    private static void add(LootTable.Builder table, ResourceKey<LootTable> more) {
        table.withPool(LootPool.lootPool().add(NestedLootTable.lootTableReference(more)));
    }

    private static ResourceKey<LootTable> table(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, id(name));
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, name);
    }
}
