package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.armor.impl.trim.MaterialData;
import io.github.virtuouz.slop.armor.impl.trim.PatternData;
import io.github.virtuouz.slop.armor.impl.trim.TrimData;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

/** The mod's data pack registries, synced so that players get the server's values. */
public final class ArmorRegistries {
    public static final ResourceKey<Registry<Loaded<FoundBase>>> FOUND_BASES =
            ResourceKey.createRegistryKey(SlopArmor.id("found_base"));
    public static final ResourceKey<Registry<Loaded<Rarity>>> RARITIES =
            ResourceKey.createRegistryKey(SlopArmor.id("rarity"));
    public static final ResourceKey<Registry<Loaded<EffectData>>> EFFECTS =
            ResourceKey.createRegistryKey(SlopArmor.id("effect"));
    public static final ResourceKey<Registry<Loaded<GemData>>> GEMS =
            ResourceKey.createRegistryKey(SlopArmor.id("gem"));

    public static final ResourceKey<Registry<Loaded<PatternData>>> TRIM_PATTERNS =
            ResourceKey.createRegistryKey(SlopArmor.id("trim_pattern"));
    public static final ResourceKey<Registry<Loaded<MaterialData>>> TRIM_MATERIALS =
            ResourceKey.createRegistryKey(SlopArmor.id("trim_material"));

    // An item is asked what it gives its wearer without any world at hand.
    private static volatile HolderLookup.Provider server;
    private static Supplier<HolderLookup.Provider> client = () -> null;

    private ArmorRegistries() {}

    static void register() {
        DynamicRegistries.registerSynced(FOUND_BASES, Loaded.codec(FoundBase.CODEC));
        DynamicRegistries.registerSynced(RARITIES, Loaded.codec(Rarity.CODEC));
        DynamicRegistries.registerSynced(EFFECTS, Loaded.codec(EffectData.CODEC));
        DynamicRegistries.registerSynced(GEMS, Loaded.codec(GemData.CODEC));
        DynamicRegistries.registerSynced(TRIM_PATTERNS, Loaded.codec(PatternData.CODEC));
        DynamicRegistries.registerSynced(TRIM_MATERIALS, Loaded.codec(MaterialData.CODEC));
        ServerLifecycleEvents.SERVER_STARTING.register(started -> {
            server = started.registryAccess();
            problems(server).forEach(SlopArmor.LOGGER::warn);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(stopped -> server = null);
    }

    /** The player's game says which world it is in. */
    public static void client(Supplier<HolderLookup.Provider> registries) {
        client = registries;
    }

    /** Those of the running world, or null between worlds. */
    public static HolderLookup.Provider current() {
        HolderLookup.Provider running = server;
        return running == null ? client.get() : running;
    }

    /** What a pack's author should hear about: each line names the file. */
    public static List<String> problems(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        Loaded.report(registries, FOUND_BASES, problems);
        Loaded.report(registries, RARITIES, problems);
        Loaded.report(registries, EFFECTS, problems);
        Loaded.report(registries, GEMS, problems);
        Loaded.report(registries, TRIM_PATTERNS, problems);
        Loaded.report(registries, TRIM_MATERIALS, problems);
        Shells.report(registries, problems);
        problems.addAll(TrimData.problems(registries));
        return problems;
    }
}
