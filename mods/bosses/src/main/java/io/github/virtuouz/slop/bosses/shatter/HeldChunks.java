package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/**
 * Keeps the chunks of a part loaded while it breaks or grows, also where nobody is. They are asked
 * for a few at a time and nothing waits for them. The tickets are not saved.
 */
final class HeldChunks {
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("slop_bosses_shatter", Comparator.comparingLong(ChunkPos::toLong));
    private static final int PER_TICK = 4;
    // With their entities: some of them go and come back too.
    private static final int DISTANCE = 2;

    private final ServerLevel level;
    private final List<ChunkPos> all;
    private int held;
    private boolean ready;

    HeldChunks(ServerLevel level, List<ChunkPos> all) {
        this.level = level;
        this.all = all;
    }

    List<ChunkPos> all() {
        return all;
    }

    /** Asks for more of them. True once every one is there. */
    boolean hold() {
        int upTo = Math.min(all.size(), held + PER_TICK);
        for (; held < upTo; held++) {
            ChunkPos chunk = all.get(held);
            level.getChunkSource().addRegionTicket(TICKET, chunk, DISTANCE, chunk);
        }
        // Held chunks stay, so this has to become true only once.
        ready =
                ready
                        || held == all.size()
                                && all.stream().allMatch(chunk -> ArenaReset.covers(level, chunk));
        return ready;
    }

    void release() {
        for (int i = 0; i < held; i++) {
            ChunkPos chunk = all.get(i);
            level.getChunkSource().removeRegionTicket(TICKET, chunk, DISTANCE, chunk);
        }
        held = 0;
        ready = false;
    }
}
