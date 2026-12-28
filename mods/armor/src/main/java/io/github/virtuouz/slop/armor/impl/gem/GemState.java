package io.github.virtuouz.slop.armor.impl.gem;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * What the gems on armor remember about one player. It belongs to the player and not to a piece, so
 * that changing clothes ends no rest, and it lasts until the server stops, so that leaving doesn't
 * either. All times are the server's ticks.
 */
final class GemState {
    private static final Map<UUID, GemState> PLAYERS = new HashMap<>();

    private ServerPlayer body;

    /** Dead Man's Leap: used since they last stood, and the fall that came before it. */
    boolean leapt;

    float fallen;

    /** Patient Shell: the plates, and the ticks since the last attack or change. */
    int plates;

    /** How much of a plate small blows have worn off. */
    double worn;

    int calm;

    /** Old Grudge: who hit last, and until when that counts. */
    UUID grudge;

    int grudgeUntil;

    /** Coffin Sleep. */
    boolean asleep;

    int sleepUntil;
    int sleepAgain;

    /** Spider's Patience. */
    final Cling cling = new Cling();

    /** Swallowed Arrow: the damage it holds. */
    float swallowed;

    int swallowedUntil;
    int swallowAgain;

    /** Gallows Thread: where it hangs, if it pulls. */
    Vec3 thread;

    int threadUntil;
    double threadSpeed;
    int threadAgain;

    private GemState() {}

    static GemState of(ServerPlayer player) {
        GemState state = PLAYERS.computeIfAbsent(player.getUUID(), id -> new GemState());
        if (state.body != player) {
            // Back from death or from away: only the rests go on.
            state.body = player;
            state.leapt = false;
            state.plates = 0;
            state.worn = 0;
            state.calm = 0;
            state.grudge = null;
            state.asleep = false;
            state.cling.land();
            state.swallowed = 0;
            state.thread = null;
        }
        return state;
    }

    static boolean known(ServerPlayer player) {
        return PLAYERS.containsKey(player.getUUID());
    }

    static void clear() {
        PLAYERS.clear();
    }
}
