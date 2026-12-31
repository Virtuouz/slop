package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.client.ClientRolls;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.RollConfig;
import io.github.virtuouz.slop.combat.impl.RollCurve;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class DuelClient implements ClientModInitializer {
    private static final boolean CLOCK = Boolean.getBoolean("slop.duel.clock");
    private static boolean filming;
    private static long next;
    private static long roll = -1000;

    public static void rolled() {
        roll = ClientRuns.now();
    }

    public static void cancel() {
        roll = -1000;
    }

    private final Set<String> touched = new HashSet<>();
    private int ready;
    private int elapsed;
    private String[] keys = {};
    private Stand last;

    @Override
    public void onInitializeClient() {
        if (Duel.SIDE.isEmpty()) return;
        Duel.open();
        ClientRuns.onContact(message -> Duel.hit("confirmed", message.contact(), message.hurt()));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft game) {
        if (Files.exists(Duel.DIR.resolve("stop"))) {
            game.stop();
            return;
        }
        game.options.pauseOnLostFocus = false;
        if (game.player == null || game.level == null || game.screen != null) return;
        if (++ready == 320) Duel.write(Duel.SIDE + ".ready", Integer.toString(game.player.getId()));
        if (CLOCK) {
            game.options.hideGui = true;
            if (Duel.SIDE.equals("Red")) game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        Keys.tick();
        Duel.tick = ClientRuns.now();
        String start = Duel.read((Duel.row + 1) + ".start");
        if (!start.isEmpty()) {
            Duel.row++;
            Duel.start = Long.parseLong(start);
            keys = Duel.read(Duel.row + "." + Duel.SIDE).split("\n");
            touched.clear();
            elapsed = 0;
            last = null;
        }
        if (Duel.row == 0) return;
        long ms = System.currentTimeMillis() - Duel.start;
        if (ms < 0) return;
        for (String command : keys) {
            if (command.startsWith(elapsed + " ")) {
                String key = command.substring(command.indexOf(' ') + 1);
                Duel.event("input", key);
                if (!Keys.run(game, key)) throw new IllegalArgumentException(key);
            }
        }
        elapsed++;
        if (RollCurve.protects(
                Duel.tick - roll, (int) Math.round(RollConfig.DEFAULT.protectionSeconds() * 20)))
            Duel.event("inferred", roll);
        filming = ms < (CLOCK ? 3300 : 2000);
        if (ClientRolls.perfectDodge() != null) Duel.event("dodge", game.player.getId());
        for (var player : game.level.players()) {
            Duel.span(player, ClientRuns.protection(player));
            var seen = ClientRuns.of(player.getId());
            Duel.move(player, seen == null ? null : seen.run());
            if (player.getGameProfile().getName().equals("Red") && seen != null) {
                for (var victim : game.level.players())
                    if (victim != player) estimate(player, victim);
                last = seen.stand();
            }
        }
    }

    // Combat only confirms hits. Sweep the visible path against the other player's box in the open
    // yard.
    private void estimate(Player player, Player victim) {
        var seen = ClientRuns.of(player.getId());
        var run = seen.run();
        var now = seen.stand();
        long tick = ClientRuns.now();
        var footing = new Footing(tick, last == null ? now : last, now, player.onGround());
        for (var blow : run.part().blows()) {
            double from = Math.max(tick - 1, run.time(blow.at().first()));
            double to = Math.min(tick, run.time(blow.at().end()));
            String id = run.action() + "/" + run.node() + "/" + blow.id();
            if (from >= to || touched.contains(id)) continue;
            var hits =
                    Sweep.find(
                            player.getId(),
                            run,
                            blow,
                            footing,
                            from,
                            to,
                            new Yard(player, victim),
                            i -> true);
            if (!hits.isEmpty()) {
                touched.add(id);
                Duel.event("estimate", id);
            }
        }
    }

    private record Yard(Player player, Player victim) implements Field {
        public List<Target> near(AABB box) {
            var end = victim.getBoundingBox();
            return List.of(
                    new Target(
                            victim.getId(),
                            end.move(
                                    victim.xo - victim.getX(),
                                    victim.yo - victim.getY(),
                                    victim.zo - victim.getZ()),
                            end));
        }

        public boolean clear(Vec3 a, Vec3 b) {
            return true;
        }

        public double eyes() {
            return player.getEyeHeight();
        }
    }

    public static void drawn() {
        if (!filming) return;
        long time = System.currentTimeMillis();
        if (time < next) return;
        next = time + (CLOCK ? 1 : 200);
        try (var image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
            image.writeToFile(Duel.DIR.resolve(Duel.SIDE + "-" + time + ".png"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
