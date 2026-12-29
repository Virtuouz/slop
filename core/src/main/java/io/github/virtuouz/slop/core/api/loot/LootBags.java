package io.github.virtuouz.slop.core.api.loot;

import io.github.virtuouz.slop.core.impl.loot.BagKinds;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * Bags of loot that belong to one player and are opened by hand. What is in one is only drawn then.
 *
 * <p>A kind of bag is a data file, {@code data/<namespace>/slop_loot_bag/<path>.json}. Call these
 * on the server thread.
 */
public final class LootBags {
    private LootBags() {}

    /**
     * Hands a bag to a player. It goes into the inventory, or to their feet if that is full.
     * Whoever is dead or not there gets it once they are back, also after a restart.
     *
     * @return false if no data pack has this kind, and then nobody gets anything
     */
    public static boolean give(MinecraftServer server, UUID player, ResourceLocation kind) {
        return Bags.give(server, player, kind);
    }

    /** On victory only. Events that share a bag still have separate unique rewards. */
    public static boolean victory(
            MinecraftServer server, UUID player, ResourceLocation kind, ResourceLocation event) {
        return Bags.give(server, player, kind, Optional.of(event));
    }

    /** Whether a data pack has this kind of bag. */
    public static boolean exists(ResourceLocation kind) {
        return BagKinds.get(kind).isPresent();
    }
}
