package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.ability.Ability;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.Cooldowns;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
        if (run.airPhase() != null)
            event(
                    "air",
                    run.node()
                            + "/"
                            + player.getY()
                            + "/"
                            + player.onGround()
                            + "/"
                            + run.tick(tick)
                            + "/"
                            + run.tick(run.start())
                            + "/"
                            + run.time(run.airPhase().landing()));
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

    /** Compare the synchronized walking attribute on either side of a delayed link. */
    static void pace(Player player) {
        if (player.getTeam() != null && player.getTeam().getName().equals("helpers"))
            event(
                    "field",
                    player.getScoreboardName()
                            + "/"
                            + player.getHealth()
                            + "/"
                            + player.getX()
                            + "/"
                            + player.getZ());
        if (player.getMainHandItem()
                .is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("slop_magic:force_staff")))) {
            event(
                    "pace",
                    player.getAttributeValue(Attributes.MOVEMENT_SPEED)
                            + "/"
                            + player.isSprinting()
                            + "/"
                            + player.getX()
                            + "/"
                            + player.getZ());
        }
    }

    private int struck;
    private boolean wall;
    private int arrows;

    private void sample(MinecraftServer server) {
        tick = server.getTickCount();
        if (Files.exists(DIR.resolve("stop"))) {
            server.halt(false);
            return;
        }
        String next = read("request");
        if (next.equals(Integer.toString(row + 1))) {
            row++;
            wall = read(row + ".case").equals("wall");
            arrows = 0;
            for (String line : read(row + ".commands").split("\n")) {
                server.getCommands()
                        .performPrefixedCommand(server.createCommandSourceStack(), line);
            }
            boolean rush = java.util.Set.of("carry", "charge").contains(read(row + ".case"));
            // Each trial starts with a ready skill. Let the ordinary cooldown expire before the
            // next input.
            if (rush)
                Cooldowns.spend(
                        server.getPlayerList().getPlayerByName("Blue"),
                        AbilityData.RAM,
                        new Ability(
                                Ability.Sort.ALONE,
                                .05,
                                java.util.Optional.empty(),
                                java.util.List.of()));
            start = System.currentTimeMillis() + (rush ? 650 : 1800);
            write(row + ".start", Long.toString(start));
        }
        if (row == 0) return;
        if (wall && arrows < 4 && System.currentTimeMillis() - start >= 1100 + arrows * 450) {
            server.getCommands()
                    .performPrefixedCommand(
                            server.createCommandSourceStack(),
                            "summon arrow 1.5 -58.6 -3.0 {Motion:[0d,0d,1.4d],pickup:0b}");
            event("arrow", ++arrows);
        }
        for (var player : server.getPlayerList().getPlayers()) {
            if (Boolean.getBoolean("slop.duel.motion")
                    && player.getName().getString().equals("Red"))
                event("collision", player.position());
            if (player.getTags().contains("shield_test")
                    && struck != row
                    && System.currentTimeMillis() - start >= 900) {
                var blue = server.getPlayerList().getPlayerByName("Blue");
                struck = row;
                event("impact", player.position());
                player.hurt(player.damageSources().playerAttack(blue), 3);
                player.removeTag("shield_test");
            }
            if (player.getScoreboardName().equals("Blue")) event("travel", player.position());
            pace(player);
            if (wall)
                event(
                        "cover",
                        player.getScoreboardName()
                                + "/"
                                + player.getHealth()
                                + "/"
                                + Blocks.wall(player)
                                + "/"
                                + io.github.virtuouz.slop.combat.api.Stamina.get(player));
            move(player, Engine.of(player).orElse(null));
            if (Blocks.isUp(player)) event("guard", player.getId());
            if (player.isBlocking()) event("shield", player.getId());
            span(player, Rolls.protection(player));
            if (Rolls.protects(player)) event("protected", player.getId());
            if (Rolls.perfectDodge(player) != null) event("dodge", player.getId());
        }
    }
}
