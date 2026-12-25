package io.github.virtuouz.slop.weapons.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * Items for the kinds of packs without code. Items have to be there before any data is read, so a
 * pack that is a mod names them in its {@code fabric.mod.json}:
 *
 * <pre>"custom": { "slop_weapons:items": ["glaive"] }</pre>
 *
 * <p>A mistake in there is reported and skipped: it is no reason for the game not to start.
 */
public final class PackItems {
    static final String KEY = "slop_weapons:items";

    private static final Map<ResourceLocation, Item> ITEMS = new TreeMap<>();
    private static final List<String> PROBLEMS = new ArrayList<>();

    private PackItems() {}

    static void register() {
        FabricLoader.getInstance().getAllMods().stream()
                .map(ModContainer::getMetadata)
                .filter(mod -> mod.containsCustomValue(KEY))
                .sorted(Comparator.comparing(ModMetadata::getId))
                .forEach(PackItems::register);
    }

    private static void register(ModMetadata mod) {
        CustomValue names = mod.getCustomValue(KEY);
        if (names.getType() != CustomValue.CvType.ARRAY) {
            problem(mod, "is no list of names");
            return;
        }
        for (CustomValue value : names.getAsArray()) {
            if (value.getType() != CustomValue.CvType.STRING) {
                problem(mod, "holds something that is no name");
                continue;
            }
            String name = value.getAsString();
            ResourceLocation id = ResourceLocation.tryBuild(mod.getId(), name);
            if (id == null || name.isEmpty()) {
                problem(
                        mod,
                        "names \""
                                + name
                                + "\". Only small letters, digits and _ - . / are allowed,"
                                + " without the mod's ID");
            } else if (BuiltInRegistries.ITEM.containsKey(id)) {
                problem(mod, "names \"" + name + "\", but there is an item " + id + " already");
            } else {
                ITEMS.put(id, WeaponItems.register(id));
            }
        }
    }

    private static void problem(ModMetadata mod, String what) {
        PROBLEMS.add("Mod " + mod.getName() + " (" + mod.getId() + "): " + KEY + " " + what);
    }

    /** What the makers of those packs should hear about: each line names the mod. */
    public static List<String> problems() {
        List<String> problems = new ArrayList<>(PROBLEMS);
        ITEMS.forEach((id, item) -> {
            // Its own code, which ran later.
            if (BuiltInRegistries.ITEM.get(id) != item) {
                problems.add(
                        "Mod "
                                + id.getNamespace()
                                + " registers the item "
                                + id
                                + " itself, so it can't be in "
                                + KEY
                                + " too");
            }
        });
        return problems;
    }
}
