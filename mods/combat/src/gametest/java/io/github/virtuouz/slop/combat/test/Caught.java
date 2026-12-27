package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** The blows of one test player that met somebody, instead of their damage. */
public final class Caught {
    private static final Map<UUID, Caught> PLAYERS = new HashMap<>();

    public record Strike(String blow, long tick, Run run, PlayerMoves.Doing doing) {}

    private final ServerPlayer player;
    public final List<Strike> strikes = new ArrayList<>();
    public boolean hurts = true;

    private Caught(ServerPlayer player) {
        this.player = player;
    }

    static Caught of(ServerPlayer player) {
        return PLAYERS.computeIfAbsent(player.getUUID(), id -> new Caught(player));
    }

    public static Optional<Caught> by(ServerPlayer player) {
        return Optional.ofNullable(PLAYERS.get(player.getUUID()));
    }

    public boolean strike(Run run, Graph.Blow blow) {
        strikes.add(
                new Strike(
                        blow.id(),
                        player.server.getTickCount(),
                        run,
                        PlayerMoves.doing(player, run).orElseThrow()));
        return hurts;
    }

    List<String> blows() {
        return strikes.stream().map(Strike::blow).toList();
    }
}
