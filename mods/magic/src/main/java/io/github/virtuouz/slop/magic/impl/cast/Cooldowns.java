package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.magic.impl.Messages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The time until a spell can be cast again. It belongs to the player and the spell, whatever they
 * hold, and lasts through death and leaving the game, though not yet through the server's restart.
 */
public final class Cooldowns {
    private record Cooldown(int until, int ticks) {}

    private static final Map<UUID, Map<ResourceLocation, Cooldown>> PLAYERS = new HashMap<>();

    private Cooldowns() {}

    /** How many ticks are left, 0 if none. */
    public static int left(ServerPlayer player, ResourceLocation spell) {
        Cooldown cooldown = PLAYERS.getOrDefault(player.getUUID(), Map.of()).get(spell);
        return cooldown == null ? 0 : Math.max(0, cooldown.until - player.server.getTickCount());
    }

    /** Starts one. A longer one that still runs stays. */
    static void start(ServerPlayer player, ResourceLocation spell, int ticks) {
        if (ticks > left(player, spell)) {
            PLAYERS.computeIfAbsent(player.getUUID(), id -> new HashMap<>())
                    .put(spell, new Cooldown(player.server.getTickCount() + ticks, ticks));
        }
        send(player);
    }

    /** Tells the player's game about all that run. */
    static void send(ServerPlayer player) {
        List<Messages.Cooldown> running = new ArrayList<>();
        Map<ResourceLocation, Cooldown> all =
                PLAYERS.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        all.keySet().removeIf(spell -> left(player, spell) == 0);
        all.forEach((spell, cooldown) ->
                running.add(new Messages.Cooldown(spell, left(player, spell), cooldown.ticks)));
        Messages.send(player, new Messages.Cooldowns(running));
    }

    static void clear() {
        PLAYERS.clear();
    }
}
