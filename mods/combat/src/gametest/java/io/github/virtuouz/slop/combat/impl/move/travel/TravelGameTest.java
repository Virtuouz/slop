package io.github.virtuouz.slop.combat.impl.move.travel;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile.Posture;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** R06. Remove the stop immediately after the step, while the cut is still active. */
public final class TravelGameTest implements FabricGameTest, Course.Striker {
    @GameTest(template = EMPTY_STRUCTURE, batch = "touchdown", timeoutTicks = 250)
    public void predictedTouchdown(GameTestHelper test) {
        for (int x = 1; x <= 5; x++)
            for (int z = 0; z <= 10; z++) test.setBlock(x, 3, z, Blocks.STONE);
        var start = new Vec3(2.5, 4, 1.5);
        var viewer = new Line(test, new Vec3(4.5, 4, 1.5), 3, false, (line, t) -> {});
        viewer.snapshots();
        double[] contact = {-1, -1};
        long[] landed = {-1};
        var actor =
                new Line(
                        test,
                        start,
                        3,
                        false,
                        (line, t) -> {
                            if (t == 45) {
                                line.twin.setDeltaMovement(0, .42, .32);
                            }
                            if (t == 49) line.press();
                            var local = line.own.run();
                            if (local != null && line.twin.onGround() && contact[0] < 0) {
                                contact[0] = local.tick(line.now());
                                landed[0] = line.now();
                            }
                            var server = Engine.of(line.player).orElse(null);
                            if (server != null && Travel.supported(line.player) && contact[1] < 0) {
                                contact[1] = server.tick(line.server());
                            }
                        });
        actor.snapshots();
        actor.move = ResourceLocation.parse("slop_combat_test:touchdown");
        viewer.watched = actor.player.getId();
        test.runAfterDelay(
                75,
                () -> {
                    try {
                        test.assertTrue(
                                contact[0] == 14 && contact[1] == 14,
                                "landing " + java.util.Arrays.toString(contact));
                        test.assertTrue(
                                actor.own.run().time(14) == landed[0],
                                "confirmation replayed landing");
                        var authoritative = Engine.of(actor.player).orElseThrow();
                        var seen =
                                viewer.watching
                                        .display(
                                                id ->
                                                        MoveData.plan(
                                                                viewer.player.registryAccess(), id),
                                                viewer.now())
                                        .orElseThrow();
                        test.assertTrue(
                                !seen.airPhase().waiting(seen)
                                        && seen.timing().equals(authoritative.timing()),
                                "observer clock");
                        test.assertTrue(actor.apart() < .01, "feet " + actor.apart());
                    } finally {
                        actor.close();
                        viewer.close();
                    }
                    test.succeed();
                });
    }

