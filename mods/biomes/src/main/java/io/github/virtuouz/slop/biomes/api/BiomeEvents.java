package io.github.virtuouz.slop.biomes.api;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;

public final class BiomeEvents {
    private BiomeEvents() {}

    /**
     * Once per player and biome id in a world, including the game's biomes. On the server thread.
     */
    public static final Event<FirstVisit> FIRST_VISIT =
            EventFactory.createArrayBacked(
                    FirstVisit.class,
                    listeners ->
                            (player, biome) -> {
                                for (FirstVisit listener : listeners) {
                                    listener.enter(player, biome);
                                }
                            });

    @FunctionalInterface
    public interface FirstVisit {
        void enter(ServerPlayer player, Holder<Biome> biome);
    }
}
