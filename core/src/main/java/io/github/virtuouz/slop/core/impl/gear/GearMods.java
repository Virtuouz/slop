package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.GearMod;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/** The registered gear mods, and the hooks that start with the first one. */
public final class GearMods {
    // By ID, so that the order doesn't follow the order in which mods start.
    private static final Map<ResourceLocation, GearMod> MODS = new TreeMap<>();

    private GearMods() {}

    public static void register(ResourceLocation id, GearMod mod) {
        boolean first = MODS.isEmpty();
        if (MODS.putIfAbsent(id, mod) != null) {
            throw new IllegalStateException("There is already a gear mod " + id);
        }
        if (first) {
            EffectHooks.register();
        }
    }

    public static Collection<GearMod> all() {
        return MODS.values();
    }
}