    // The 22-block runway extends outside EMPTY_STRUCTURE. Keep other courses out.
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 440, batch = "ballistic")
    public void ballisticLaunchAndRelease(GameTestHelper helper) {
        int start = 1;
        for (String lane : List.of("level", "ledge", "hit", "stop")) {
            for (int delay : List.of(0, 2, 4)) {
                helper.runAfterDelay(start, () -> ballisticLane(helper, lane, delay));
            }
            start += lane.equals("hit") ? 148 : 88;
        }
        helper.runAfterDelay(start, helper::succeed);
    }

    private static void ballisticLane(GameTestHelper helper, String lane, int delay) {
        int x = 1 + delay;
        int drop = lane.equals("ledge") ? 7 : 0;
        boolean stop = lane.equals("stop");
        boolean hit = lane.equals("hit");
        boolean[] damaged = {false};
        var postures = EnumSet.noneOf(Posture.class);
        for (int z = -2; z <= 19; z++) {
            helper.setBlock(x, 23 - (z < 1 ? 0 : drop), z, Blocks.STONE);
        }
        var line =
                new Line(
                        helper,
                        new Vec3(x + .5, 24, -1.5),
                        delay,
                        false,
                        (peer, tick) -> {
                            if (tick == (hit ? 65 : 5)) peer.press();
                            var posture = Walk.recovering(peer.player);
                            if (posture != null) postures.add(posture);
                            if ((hit || stop) && peer.ends.isEmpty()) {
                                var run = Engine.of(peer.player).orElse(null);
                                if (run != null
                                        && run.tick(peer.player.server.getTickCount())
                                                == (stop ? 9 : 14)) {
                                    if (stop) Engine.stop(peer.player);
                                    else
                                        damaged[0] =
                                                peer.player.hurt(
                                                        peer.player.damageSources().generic(), 5);
                                }
                            }
                        });
        // Line runs on server ticks even while the player's chunk isn't entity-ticking.
        // Expire vanilla spawn protection before starting the clock for the hit lane.
        if (hit) for (int i = 0; i < 60; i++) line.player.tick();
        line.move = ResourceLocation.parse("slop_combat_test:ballistic");
        var from = line.player.position();
        String label = lane + " " + delay * 50 + " ms ";
        helper.runAfterDelay(
                lane.equals("hit") ? 142 : 82,
                () -> {
                    try {
                        if (hit) helper.assertTrue(damaged[0], label + "hit refused at tick 14");
                        if (stop || hit)
                            helper.assertTrue(
                                    postures.equals(
                                            EnumSet.of(
                                                    Posture.AIRBORNE,
                                                    Posture.PRONE,
                                                    Posture.KNEELING)),
                                    label + postures);
                        helper.assertTrue(
                                line.ends.equals(
                                        List.of(hit ? End.FELL : stop ? End.STOPPED : End.DONE)),
                                label + line.ends);
                        double distance = .375 * (16 + Math.sqrt(2 * (5 + drop) / .0390625));
                        for (var samples : List.of(line.real, line.way)) {
                            Vec3 peak =
                                    samples.stream()
                                            .max(java.util.Comparator.comparingDouble(v -> v.y))
                                            .orElseThrow();
                            helper.assertTrue(
                                    peak.distanceTo(from.add(0, 5, 6)) < 1e-4,
                                    label + "peak " + peak.subtract(from));
                            Vec3 land =
                                    samples.stream()
                                            .filter(v ->
                                                    v.z > from.z + 6 && v.y <= from.y - drop + 1e-5)
                                            .findFirst()
                                            .orElseThrow();
                            helper.assertTrue(
                                    land.distanceTo(from.add(0, -drop, distance)) < 1e-4,
                                    label + "land " + land.subtract(from));
                            double slide = samples.getLast().z - land.z;
                            helper.assertTrue(
                                    hit || stop ? slide > 1 && slide < 2 : Math.abs(slide) < 1e-4,
                                    label + "slide " + slide);
                        }
                        helper.assertTrue(
                                line.player.position().distanceTo(line.twin.position()) < 1e-4,
                                label + "disagreement");
                        helper.assertTrue(
                                Walk.recovering(line.player) == null, label + "did not get up");
                    } finally {
                        line.close();
                        for (int z = -2; z <= 19; z++)
                            helper.setBlock(x, 23 - (z < 1 ? 0 : drop), z, Blocks.AIR);
                    }
                });
    }

    @Override
    public boolean able(Run run) {
        return true;
    }

    @Override
    public boolean strike(Run run, Graph.Blow blow, Contact contact) {
        return false;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void delayedMidairPacketCannotLiftReleasedFeet(GameTestHelper helper) {
        helper.setBlock(3, 1, 1, Blocks.STONE);
        Line line = new Line(helper, new Vec3(3.5, 2, 1.5), 0, false, (peer, tick) -> {});
        line.pause();
        ServerPlayer body = line.player;
        Vec3 start = body.position();
        Plan plan = BranchReplayGameTest.vault(helper);
        var ask = new Ask(plan.id(), 1.6, 1, 1, false, Set.of(Graph.From.SPRINT), Steering.NONE);
        Run run =
                Run.begin(1, plan, ask, body.server.getTickCount() - 3, leap -> true).orElseThrow();
        Walk walk = Walk.of(body);
        walk.runs(run);
        body.connection.handleMovePlayer(
                new ServerboundMovePlayerPacket.Pos(start.x, start.y + 1.34375, start.z, false));
        walk.rests();
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(
                            Math.abs(body.getY() - start.y) < 1e-5, "replayed airborne position");
                    line.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void liftMovesBladeAndBodyAndLandsOnce(GameTestHelper helper) {
        Plan plan = BranchReplayGameTest.vault(helper);
        var ask = new Ask(plan.id(), 1.6, 1, 1, false, Set.of(Graph.From.SPRINT), Steering.NONE);
        Run run = Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
        for (int lane : List.of(1, 4, 7)) {
            boolean roof = lane == 4;
            boolean ledge = lane == 7;
            for (int z = 0; z < 7; z++) {
                if (!ledge || z < 3) helper.setBlock(lane, 1, z, Blocks.STONE);
                if (roof) helper.setBlock(lane, 4, z, Blocks.STONE);
            }
            Line line =
                    new Line(
                            helper,
                            new Vec3(lane + .5, 2, ledge ? 2 : 1.5),
                            0,
                            false,
                            (peer, tick) -> {});
            ServerPlayer player = line.player;
            try {
                player.setKnownMovement(new Vec3(0, 0, .28));
                Sync.pin(player, "vault", "", 0, List.of());
                Vec3 start = player.position();
                Course course = new Course(player.getId(), run);
                for (int tick = 1; tick <= 6; tick++) {
                    if (lane == 1 && tick == 2) {
                        // First positions from an owner ahead of the server on a link.
                        player.setPos(player.position().add(0, .098, 0));
                        player.setOnGround(false);
                    }
                    Stand before = Travel.stand(player);
                    Footing initial = new Footing(tick, before, before, player.onGround());
                    course.tick(
                            initial,
                            new WorldField(line.hero),
                            this,
                            (current, stand, from, to) ->
                                    Travel.move(player, current, stand, initial.tick(), from, to));
                    double up = player.getY() - start.y;
                    if (tick == 1)
                        helper.assertTrue(
                                Math.abs(player.getZ() - start.z - .28) < 1e-5,
                                "lost sprint " + (player.getZ() - start.z));
                    if (tick == 4) {
                        helper.assertTrue(
                                up > 0
                                        && (roof
                                                ? up < .3
                                                : ledge
                                                        ? up < 1.34
                                                        : Math.abs(up - 1.34375) < 1e-5),
                                "peak in lane " + lane + " was " + up);
                        helper.assertTrue(
                                Math.abs(player.getBoundingBox().minY - start.y - up) < 1e-5,
                                "hurt box stayed down");
                        var blow = run.part().blows().getFirst();
                        Stand here = Travel.stand(player);
                        double tip = run.edge(blow, here, tick).getLast().y;
                        double low = run.edge(blow, here.at(start), tick).getLast().y;
                        helper.assertTrue(Math.abs(tip - low - up) < 1e-5, "blade stayed down");
                    }
                }
                helper.assertTrue(
                        player.onGround() && Math.abs(player.getY() - start.y) < 1e-5,
                        "missed floor");
                helper.assertTrue(!ledge || player.getZ() < start.z + 2, "went off edge");
                helper.assertTrue(landings == 1, "landings in lane " + lane + " " + landings);
                landings = 0;
            } finally {
                line.close();
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void liftLandsOnTheWorldAndKeepsPlaying(GameTestHelper helper) {
        helper.setBlock(3, 1, 2, Blocks.STONE);
        var sword =
                MoveData.plan(
                                helper.getLevel().registryAccess(),
                                ResourceLocation.parse("slop_combat:sword"))
                        .orElseThrow();
        for (boolean drop : List.of(true, false)) {
            String keys = drop ? "[[0,1.25],[2,0.5]]" : "[[0,0],[1,1],[2.5,0],[4,2],[6,0]]";
            var json =
                    JsonParser.parseString(
                            """
                            {"ways":[{"to":"wheel"}],"nodes":{"wheel":{"ticks":12,"clip":"slop_combat:sword",
                            "step":[[0,0,0,0],[12,0,0,0]],"lift":%s,"blows":[]}}}
                            """
                                    .formatted(keys));
            var graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            var id = ResourceLocation.parse("test:wheel");
            Plan plan = Plan.of(id, graph, clip -> sword.paths().get("middle")).getOrThrow();
            var ask = new Ask(id, 1.6, 1, 1, false, Set.of(), Steering.NONE);
            Run run = Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
            Line line = new Line(helper, new Vec3(3.5, 2, 2.5), 0, false, (peer, tick) -> {});
            try {
                ServerPlayer player = line.player;
                Sync.pin(player, "wheel", "", 0, List.of());
                double floor = player.getY();
                if (drop) {
                    player.setPos(player.position().add(0, 4.25, 0));
                    player.setOnGround(false);
                }
                landings = 0;
                Course course = new Course(player.getId(), run);
                for (int tick = 1; tick <= 10; tick++) {
                    Stand before = Travel.stand(player);
                    Footing initial = new Footing(tick, before, before, player.onGround());
                    course.tick(
                            initial,
                            new WorldField(line.hero),
                            this,
                            (current, stand, from, to) ->
                                    Travel.move(player, current, stand, initial.tick(), from, to));
                    double up = player.getY() - floor;
                    if (tick == 1)
                        helper.assertTrue(
                                Math.abs(up - (drop ? 3.875 : 1)) < 1e-5, "wrong takeoff " + up);
                    if (!drop && tick == 4)
                        helper.assertTrue(Math.abs(up - 2) < 1e-5, "second arc " + up);
                    if (tick == 10)
                        helper.assertTrue(
                                Math.abs(up) < 1e-5 && player.onGround(), "missed floor " + up);
                }
                helper.assertTrue(
                        course.end() == null && course.run() == run, "landing ended wheel");
                helper.assertTrue(landings == (drop ? 1 : 2), "landings " + landings);
            } finally {
                line.close();
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 320)
    public void vaultAcrossTerrainOnDelayedLines(GameTestHelper helper) {
        int start = 1;
        for (String terrain : List.of("flat", "roof", "onto", "off")) {
            for (int delay : List.of(0, 2, 4)) {
                helper.runAfterDelay(start, () -> vaultLane(helper, terrain, delay));
            }
            start += 75;
        }
        helper.runAfterDelay(start, helper::succeed);
    }

    private static void vaultLane(GameTestHelper helper, String terrain, int delay) {
        int x = 1 + delay;
        // Above the empty structure so the longer runway clears neighbouring tests.
        int y = 16;
        for (int z = -2; z <= 10; z++) {
            helper.setBlock(x, y - 1, z, Blocks.STONE);
            if (terrain.equals("roof")) helper.setBlock(x, y + 3, z, Blocks.STONE);
            if (terrain.equals("onto") && z >= 6 || terrain.equals("off") && z < 4) {
                helper.setBlock(x, y, z, Blocks.STONE);
                helper.setBlock(x, y + 1, z, Blocks.STONE);
            }
        }
        double floor = terrain.equals("off") ? y + 2 : y;
        var line =
                new Line(
                        helper,
                        new Vec3(x + .5, floor, -1.5),
                        delay,
                        false,
                        (peer, tick) -> {
                            if (tick == 5) peer.press();
                        });
        line.move = ResourceLocation.parse("slop_combat_test:flight");
        var from = line.player.position();
        String label = terrain + " " + delay * 50 + " ms ";
        helper.runAfterDelay(
                68,
                () -> {
                    try {
                        var end = from.add(0, (terrain.equals("onto") ? y + 2 : y) - floor, 12);
                        for (var samples : List.of(line.way, line.real)) {
                            double peak =
                                    samples.stream()
                                            .mapToDouble(v -> v.y - from.y)
                                            .max()
                                            .orElseThrow();
                            helper.assertTrue(
                                    Math.abs(peak - (terrain.equals("roof") ? 1.2 : 5)) < 1e-4,
                                    label + "peak " + peak);
                            if (!terrain.equals("roof")) {
                                long held =
                                        samples.stream()
                                                .filter(v -> Math.abs(v.y - from.y - 5) < 1e-5)
                                                .count();
                                helper.assertTrue(held == 16, label + "apex samples " + held);
                            }
                            helper.assertTrue(
                                    samples.getLast().distanceTo(end) < 1e-4,
                                    label + "missed by " + samples.getLast().subtract(end));
                        }
                        helper.assertTrue(
                                line.player.onGround() && line.twin.onGround(), label + "in air");
                        helper.assertTrue(line.teleports == 0, label + "teleported");
                    } finally {
                        line.close();
                        for (int z = -2; z <= 10; z++) {
                            for (int h : List.of(-1, 0, 1, 3))
                                helper.setBlock(x, y + h, z, Blocks.AIR);
                        }
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void vaultLandsWithoutFallDamage(GameTestHelper helper) {
        for (int z = 0; z <= 13; z++) helper.setBlock(3, 15, z, Blocks.STONE);
        var line =
                new Line(
                        helper,
                        new Vec3(3.5, 16, .5),
                        0,
                        false,
                        (peer, tick) -> {
                            if (tick == 65) peer.press();
                        });
        line.move = ResourceLocation.parse("slop_combat_test:flight");
        var start = line.player.position();
        float health = line.player.getHealth();
        helper.runAfterDelay(
                109,
                () -> {
                    try {
                        helper.assertTrue(
                                line.player.onGround()
                                        && line.player.position().distanceTo(start.add(0, 0, 12))
                                                < 1e-4,
                                "missed landing");
                        helper.assertTrue(
                                line.player.getHealth() == health,
                                "health "
                                        + health
                                        + " -> "
                                        + line.player.getHealth()
                                        + " source "
                                        + line.player.getLastDamageSource());
                    } finally {
                        line.close();
                        for (int z = 0; z <= 13; z++) helper.setBlock(3, 15, z, Blocks.AIR);
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void airborneDamageCountsUntilTwoHearts(GameTestHelper helper) {
        for (int x : List.of(1, 3, 5, 7)) {
            for (int z = 0; z < 8; z++) helper.setBlock(x, 1, z, Blocks.STONE);
            // Wait out the new player's spawn protection.
            var line =
                    new Line(
                            helper,
                            new Vec3(x + .5, 2, .5),
                            0,
                            false,
                            (peer, tick) -> {
                                if (tick == 65) peer.press();
                            });
            line.move = ResourceLocation.parse("slop_combat_test:flight");
            var start = line.player.position();
            // Push early in the hang. An uninterrupted step passes 7 blocks during it.
            helper.runAfterDelay(
                    82,
                    () -> {
                        var body = line.player;
                        helper.assertTrue(
                                Math.abs(body.getY() - start.y - 5) < 1e-4, "not at apex");
                        helper.assertTrue(body.getZ() < start.z + 6, "missed early hang");
                        if (x != 7) {
                            helper.assertTrue(
                                    body.hurt(body.damageSources().generic(), x == 5 ? 5 : 3),
                                    "hit ignored");
                            if (x == 1) {
                                helper.assertTrue(
                                        Engine.of(body).isPresent(), "first hit canceled");
                                body.invulnerableTime = 0;
                                helper.assertTrue(
                                        body.hurt(body.damageSources().generic(), 1),
                                        "second hit ignored");
                            }
                        } else {
                            body.setDeltaMovement(0, .2, -.2);
                            body.hurtMarked = true;
                        }
                    });
            helper.runAfterDelay(
                    93,
                    () -> {
                        try {
                            if (x == 3) {
                                helper.assertTrue(
                                        Engine.of(line.player).isPresent(),
                                        "light hit ended vault");
                                helper.assertTrue(
                                        line.player.getZ() > start.z + 7
                                                && Math.abs(line.player.getY() - start.y - 5)
                                                        < 1e-4,
                                        "light hit released vault");
                            } else {
                                helper.assertTrue(
                                        x == 7
                                                ? line.player.getZ() < start.z + 7
                                                : line.player.getZ() > start.z + 7,
                                        "lane "
                                                + x
                                                + " wrong release speed "
                                                + (line.player.getZ() - start.z));
                                helper.assertTrue(
                                        line.player.getY() < start.y + 5,
                                        "lane " + x + " stuck at apex");
                                if (x == 7)
                                    helper.assertTrue(
                                            Engine.of(line.player).isPresent(),
                                            "push stopped clock");
                                else
                                    helper.assertTrue(
                                            line.ends.equals(List.of(End.FELL)),
                                            "expected knock-out " + line.ends);
                            }
                        } finally {
                            line.close();
                        }
                    });
        }
        helper.runAfterDelay(95, helper::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void plungeScalesOnlyTheBlowAndProtectsItsLanding(GameTestHelper helper) {
        helper.setBlock(3, 15, 2, Blocks.STONE);
        Line line = new Line(helper, new Vec3(3.5, 16, 2.5), 0, false, (peer, tick) -> {});
        line.pause();
        helper.runAfterDelay(
                65,
                () -> {
                    try {
                        ServerPlayer player = line.player;
                        Vec3 floor = player.position();
                        var sword =
                                MoveData.plan(
                                                player.registryAccess(),
                                                ResourceLocation.parse("slop_combat:sword"))
                                        .orElseThrow();
                        for (int height : List.of(3, 10, 30)) {
                            var json =
                                    JsonParser.parseString(
                                            """
                                            {"ways":[{"to":"drop"}],"edges":{"blade":[[0,0,0.2],[0,0,0.9]]},
                                            "nodes":{"drop":{"ticks":12,"clip":"slop_combat:sword","fall_bonus":{},
                                            "step":[[0,0,0,0],[12,0,0,0]],"lift":[[0,%d],[6,0]],
                                            "blows":[{"id":"slam","at":[6,8],"track":"main","edge":"blade","radius":0.05,"damage":1,"stagger":0}]}}}
                                            """
                                                    .formatted(height));
                            Graph graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                            var id = ResourceLocation.parse("test:plunge");
                            Plan plan =
                                    Plan.of(id, graph, clip -> sword.paths().get("middle"))
                                            .getOrThrow();
                            var ask = new Ask(id, 1.6, 1, 1, false, Set.of(), Steering.NONE);
                            Run run = Run.begin(height, plan, ask, 0, leap -> true).orElseThrow();
                            player.setPos(floor.add(0, height, 0));
                            player.setOnGround(false);
                            float before = player.getHealth();
                            Walk walk = Walk.of(player);
                            for (int tick = 1; tick <= 6; tick++)
                                walk.go(run, Travel.stand(player), tick);
                            helper.assertTrue(
                                    player.onGround() && Math.abs(player.getY() - floor.y) < 1e-5,
                                    "missed ground "
                                            + height
                                            + " by "
                                            + player.position().subtract(floor));
                            helper.assertTrue(
                                    player.getHealth() == before, "hurt by plunge " + height);
                            if (height == 10) {
                                helper.assertTrue(
                                        Math.abs(Walk.multiplier(player, run, 5.4) - (1 + 6.0 / 7))
                                                < 1e-5,
                                        "counted the rest of the descent");
                            }
                            var victim = helper.spawn(EntityType.COW, 3, 16, 4);
                            float health = victim.getHealth();
                            Contact contact =
                                    new Contact(
                                            player.getId(),
                                            height,
                                            "slam",
                                            Graph.Side.MAIN,
                                            6,
                                            victim.getId(),
                                            victim.position());
                            helper.assertTrue(
                                    PlayerStrikes.strike(
                                            player,
                                            run,
                                            run.part().blows().getFirst(),
                                            contact,
                                            victim),
                                    "no contact");
                            double expected = height == 3 ? 1 : height == 10 ? 2 : 4;
                            helper.assertTrue(
                                    Math.abs(health - victim.getHealth() - expected) < 1e-4,
                                    "damage at " + height + ": " + (health - victim.getHealth()));
                            victim.discard();
                            walk.rests();
                        }
                        player.fallDistance = 8;
                        float health = player.getHealth();
                        player.doCheckFallDamage(0, -1, 0, true);
                        helper.assertTrue(player.getHealth() < health, "ordinary fall protected");
                    } finally {
                        line.close();
                        helper.setBlock(3, 15, 2, Blocks.AIR);
                    }
                    helper.succeed();
                });
    }

    private int landings;

    @Override
    public void ground(Run run, String blow, Graph.Side side, Sweep.BlockTouch touch) {
        if (blow.isEmpty()) landings++;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noDebtAfterAWallOrAnApproachingTarget(GameTestHelper helper) {
        for (int z = 1; z <= 7; z++) helper.setBlock(new BlockPos(3, 1, z), Blocks.STONE);
        var id = ResourceLocation.parse("slop_combat:sword");
        var plan = MoveData.plan(helper.getLevel().registryAccess(), id).orElseThrow();
        var ask = new Ask(id, 2, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        Run wrath = Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
        Run middle = wrath.linked("middle", Steering.NONE, wrath.end());
        Run heavy = twoHandStep(plan);
        for (double room : new double[] {.6, .3, 0}) {
            for (boolean crowd : List.of(false, true)) {
                replay(helper, middle, room, crowd, 7, 10);
                replay(helper, heavy, room, crowd, 6, 14);
            }
        }
        helper.succeed();
    }

    // Movement fixture for the planned fourth ultra light at speed .8, ticks 5–13.
    private static Run twoHandStep(Plan sword) {
        var json =
                JsonParser.parseString(
                        """
                        {
                          "clock":{"swing":12.5}, "ways":[{"to":"down"}],
                          "nodes":{"down":{"ticks":18.75, "clip":"slop_combat:sword", "distance":0.9,
                            "step":[[0,0,0,0],[2.5,0,0,0],[6.5,0,0,0.6]],
                            "blows":[]}}
                        }
                        """);
        Graph graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        var id = ResourceLocation.parse("slop_combat_test:down");
        Plan plan = Plan.of(id, graph, clip -> sword.paths().get("middle")).getOrThrow();
        var ask = new Ask(id, .8, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        return Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
    }

    private void replay(
            GameTestHelper helper, Run run, double room, boolean crowd, int first, int remove) {
        Line line = new Line(helper, new Vec3(3.5, 2, 2.5), 0, false, (peer, tick) -> {});
        ServerPlayer player = line.player;
        BlockPos wall = new BlockPos(3, 2, 4);
        Vec3 start =
                Vec3.atBottomCenterOf(helper.absolutePos(wall))
                        .add(0, 0, -.5 - player.getBbWidth() / 2 - room);
        player.moveTo(start.x, start.y, start.z, 0, 0);
        player.setOnGround(true);
        helper.assertTrue(!Travel.split(player), "Unpinned player used trial movement");
        Sync.pin(player, "trial", "", 0, List.of());
        helper.assertTrue(Travel.split(player), "Missing trial movement");
        Mob target =
                crowd ? helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 6)) : null;
        if (!crowd) {
            helper.setBlock(wall, Blocks.STONE);
            helper.setBlock(wall.above(), Blocks.STONE);
        }
        try {
            Course course = new Course(player.getId(), run);
            for (int tick = first; tick <= remove; tick++) {
                if (tick == remove) {
                    helper.setBlock(wall, Blocks.AIR);
                    helper.setBlock(wall.above(), Blocks.AIR);
                    if (target != null) target.discard();
                } else if (target != null) {
                    double extra = tick == first && room > 0 ? .2 : 0;
                    target.setPos(start.add(0, 0, room + .9 + target.getBbWidth() / 2 + extra));
                }
                Stand before = Travel.stand(player);
                Footing initial = new Footing(tick, before, before, true);
                course.tick(
                        initial,
                        new WorldField(line.hero),
                        this,
                        (current, stand, from, to) ->
                                Travel.move(player, current, stand, initial.tick(), from, to));
                helper.assertTrue(player.onGround(), "Lost the floor in tick " + tick);
                double moved = player.getZ() - start.z;
                double expected = Math.min(room, run.stepped(tick).z);
                helper.assertTrue(
                        Math.abs(moved - expected) < 1e-5,
                        "crowd="
                                + crowd
                                + " room="
                                + room
                                + " tick="
                                + tick
                                + " expected "
                                + expected
                                + " got "
                                + moved);
            }
        } finally {
            line.close();
            if (target != null) target.discard();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void serverMovesMiddleInTickSevenOnlyForAPinnedTrial(GameTestHelper helper) {
        for (int x : new int[] {2, 6}) {
            for (int z = 1; z <= 6; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        Line stock = new Line(helper, new Vec3(2.5, 2, 2.5), 0, false, (peer, tick) -> {});
        Line trial = new Line(helper, new Vec3(6.5, 2, 2.5), 0, false, (peer, tick) -> {});
        Sync.pin(trial.player, "trial", "", 0, List.of());
        var id = ResourceLocation.parse("slop_combat:sword");
        var ask = new Ask(id, 2, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        for (Line line : List.of(stock, trial)) {
            line.pause();
            Engine.start(line.hero, 1, ask).orElseThrow();
            helper.runAfterDelay(
                    6,
                    () ->
                            helper.assertTrue(
                                    Engine.press(line.player, Graph.Input.LIGHT, Steering.NONE),
                                    "Link refused"));
        }
        // Game tests run before the engine's end-of-tick callback.
        double start = trial.player.getZ();
        helper.runAfterDelay(
                8,
                () -> {
                    helper.assertTrue(
                            Math.abs(stock.player.getZ() - start - .7) < 1e-5, "V1 moved early");
                    helper.assertTrue(
                            Math.abs(trial.player.getZ() - start - .778) < 1e-5,
                            "Trial distance at tick 7: " + (trial.player.getZ() - start));
                });
        helper.runAfterDelay(
                9,
                () -> {
                    for (Line line : List.of(stock, trial)) {
                        helper.assertTrue(
                                Math.abs(line.player.getZ() - start - 1.068) < 1e-5,
                                "Distance at tick 8: " + (line.player.getZ() - start));
                        line.close();
                    }
                    helper.succeed();
                });
    }
}
