package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage.Protection;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;

/** Common clock and server observations for the two-client film. */
public final class Duel implements ModInitializer {
    static final String SIDE = System.getProperty("slop.duel.side", "");
    static final Path DIR = Path.of(System.getProperty("slop.duel.dir", "."));
    static int row;
    static long start;
    static long tick;
    private static PrintWriter log;
    private static final Map<Integer, String> moves = new HashMap<>();

    static void open() {
        try {
            log = new PrintWriter(Files.newBufferedWriter(DIR.resolve(SIDE + ".tsv")), true);
            log.println("row\tms\ttick\tevent\tdetail");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void write(String name, String value) {
        try {
            Files.writeString(DIR.resolve(name), value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String read(String name) {
        try {
            Path path = DIR.resolve(name);
            return Files.exists(path) ? Files.readString(path).strip() : "";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static void event(String kind, Object value) {
        if (log != null && row > 0)
            log.println(
                    row
                            + "\t"
                            + (System.currentTimeMillis() - start)
                            + "\t"
                            + tick
                            + "\t"
                            + kind
                            + "\t"
                            + value);
    }

    public static void hit(String kind, Contact c, boolean hurt) {
        event(
                kind,
                c.attacker() + "/" + c.action() + "/" + c.blow() + "/" + c.victim() + "/" + hurt);
    }

    private static Protection last = Protection.NONE;

    static void span(Player player, Protection span) {
        if (!player.getGameProfile().getName().equals("Blue") || last.equals(span)) return;
        last = span;
        event("server_span", span.start() + ".." + span.last());
    }

    static void move(Player player, Run run) {
        int id = player.getId();
        if (run == null) {
            moves.remove(id);
            return;
        }
        String key = id + "/" + run.action() + "/" + run.node();
        if (!key.equals(moves.put(id, key))) event("move", key + "/" + run.start());
    }

    @Override
    public void onInitialize() {
        if (!SIDE.equals("server")) return;
        open();
        CombatSignals.SWING.register((player, heavy) -> event("swing", player.getId()));
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) ->
                event("damage", target.getId() + "/" + damage));
        CombatSignals.PERFECT_BLOCK.register(
                (player, source, amount) -> event("perfect", player.getId()));
        ServerLifecycleEvents.SERVER_STARTED.register(server -> write("listening", "yes"));
        ServerTickEvents.END_SERVER_TICK.register(this::sample);
    }

    private void sample(MinecraftServer server) {
        tick = server.getTickCount();
        if (Files.exists(DIR.resolve("stop"))) {
            server.halt(false);
            return;
        }
        String next = read("request");
        if (next.equals(Integer.toString(row + 1))) {
            row++;
            for (String line : read(row + ".commands").split("\n")) {
                server.getCommands()
                        .performPrefixedCommand(server.createCommandSourceStack(), line);
            }
            start = System.currentTimeMillis() + 1800;
            write(row + ".start", Long.toString(start));
        }
        if (row == 0) return;
        for (var player : server.getPlayerList().getPlayers()) {
            move(player, Engine.of(player).orElse(null));
            if (Blocks.isUp(player)) event("guard", player.getId());
            span(player, Rolls.protection(player));
            if (Rolls.protects(player)) event("protected", player.getId());
            if (Rolls.perfectDodge(player) != null) event("dodge", player.getId());
        }
    }
}
