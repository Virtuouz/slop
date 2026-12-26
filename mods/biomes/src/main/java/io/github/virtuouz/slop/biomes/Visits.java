package io.github.virtuouz.slop.biomes;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.biomes.api.BiomeEvents;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;

/** Keep ids, so a missing pack doesn't erase the player's visits. */
final class Visits {
    private static final Codec<Set<ResourceLocation>> CODEC =
            ResourceLocation.CODEC.listOf().xmap(Set::copyOf, List::copyOf);
    private static final AttachmentType<Set<ResourceLocation>> VISITED =
            AttachmentRegistry.create(
                    ResourceLocation.fromNamespaceAndPath(SlopBiomes.MOD_ID, "visited"),
                    builder -> builder.persistent(CODEC).copyOnDeath());

    private Visits() {}

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.isAlive() && player.serverLevel().isLoaded(player.blockPosition())) {
                    enter(player, player.serverLevel().getBiome(player.blockPosition()));
                }
            }
        });
    }

    static void enter(ServerPlayer player, Holder<Biome> biome) {
        if (!(biome instanceof Holder.Reference<Biome> reference)) {
            return;
        }
        ResourceLocation id = reference.key().location();
        Set<ResourceLocation> visited = player.getAttachedOrElse(VISITED, Set.of());
        if (visited.contains(id)) {
            return;
        }
        Set<ResourceLocation> now = new HashSet<>(visited);
        now.add(id);
        player.setAttached(VISITED, Set.copyOf(now));
        BiomeEvents.FIRST_VISIT.invoker().enter(player, biome);
    }
}
