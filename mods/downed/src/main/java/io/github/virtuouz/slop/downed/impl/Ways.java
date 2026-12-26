package io.github.virtuouz.slop.downed.impl;

import io.github.virtuouz.slop.downed.SlopDowned;
import io.github.virtuouz.slop.downed.api.Way;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** All ways to get up: this mod's own, those of other mods and those of data packs. */
public final class Ways {
    /** A friend's hand. */
    public static final ResourceLocation HAND = SlopDowned.id("hand");

    private static final Map<ResourceLocation, Way> OWN = new ConcurrentHashMap<>();
    private static volatile Map<ResourceLocation, WayFiles.Entry> loaded = Map.of();

    static {
        register(
                HAND,
                new Way() {
                    @Override
                    public int ticks(Attempt attempt) {
                        return (int) Math.round(SlopDowned.CONFIG.get().helpSeconds() * 20);
                    }

                    @Override
                    public float health(Attempt attempt) {
                        return (float) SlopDowned.CONFIG.get().risenHealthPercent() / 100;
                    }

                    @Override
                    public boolean possible(Attempt attempt) {
                        return !attempt.alone();
                    }
                });
    }

    private Ways() {}

    public static void register(ResourceLocation id, Way way) {
        if (OWN.putIfAbsent(id, way) != null) {
            throw new IllegalStateException("There is already a way up called " + id);
        }
    }

    static void load(Map<ResourceLocation, WayFiles.Entry> files) {
        loaded = Map.copyOf(files);
    }

    static Map<ResourceLocation, WayFiles.Entry> loaded() {
        return loaded;
    }

    static Optional<Way> get(ResourceLocation id) {
        return Optional.<Way>ofNullable(OWN.get(id)).or(() -> Optional.ofNullable(loaded.get(id)));
    }

    /** The data packs' way that this item sets off, the first by ID if there are several. */
    static Optional<ResourceLocation> by(WayFiles.How how, ItemStack stack) {
        return loaded.entrySet().stream()
                .filter(entry -> entry.getValue().how() == how && entry.getValue().takes(stack))
                .map(Map.Entry::getKey)
                .min(ResourceLocation::compareTo);
    }
}
