package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearLoot;
import io.github.virtuouz.slop.core.api.loot.LootRequests;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.arrow.Arrows;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** Registers the items and what belongs to them. */
public final class WeaponItems {
    private static final List<Item> ALL = new CopyOnWriteArrayList<>();

    public static final Item SHORT_BOW = new BowWeapon("short_limbs", 1.25);
    public static final Item LONG_BOW = new BowWeapon("long_limbs", 0.8);
    public static final Item SWORD = new MeleeWeapon();
    public static final Item DAGGER = new MeleeWeapon();
    public static final Item GREAT_HAMMER =
            new MeleeWeapon(new WeaponEntries.Parts("great_hammer_c", "great_haft", 6, 0.8, true));
    public static final Item HAMMER = new MeleeWeapon();
    public static final Item ULTRA_GREATSWORD =
            new MeleeWeapon(new WeaponEntries.Parts("coulter", "long_handle", 9, 0.8, true));

    private WeaponItems() {}

    public static void register() {
        WeaponConfig.register();
        WeaponRegistries.register();
        WeaponComponent.register();
        register(id("sword"), SWORD);
        register(id("dagger"), DAGGER);
        register(id("hammer"), HAMMER);
        register(id("great_hammer"), GREAT_HAMMER);
        register(id("ultra_greatsword"), ULTRA_GREATSWORD);
        register(id("short_bow"), SHORT_BOW);
        register(id("long_bow"), LONG_BOW);
        WeaponEntries.ITEMS.forEach((name, entry) -> register(id(name), new MeleeWeapon(entry)));
        Registry.register(BuiltInRegistries.ITEM, LooseBlade.id(), LooseBlade.ITEM);
        Bones.register();
        Arrows.register();
        PackItems.register();
        Workbench.register();
        TwoHanded.register();
        WeaponGear gear = new WeaponGear();
        Gear.register(ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "weapons"), gear);
        Gear.registerUpgrades(
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "material_upgrade"),
                gear);
        Gems.register();
        SpellActions.register();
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
                .register(entries ->
                        ALL.stream()
                                .filter(item -> {
                                    var id = BuiltInRegistries.ITEM.getKey(item);
                                    var entry = WeaponEntries.ITEMS.get(id.getPath());
                                    return !id.getNamespace().equals(SlopWeapons.MOD_ID)
                                            || entry == null
                                            || entry.combatTab();
                                })
                                .forEach(entries::accept));
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            WeaponRegistries.problems(server.registryAccess()).forEach(SlopWeapons.LOGGER::warn);
            NamedWeapons.problems(server.registryAccess()).forEach(SlopWeapons.LOGGER::warn);
            PackItems.problems().forEach(SlopWeapons.LOGGER::warn);
            Kinds kinds = Kinds.of(server.registryAccess());
            kinds.problems().forEach(SlopWeapons.LOGGER::warn);
            if (!kinds.gaps().isEmpty()) {
                SlopWeapons.LOGGER.info(
                        "These heads and handles make no kind of weapon: {}",
                        String.join(", ", kinds.gaps()));
            }
        });
    }

    /** Every weapon of ours, also the items of packs and other mods. */
    public static List<Item> all() {
        return Collections.unmodifiableList(ALL);
    }

    /** A new item for a kind of weapon. */
    public static Item register(ResourceLocation id) {
        return register(id, new MeleeWeapon());
    }

    private static Item register(ResourceLocation id, Item item) {
        ALL.add(Registry.register(BuiltInRegistries.ITEM, id, item));
        return item;
    }

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, name);
    }
}
