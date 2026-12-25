package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/**
 * Holds every chunk of the island loaded while it is to be cleared. They are asked for a few at a
 * time and nothing waits for them. The tickets are not saved, so a restart starts over.
 */
final class IslandChunks {
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("slop_bosses_arrival", Comparator.comparingLong(ChunkPos::toLong));
    private static final int PER_TICK = 4;
    // Entities too: the reset removes some.
    private static final int DISTANCE = 2;

    private static final List<ChunkPos> HELD = new ArrayList<>();
    // All of them, from the first ask until they are let go.
    @Nullable private static List<ChunkPos> wantedChunks;

    private IslandChunks() {}

    static void register() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            HELD.clear();
            wantedChunks = null;
        });
    }

    /** Asks for more of them while wanted, and lets all go once not. */
    static void tick(ServerLevel end, boolean wanted) {
        var source = end.getChunkSource();
        if (!wanted) {
            HELD.forEach(chunk -> source.removeRegionTicket(TICKET, chunk, DISTANCE, chunk));
            HELD.clear();
            wantedChunks = null;
            return;
        }
        if (wantedChunks == null) {
            wantedChunks = ArenaReset.chunks(CelophaneArrival.ISLAND);
        }
        List<ChunkPos> all = wantedChunks;
        int upTo = Math.min(all.size(), HELD.size() + PER_TICK);
        for (int i = HELD.size(); i < upTo; i++) {
            ChunkPos chunk = all.get(i);
            source.addRegionTicket(TICKET, chunk, DISTANCE, chunk);
            HELD.add(chunk);
        }
    }

    /** Whether a reset that starts now would reach the whole island. */
    static boolean ready(ServerLevel end) {
        return wantedChunks != null
                && HELD.size() == wantedChunks.size()
                && wantedChunks.stream().allMatch(chunk -> ArenaReset.covers(end, chunk));
    }

    static int held() {
        return HELD.size();
    }
}
