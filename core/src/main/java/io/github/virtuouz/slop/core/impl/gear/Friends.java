package io.github.virtuouz.slop.core.impl.gear;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Which players help each other: those of one team, and without teams all who don't fight. */
public final class Friends {
    private static final int QUARREL = 20 * 60;

    // When two players last hurt each other.
    private static final Map<Pair, Integer> QUARRELS = new HashMap<>();

    private Friends() {}

    /** Whoever hurt whom. */
    private record Pair(UUID one, UUID other) {
        static Pair of(ServerPlayer a, ServerPlayer b) {
            UUID first = a.getUUID();
            UUID second = b.getUUID();
            return first.compareTo(second) < 0 ? new Pair(first, second) : new Pair(second, first);
        }
    }

    public static boolean are(ServerPlayer a, ServerPlayer b) {
        if (a == b) {
            return false;
        }
        if (a.getTeam() != null || b.getTeam() != null) {
            return a.isAlliedTo(b);
        }
        Integer last = QUARRELS.get(Pair.of(a, b));
        return last == null || a.server.getTickCount() - last > QUARREL;
    }

    static void quarrel(ServerPlayer a, ServerPlayer b) {
        int now = a.server.getTickCount();
        QUARRELS.values().removeIf(last -> now - last > QUARREL);
        QUARRELS.put(Pair.of(a, b), now);
    }

    static void clear() {
        QUARRELS.clear();
    }
}
