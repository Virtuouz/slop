package io.github.virtuouz.slop.core.api.memory;

import io.github.virtuouz.slop.core.impl.FactStore;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

/**
 * What the world remembers, or what one player has taken part in. It is saved with the world and is
 * the same in every dimension. A fact nobody recorded reads as {@link Fact#NEVER}. Use it on the
 * server thread.
 */
public final class Facts {
    private final MinecraftServer server;
    private final @Nullable UUID player;

    private Facts(MinecraftServer server, @Nullable UUID player) {
        this.server = server;
        this.player = player;
    }

    public static Facts world(MinecraftServer server) {
        return new Facts(server, null);
    }

    /** A player's own record. They needn't be online. */
    public static Facts player(MinecraftServer server, UUID player) {
        return new Facts(server, player);
    }

    public Fact get(ResourceLocation id) {
        return FactStore.of(server).get(player, id);
    }

    public boolean happened(ResourceLocation id) {
        return get(id).happened();
    }

    /** Every fact that happened, by ID. It doesn't change afterwards. */
    public Map<ResourceLocation, Fact> all() {
        return FactStore.of(server).all(player);
    }

    /** It happened once more, now. */
    public Fact record(ResourceLocation id) {
        Fact old = get(id);
        return set(id, old.count() + 1);
    }

    /** Sets how often it has happened; now is the last time. 0 or less forgets it. */
    public Fact set(ResourceLocation id, long count) {
        return FactStore.of(server).set(player, id, count, server.overworld().getGameTime());
    }

    public void clear(ResourceLocation id) {
        set(id, 0);
    }
}
