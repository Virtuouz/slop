package io.github.virtuouz.slop.core.api.loot;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Asks whichever mod makes loot for items, so the mod that drops them needn't know it. */
public final class LootRequests {
    private static final Map<ResourceLocation, Provider> PROVIDERS = new LinkedHashMap<>();

    private LootRequests() {}

    /** Registering an ID again replaces it. */
    public static void register(ResourceLocation id, Provider provider) {
        PROVIDERS.put(id, provider);
    }

    /**
     * The items from the first provider that has any. An empty list means none has, and the caller
     * drops its own reward instead.
     *
     * @param player who the loot is for, or null if nobody in particular, such as for a chest
     */
    public static List<ItemStack> create(
            LootRequest request, ServerLevel level, ServerPlayer player, RandomSource random) {
        for (Provider provider : PROVIDERS.values()) {
            List<ItemStack> stacks =
                    Guard.get(
                            provider,
                            () -> List.copyOf(provider.create(request, level, player, random)),
                            List.of());
            if (!stacks.isEmpty()) {
                return stacks;
            }
        }
        return List.of();
    }

    @FunctionalInterface
    public interface Provider {
        /** Returns an empty list for requests it can't answer. */
        List<ItemStack> create(
                LootRequest request, ServerLevel level, ServerPlayer player, RandomSource random);
    }
}
