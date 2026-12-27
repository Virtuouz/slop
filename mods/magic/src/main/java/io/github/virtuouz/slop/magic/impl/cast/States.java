package io.github.virtuouz.slop.magic.impl.cast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.SpellStates.Given;
import io.github.virtuouz.slop.magic.api.SpellStates.Kind;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** See {@link io.github.virtuouz.slop.magic.api.SpellStates}. */
public final class States {
    private static final int REDRAW = 4;

    private static final Map<ResourceLocation, Kind> KINDS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<ResourceLocation, Given>> PLAYERS = new HashMap<>();

    /** Only states that somebody registered, so that a typo is found. */
    public static final Codec<ResourceLocation> CODEC =
            ResourceLocation.CODEC.validate(id ->
                    KINDS.containsKey(id)
                            ? DataResult.success(id)
                            : DataResult.error(() -> "state: there is no " + id));

    private States() {}

    public static void register(ResourceLocation id, Kind kind) {
        if (KINDS.putIfAbsent(id, kind) != null) {
            throw new IllegalStateException("There is already a state " + id);
        }
    }

    public static Kind kind(ResourceLocation id) {
        return KINDS.get(id);
    }

    public static Optional<Given> get(ServerPlayer player, ResourceLocation state) {
        return Optional.ofNullable(PLAYERS.getOrDefault(player.getUUID(), Map.of()).get(state))
                .filter(given -> given.until() > player.server.getTickCount());
    }

    /** A new one takes the place of the last. */
    public static void give(
            ServerPlayer player, ResourceLocation state, Cast cast, double amount, int ticks) {
        PLAYERS.computeIfAbsent(player.getUUID(), id -> new HashMap<>())
                .put(state, new Given(cast, amount, player.server.getTickCount() + ticks));
    }

    public static void end(ServerPlayer player, ResourceLocation state) {
        Map<ResourceLocation, Given> given = PLAYERS.get(player.getUUID());
        if (given != null) {
            given.remove(state);
        }
    }

    static void endAll(ServerPlayer player) {
        PLAYERS.remove(player.getUUID());
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        PLAYERS.entrySet()
                .removeIf(entry -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                    if (player == null || !player.isAlive()) {
                        return true;
                    }
                    entry.getValue()
                            .entrySet()
                            .removeIf(state -> {
                                Given given = state.getValue();
                                if (now >= given.until()) {
                                    over(player);
                                    return true;
                                }
                                if ((given.until() - now) % REDRAW == 0) {
                                    Runs.guarded(
                                            given.cast(),
                                            () -> {
                                                kind(state.getKey()).draw(player, given);
                                                return true;
                                            });
                                }
                                return false;
                            });
                    return entry.getValue().isEmpty();
                });
    }

    /** So that one hears it without looking. */
    private static void over(ServerPlayer player) {
        player.serverLevel()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.AMETHYST_BLOCK_FALL,
                        SoundSource.PLAYERS,
                        0.8F,
                        0.6F);
    }

    static void clear() {
        PLAYERS.clear();
    }
}
