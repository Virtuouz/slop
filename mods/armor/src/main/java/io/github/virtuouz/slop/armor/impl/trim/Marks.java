package io.github.virtuouz.slop.armor.impl.trim;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * When something last happened to a player, and how often. It belongs to the player and not to what
 * they wear, so taking armor off and on again resets nothing. Kept until the server stops.
 */
public final class Marks {
    private static final Map<UUID, Map<ResourceLocation, Integer>> LAST = new HashMap<>();
    private static final Map<UUID, Map<ResourceLocation, Integer>> COUNTS = new HashMap<>();

    private Marks() {}

    /** It happens now. */
    public static void set(ServerPlayer player, ResourceLocation what) {
        LAST.computeIfAbsent(player.getUUID(), key -> new HashMap<>())
                .put(what, player.server.getTickCount());
    }

    /** Whether it happened at most this many seconds ago. */
    public static boolean within(ServerPlayer player, ResourceLocation what, double seconds) {
        Integer at = LAST.getOrDefault(player.getUUID(), Map.of()).get(what);
        return at != null && player.server.getTickCount() - at < Math.round(seconds * 20);
    }

    /** How many ticks are left of a rest of so many seconds since it happened, or 0. */
    public static int left(ServerPlayer player, ResourceLocation what, double seconds) {
        Integer at = LAST.getOrDefault(player.getUUID(), Map.of()).get(what);
        return at == null
                ? 0
                : (int) Math.max(0, Math.round(seconds * 20) - (player.server.getTickCount() - at));
    }

    /** Counts one more, and says how many that makes. */
    public static int count(ServerPlayer player, ResourceLocation what) {
        return COUNTS.computeIfAbsent(player.getUUID(), key -> new HashMap<>())
                .merge(what, 1, Integer::sum);
    }

    static void clear() {
        LAST.clear();
        COUNTS.clear();
    }
}
