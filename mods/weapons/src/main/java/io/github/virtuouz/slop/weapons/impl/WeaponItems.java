package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearLoot;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** Registers the items and what belongs to them. */
public final class WeaponItems {
    public static final Item SWORD = new WeaponItem();
    public static final Item DAGGER = new WeaponItem();
    public static final Item HAMMER = new WeaponItem();

    private WeaponItems() {}

    public static void register() {
        WeaponConfig.register();
        WeaponRegistries.register();
        WeaponComponent.register();
        item("sword", SWORD);
        item("dagger", DAGGER);
        item("hammer", HAMMER);
        Workbench.register();
        TwoHanded.register();
        Gear.register(
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "weapons"),
                new WeaponGear());
        Gems.register();
        Network.register();
        GearLoot.register(
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "weapon"),
                (request, level, random) ->
                        WeaponRoller.roll(request, level.registryAccess(), random)
                                .map(weapon ->
                                        Enchanting.found(weapon, level.registryAccess(), random)),
                WeaponComponent.SIZE);
        WeaponCommand.register();
        LootRequests.register(
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "weapons"),
                (request, level, player, random) ->
                        WeaponRoller.roll(request, level.registryAccess(), random).stream()
                                .map(weapon ->
                                        Enchanting.found(weapon, level.registryAccess(), random))
                                .toList());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
                .register(entries -> {
                    entries.accept(SWORD);
                    entries.accept(DAGGER);
                    entries.accept(HAMMER);
                });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            WeaponRegistries.problems(server.registryAccess()).forEach(SlopWeapons.LOGGER::warn);
            NamedWeapons.problems(server.registryAccess()).forEach(SlopWeapons.LOGGER::warn);
        });
    }

    private static void item(String name, Item item) {
        Registry.register(
                BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, name),
                item);
    }
}
