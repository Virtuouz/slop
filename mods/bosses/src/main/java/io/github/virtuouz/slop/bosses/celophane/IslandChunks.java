package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/**
 * Holds every chunk of the island loaded while it is to be cleared. They are asked for a few at a
 * time and nothing waits for them. The tickets are not saved, so a restart starts over.
 */
final class IslandChunks {
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create(
                    "slop_bosses_arrival", Comparator.comparingLong(ChunkPos::toLong));
    private static final int PER_TICK = 4;
    // Entities too: the reset removes some.
    private static final int DISTANCE = 2;

    private static final List<ChunkPos> HELD = new ArrayList<>();

    private IslandChunks() {}

    static void register() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HELD.clear());
    }

    /** Asks for more of them while wanted, and lets all go once not. */
    static void tick(ServerLevel end, boolean wanted) {
        var source = end.getChunkSource();
        if (!wanted) {
            HELD.forEach(chunk -> source.removeRegionTicket(TICKET, chunk, DISTANCE, chunk));
            HELD.clear();
            return;
        }
        List<ChunkPos> all = ArenaReset.chunks(CelophaneArrival.ISLAND);
        int upTo = Math.min(all.size(), HELD.size() + PER_TICK);
        for (int i = HELD.size(); i < upTo; i++) {
            ChunkPos chunk = all.get(i);
            source.addRegionTicket(TICKET, chunk, DISTANCE, chunk);
            HELD.add(chunk);
        }
    }

    /** Whether a reset that starts now would reach the whole island. */
    static boolean ready(ServerLevel end) {
        List<ChunkPos> all = ArenaReset.chunks(CelophaneArrival.ISLAND);
        return HELD.size() == all.size()
                && all.stream().allMatch(chunk -> ArenaReset.covers(end, chunk));
    }

    static int held() {
        return HELD.size();
    }
}
