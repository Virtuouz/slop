package io.github.virtuouz.slop.core.api.loot;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.ArrayList;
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
    private static final Map<ResourceLocation, Provider> EXTRAS = new LinkedHashMap<>();

    private LootRequests() {}

    /** Registering an ID again replaces it. */
    public static void register(ResourceLocation id, Provider provider) {
        PROVIDERS.put(id, provider);
    }

    /**
     * Registers something that may add items to every request, next to what a provider gives. So a
     * mod can add to a boss's reward that no mod asked it for. It isn't asked for a named item that
     * nobody has, as the caller then asks for another one.
     */
    public static void addTo(ResourceLocation id, Provider extra) {
        EXTRAS.put(id, extra);
    }

    /**
     * The items from the first provider that has any, and what others add to them. An empty list
     * means none has, and the caller drops its own reward instead.
     *
     * @param player who the loot is for, or null if nobody in particular, such as for a chest
     */
    public static List<ItemStack> create(
            LootRequest request, ServerLevel level, ServerPlayer player, RandomSource random) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Provider provider : PROVIDERS.values()) {
            stacks.addAll(ask(provider, request, level, player, random));
            if (!stacks.isEmpty()) {
                break;
            }
        }
        if (!stacks.isEmpty() || request.named().isEmpty()) {
            EXTRAS.values()
                    .forEach(extra -> stacks.addAll(ask(extra, request, level, player, random)));
        }
        return List.copyOf(stacks);
    }

    private static List<ItemStack> ask(
            Provider provider,
            LootRequest request,
            ServerLevel level,
            ServerPlayer player,
            RandomSource random) {
        return Guard.get(
                provider,
                () -> List.copyOf(provider.create(request, level, player, random)),
                List.of());
    }

    @FunctionalInterface
    public interface Provider {
        /** Returns an empty list for requests it can't answer. */
        List<ItemStack> create(
                LootRequest request, ServerLevel level, ServerPlayer player, RandomSource random);
    }
}
