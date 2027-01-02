package io.github.virtuouz.slop.combat.impl.move.travel;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class HammerGameTest implements FabricGameTest {
    private static <T> T read(String file, Codec<T> codec) {
        try (var reader =
                new InputStreamReader(
                        HammerGameTest.class.getResourceAsStream(
                                "/hammerFixture/" + file + ".json"),
                        StandardCharsets.UTF_8)) {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void committedSlamFinishesBeforeFall(GameTestHelper test) {
        for (int z = 0; z < 8; z++) test.setBlock(3, 1, z, Blocks.STONE);
        var line = new Line(test, new Vec3(3.5, 2, 1.5), 0, false, (wire, tick) -> {});
        var player = line.player;
        var slam = run(plan(), true, Steering.NONE, player.server.getTickCount());
        test.assertTrue(Engine.start(new HurtGameTest.Body(player), slam), "slam");
        var attacker = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(5, 2, 5));
        Stagger.add(player, player.damageSources().mobAttack(attacker), 60);
        test.assertTrue(!Knockdown.active(player) && Knockdown.points(player) == 60, "interrupted");
        test.runAfterDelay(
                30,
                () -> {
                    test.assertTrue(
                            Knockdown.active(player) && Engine.of(player).isEmpty(), "never fell");
                    line.close();
                    test.succeed();
                });
    }

    private static Plan plan() {
        Graph graph = read("graph/cut", Graph.CODEC);
        Map<String, BladePath> paths = new java.util.HashMap<>();
        for (String name : graph.nodes().keySet())
            paths.put(name, read("path/" + name, BladePath.CODEC));
        return new Plan(
                ResourceLocation.parse("sketch:cut"),
                graph,
                paths,
                read("profile/cut", Profile.CODEC));
    }

    private static Run run(Plan plan, boolean slam, Steering keys, double start) {
        return Run.at(
                1,
                plan,
                new Ask(plan.id(), .6, 1, 1, false, Set.of(), keys),
                slam ? "main_slam" : "main",
                -1,
                StepWay.NONE,
                start,
                0,
                0,
                false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void inputs(GameTestHelper test) {
        var plan = plan();
        Run first = run(plan, false, Steering.NONE, 0);
        test.assertTrue(Math.abs(first.end() - 62 / 1.5) < .001, "single");
        test.assertTrue(
                !Double.isFinite(Rules.Order.automatic(first).due(first)),
                "one tap ends without a slam");
        for (int t = 1; t <= 28; t++) {
            var queued = Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, t, t + 1);
            test.assertTrue(Double.isFinite(queued.due(first)) == (t <= 27), "second tap at " + t);
        }
        var tap = Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, 1, 2);
        test.assertTrue(
                Rules.choose(first, tap, tap.due(first), Set.of())
                        .orElseThrow()
                        .node()
                        .equals("main_slam"),
                "queue");
        var slam = run(plan, true, Steering.NONE, tap.due(first));
        test.assertTrue(Math.abs(slam.end() - 56) < .001, "56 ticks");
        var hold = Rules.Order.attack(Graph.Input.HEAVY, Steering.NONE, 49, 55);
        test.assertTrue(
                Rules.choose(slam, hold, hold.due(slam), Set.of())
                        .orElseThrow()
                        .node()
                        .equals("special"),
                "hold");
        test.assertTrue(
                plan.profile().rules().orElseThrow().openers().stream()
                        .anyMatch(e ->
                                e.when().contains(Profile.Condition.SPRINT)
                                        && e.target()
                                                .map(t -> t.node().equals("vault"))
                                                .orElse(false)),
                "vault");
        test.assertTrue(
                HammerStep.choose(Steering.of(1, -1)) == StepWay.FORWARD
                        && HammerStep.choose(Steering.of(-1, 1)) == StepWay.BACK,
                "diagonal");
        for (int i = 0; i < 3; i++) {
            for (StepWay way : StepWay.values()) {
                if (way == StepWay.NONE) continue;
                test.assertTrue(
                        HammerStep.advance(i, way, 56) == new double[] {.8, 1, 1.5}[i],
                        "budget " + way);
            }
            test.assertTrue(
                    Math.abs(HammerStep.remaining(i, 3, .6) - 1.05 - .11 * i) < .001, "narrow");
            test.assertTrue(
                    Math.abs(HammerStep.remaining(i, 3, 1.6) - .55 - .11 * i) < .001, "wide");
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stepAndReach(GameTestHelper test) {
        var plan = plan();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var origin = test.absoluteVec(new Vec3(2, 3, 1));
        player.setPos(origin);
        var stand = new Stand(origin, 0, 0);
        int serial = 0;
        for (int i = 0; i < 3; i++) {
            for (var way : StepWay.values()) {
                var expected = way.in(0);
                var keys = Steering.of(expected.z, expected.x);
                HammerStep.steer(player, keys);
                var r = run(plan, i == 2, keys, ++serial * 100);
                double start = r.start() + (i == 1 ? 13 : 0);
                var actual = HammerStep.move(player, r, stand, start, start + 12, Vec3.ZERO);
                test.assertTrue(
                        actual.distanceTo(expected.scale(new double[] {.8, 1, 1.5}[i])) < .001,
                        "step " + i + " " + way);
            }
            for (var type : List.of(EntityType.ZOMBIE, EntityType.IRON_GOLEM)) {
                var mob = test.spawnWithNoFreeWill(type, new Vec3(2, 3, 4));
                var r = run(plan, i == 2, Steering.NONE, ++serial * 100);
                HammerStep.steer(player, Steering.NONE);
                double start = r.start() + (i == 1 ? 13 : 0);
                var move = HammerStep.move(player, r, stand, start, start + 12, new Vec3(0, 0, 2));
                test.assertTrue(
                        Math.abs(3 - move.z - mob.getBbWidth() / 2 - (1.65 - .11 * i)) < .001,
                        "edge " + type + " " + i + " " + move);
                mob.discard();
            }
        }
        test.succeed();
    }

    private record Lane(Target target) implements Field {
        @Override
        public List<Target> near(AABB box) {
            return List.of(target);
        }

        @Override
        public boolean clear(Vec3 a, Vec3 b) {
            return true;
        }

        @Override
        public double eyes() {
            return 1.62;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void drumBeforeShaft(GameTestHelper test) {
        var plan = plan();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var pos = test.absoluteVec(new Vec3(2, 3, 1));
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(2, 3, 3));
        var forward = Steering.of(1, 0);
        HammerStep.steer(player, forward);
        int serial = 0;
        for (int quarter = 6; quarter <= 16; quarter++) {
            for (double speed : new double[] {0, .114}) {
                player.setPos(pos);
                zombie.setPos(pos.add(0, 0, quarter / 4.0));
                String[] hits = {"-", "-", "-"};
                var striker =
                        new Course.Striker() {
                            @Override
                            public boolean able(Run r) {
                                return true;
                            }

                            @Override
                            public boolean strike(Run r, Graph.Blow blow, Contact contact) {
                                boolean weak = blow.edge().equals("haft");
                                String id = blow.id().replace("haft_", "");
                                int i = List.of("sweep", "cross", "slam").indexOf(id);
                                test.assertTrue(hits[i].equals("-"), "duplicate " + id);
                                hits[i] = weak ? "S" : "H";
                                var rule =
                                        plan.profile().rules().orElseThrow().nodes().get(r.node());
                                var share = rule.blows().get(blow.id()).share();
                                var full = rule.blows().get(id).share();
                                test.assertTrue(
                                        share.damage() == full.damage() * (weak ? .5 : 1)
                                                && share.push() == full.push() * (weak ? .5 : 1),
                                        "credit");
                                return true;
                            }
                        };
                double[] retreat = new double[3];
                int zero = 100 * ++serial;
                for (boolean slam : new boolean[] {false, true}) {
                    Run r = run(plan, slam, forward, zero + (slam ? 43 / 1.5 : 0));
                    Course course = new Course(player.getId(), r);
                    for (int t = slam ? 29 : 1; t <= (slam ? 56 : 29); t++) {
                        int tick = zero + t;
                        var stand = new Stand(player.position(), 0, 0);
                        var box = zombie.getBoundingBox();
                        double from = Math.max(tick - 1, r.start()),
                                to = slam ? tick : Math.min(tick, zero + 43 / 1.5);
                        var move =
                                HammerStep.move(
                                        player, r, stand, from, to, Travel.gone(r, from, to, 0));
                        int beat = slam ? 2 : from - zero >= 13 ? 1 : 0;
                        retreat[beat] += Math.max(0, -move.z);
                        test.assertTrue(retreat[beat] <= .50001, "retreat " + beat);
                        player.setPos(player.position().add(move));
                        zombie.setPos(
                                zombie.position()
                                        .add(
                                                0,
                                                0,
                                                -Math.min(
                                                        speed * (to - from),
                                                        Math.max(
                                                                0,
                                                                zombie.getZ()
                                                                        - player.getZ()
                                                                        - .7))));
                        course.tick(
                                new Footing(tick, stand, new Stand(player.position(), 0, 0), true),
                                new Lane(new Target(zombie.getId(), box, zombie.getBoundingBox())),
                                striker);
                    }
                }
                SlopCombat.LOGGER.info(
                        "Hammer range {} {} {}", quarter / 4.0, speed, String.join("", hits));
                if (quarter == 6)
                    test.assertTrue(
                            hits[0].equals(speed > 0 ? "S" : "H"), "inside drum " + hits[0]);
                if (quarter == 12 && speed > 0)
                    test.assertTrue(hits[0].equals("H"), "predict approach");
                if (quarter == 12 && speed == 0) test.assertTrue(hits[0].equals("H"), "drum wins");
            }
        }
        zombie.discard();
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mixedAndBlocked(GameTestHelper test) {
        var plan = plan();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var origin = test.absoluteVec(new Vec3(2.5, 2, 2.5));
        player.setPos(origin);
        var r = run(plan, false, Steering.of(0, 1), 0);
        var stand = new Stand(origin, 0, 0);
        for (int i = 0; i < 28; i++) {
            HammerStep.steer(player, Steering.of(0, i >= 10 ? -1 : 1));
            var v = HammerStep.move(player, r, stand, i, i + 1, Vec3.ZERO);
            player.setPos(player.position().add(v));
            if (i == 9)
                test.assertTrue(Math.abs(player.getX() - origin.x - .8) < .001, "first left");
        }
        test.assertTrue(Math.abs(player.getX() - origin.x + .2) < .001, "changed to right");
        var slam = run(plan, true, Steering.NONE, 43 / 1.5);
        HammerStep.steer(player, Steering.of(1, 0));
        HammerStep.enter(player, slam);
        HammerStep.steer(player, Steering.NONE);
        test.assertTrue(
                Math.abs(HammerStep.move(player, slam, stand, 29, 41, Vec3.ZERO).z - 1.5) < .001,
                "slam");
        for (boolean wall : new boolean[] {false, true}) {
            test.setBlock(2, 1, 2, net.minecraft.world.level.block.Blocks.STONE);
            if (wall) {
                test.setBlock(2, 1, 3, net.minecraft.world.level.block.Blocks.STONE);
                test.setBlock(2, 2, 3, net.minecraft.world.level.block.Blocks.STONE);
                test.setBlock(2, 3, 3, net.minecraft.world.level.block.Blocks.STONE);
            }
            player.setPos(origin);
            player.setOnGround(true);
            var stride = new Stride(player, Crowd.of(player), Stride.STANDING);
            var forward = run(plan, false, Steering.of(1, 0), 0);
            for (int i = 1; i <= 22; i++) stride.go(forward, new Stand(player.position(), 0, 0), i);
            test.assertTrue(
                    player.getZ() - origin.z < (wall ? .25 : .85)
                            && player.getY() >= origin.y - .01,
                    "unsafe " + wall + " " + player.position().subtract(origin));
        }
        test.succeed();
    }

    private static Run input(Plan plan, String node) {
        return Run.opening(
                1,
                plan,
                new Ask(plan.id(), .6, 1, 1, false, Set.of(), Steering.NONE),
                node,
                0,
                node.equals("wheel_air") ? 4 : node.equals("vault") ? 4.5 : 0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void branches(GameTestHelper test) {
        var plan = plan();
        var rules = plan.profile().rules().orElseThrow();
        var names =
                List.of(
                        "vault",
                        "wheel_air",
                        "gate",
                        "quake",
                        "push",
                        "stake_left",
                        "stake_right",
                        "ram",
                        "main");
        test.assertTrue(
                rules.openers().stream()
                        .map(e -> e.target().orElseThrow().node())
                        .toList()
                        .equals(names),
                "priority");
        for (var name : names.subList(0, 8)) {
            var run = input(plan, name);
            for (var opener : rules.openers()) {
                var expected = opener.target().orElseThrow().node();
                var facts = java.util.EnumSet.of(Profile.Condition.PRESS);
                facts.addAll(opener.when());
                var key = new Rules.Order(Profile.Request.LIGHT, Steering.NONE, 1, 2, null, facts);
                var due = key.due(run);
                test.assertTrue(
                        Rules.choose(run, key, due, Set.of()).orElseThrow().node().equals(expected),
                        name + " to " + expected);
                if (expected.equals(name))
                    test.assertTrue(due >= run.end() - .001, "repeated early " + name);
            }
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "hammer_angles")
    public void windupReach(GameTestHelper test) {
        var plan = plan();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var origin = test.absoluteVec(new Vec3(3.5, 2, 1.5));
        for (int x = 0; x <= 7; x++)
            for (int z = 0; z <= 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        for (String name : List.of("main", "ram", "stake_right")) {
            boolean close = name.equals("stake_right");
            for (double gap : close ? new double[] {1} : new double[] {2, 3})
                for (int degrees : close ? new int[] {0} : new int[] {-30, 30}) {
                    var hit =
                            lane(
                                    test,
                                    player,
                                    origin,
                                    input(plan, name),
                                    name,
                                    gap,
                                    Math.toRadians(degrees),
                                    false);
                    test.assertTrue(hit[0] || hit[1], name + " missed " + gap + " at " + degrees);
                }
        }
        test.succeed();
    }

    private static boolean[] lane(
            GameTestHelper test,
            net.minecraft.world.entity.player.Player player,
            Vec3 origin,
            Run run,
            String name,
            double gap,
            double angle,
            boolean walk) {
        player.setPos(origin);
        player.setYRot(0);
        player.setOnGround(true);
        var zombie =
                test.spawn(
                        EntityType.ZOMBIE,
                        new Vec3(3.5 + gap * Math.sin(angle), 2, 1.5 + gap * Math.cos(angle)));
        zombie.setNoAi(!walk);
        zombie.setYRot(180);
        zombie.setTarget(player);
        zombie.setOnGround(true);
        var start = zombie.position();
        var stride = new Stride(player, Crowd.of(player), Stride.STANDING);
        var course = new Course(player.getId(), run);
        var stand = new Stand(origin, 0, 0);
        boolean[] hit = new boolean[3];
        var strike =
                new Course.Striker() {
                    public boolean able(Run r) {
                        return true;
                    }

                    public boolean strike(Run r, Graph.Blow blow, Contact c) {
                        if (blow.id().equals(name) || blow.id().equals("sweep")) hit[0] = true;
                        if (blow.edge().equals("haft")) hit[1] = true;
                        return true;
                    }
                };
        for (int tick = 1;
                tick <= Math.ceil(run.time(run.part().blows().getFirst().at().end()));
                tick++) {
            var box = zombie.getBoundingBox();
            stride.go(run, stand, tick);
            zombie.tick();
            var after =
                    Travel.turned(
                            run,
                            stand,
                            stand.at(player.position()),
                            tick,
                            Travel.mark(run, player, Crowd.of(player)));
            course.tick(
                    new Footing(tick, stand, after, player.onGround()),
                    new Lane(new Target(zombie.getId(), box, zombie.getBoundingBox())),
                    strike);
            stand = after;
        }
        hit[2] = zombie.position().subtract(start).horizontalDistance() > .1;
        zombie.discard();
        return hit;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "hammer_lanes", timeoutTicks = 1200)
    public void directionalReach(GameTestHelper test) {
        var plan = plan();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var origin = test.absoluteVec(new Vec3(3.5, 2, 1.5));
        for (int x = 0; x <= 7; x++)
            for (int z = 0; z <= 8; z++)
                test.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
        for (var name :
                List.of(
                        "ram",
                        "push",
                        "stake_left",
                        "stake_right",
                        "quake",
                        "wheel_air",
                        "gate",
                        "vault")) {
            var run = input(plan, name);
            boolean sprint = name.equals("gate") || name.equals("vault");
            for (boolean walk : List.of(false, true))
                for (double gap :
                        sprint
                                ? new double[] {4, 5, 6}
                                : name.startsWith("stake_")
                                        ? new double[] {2, 2.5, 3, 3.3, 3.6}
                                        : new double[] {2, 2.5, 3}) {
                    int heads = 0, handles = 0, moved = 0;
                    for (int trial = 0; trial < 20; trial++) {
                        var hit = lane(test, player, origin, run, name, gap, 0, walk);
                        if (hit[0]) heads++;
                        if (hit[1]) handles++;
                        if (hit[2]) moved++;
                    }
                    test.assertTrue(
                            heads >= (walk ? 17 : 19),
                            name + " head contacts " + heads + " at " + gap + " walking=" + walk);
                    SlopCombat.LOGGER.info(
                            "Input range {} {} {} heads {} haft {} moved {}",
                            name,
                            walk,
                            gap,
                            heads,
                            handles,
                            moved);
                }
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void quakeRadius(GameTestHelper test) {
        for (String move : List.of("quake", "vault")) {
            var run = input(plan(), move);
            var ring =
                    run.part().blows().stream()
                            .filter(b -> b.impact().ring() > 0)
                            .findFirst()
                            .orElseThrow();
            var stand = new Stand(Vec3.ZERO, 0, 0);
            double time = run.time(ring.contact().orElseThrow());
            var edge = run.edge(ring, stand, time);
            var center = edge.getFirst().lerp(edge.getLast(), .5);
            for (double gap : new double[] {2.9, 3.1}) {
                var box =
                        new AABB(
                                center.x + gap,
                                0,
                                center.z - .3,
                                center.x + gap + .6,
                                1.95,
                                center.z + .3);
                var field = new Lane(new Target(3, box, box));
                var result =
                        Sweep.trace(
                                1,
                                run,
                                ring,
                                new Footing((long) Math.ceil(time), stand, stand, true),
                                run.time(ring.at().first()),
                                run.time(ring.at().end()),
                                field,
                                id -> true);
                test.assertTrue(
                        result.contacts().size() == (gap < 3 ? 1 : 0),
                        move + " bystander at " + gap);
            }
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "hammer_jump")
    public void lateTurn(GameTestHelper test) {
        var moves = plan();
        for (String name : List.of("wheel_air", "vault")) {
            var run = input(moves, name);
            var air = run.airPhase();
            var late = air.waitForGround(run, 2);
            var early = air.waitForGround(run, 4);
            test.assertTrue(
                    late.tick(0) == air.landing() / 2 && early.tick(0) == run.tick(0), "entry");
            var touched = air.advance(late, 0, 1, true);
            test.assertTrue(
                    touched.tick(0) == late.tick(0) && touched.tick(1) == air.landing(),
                    "one tick landing");
            test.assertTrue(touched.tick(2) == air.landing() + 1, "recovery");
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "hammer_jump")
    public void followJump(GameTestHelper test) {
        var moves = plan();
        for (int z = 0; z <= 10; z++)
            test.setBlock(3, 1, z, net.minecraft.world.level.block.Blocks.STONE);
        var origin = test.absoluteVec(new Vec3(3.5, 2, 1.5));
        var plain = test.makeMockPlayer(GameType.SURVIVAL);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        for (String name : List.of("wheel_air", "vault")) {
            for (boolean running : List.of(false, true)) {
                for (int press : List.of(2, 9)) {
                    for (int trial = 0; trial < 20; trial++) {
                        for (var body : List.of(plain, player)) {
                            body.setPos(origin);
                            body.setOnGround(true);
                            body.setYRot(0);
                            body.setSprinting(running);
                            body.setDeltaMovement(0, 0, running ? .1 + trial * .003 : 0);
                            body.jumpFromGround();
                        }
                        Run run = null;
                        for (int t = 0; t < 16; t++) {
                            if (t == press) run = Travel.forecast(input(moves, name), player);
                            plain.travel(Vec3.ZERO);
                            if (run != null)
                                test.assertTrue(
                                        !Stride.carries(run, t - press + 1),
                                        name + " took over jump");
                            player.travel(Vec3.ZERO);
                            test.assertTrue(
                                    player.position().equals(plain.position())
                                            && player.getDeltaMovement()
                                                    .equals(plain.getDeltaMovement()),
                                    name + " speed or height");
                            if (run == null) continue;
                            var air = run.airPhase();
                            int age = t - press + 1;
                            run = air.advance(run, age - 1, age, Travel.supported(player));
                            if (player.onGround()) {
                                test.assertTrue(
                                        run.tick(age) == air.landing(), name + " missed ground");
                                break;
                            }
                            test.assertTrue(run.tick(age) < air.landing(), name + " early landing");
                        }
                        test.assertTrue(player.onGround() && run != null, name + " no jump");
                    }
                }
            }
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "hammer_descent")
    public void touchdown(GameTestHelper test) {
        var moves = plan();
        var player =
                new Line.Twin(
                        test.getLevel(),
                        new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Fall"));
        for (var block :
                List.of(Blocks.STONE_STAIRS, Blocks.STONE_SLAB, Blocks.WATER, Blocks.STONE)) {
            test.setBlock(3, 1, 2, Blocks.STONE);
            test.setBlock(3, 2, 2, block);
            if (block == Blocks.STONE) {
                test.setBlock(3, 24, 1, Blocks.STONE);
                for (int z = 3; z <= 7; z++) test.setBlock(3, 2, z, Blocks.STONE);
                player.setPos(test.absoluteVec(new Vec3(3.5, 25, 1.9)));
                player.wades();
                player.setOnGround(true);
                player.setDeltaMovement(0, -.08, .45);
                player.travel(Vec3.ZERO);
                player.travel(Vec3.ZERO);
                test.assertTrue(!player.onGround(), "still on ledge");
            } else {
                player.setPos(test.absoluteVec(new Vec3(3.5, 5, 2.25)));
                player.setOnGround(false);
                player.setDeltaMovement(0, -.1, 0);
            }
            var run = Travel.forecast(input(moves, "wheel_air"), player);
            var air = run.airPhase();
            int tick = 0;
            while (air.waiting(run) && tick < 40) {
                player.travel(Vec3.ZERO);
                tick++;
                run = air.advance(run, tick - 1, tick, Travel.supported(player));
                player.wades();
                test.assertTrue(
                        air.waiting(run) == !(player.onGround() || player.isInWater()),
                        "wrong contact " + block);
            }
            test.assertTrue(run.tick(tick) == air.landing(), "missed " + block);
            test.assertTrue(run.tick(tick + 1) == air.landing() + 1, "skipped recovery");
            if (block == Blocks.WATER)
                test.assertTrue(player.isInWater() && !player.onGround(), "water bottom");
        }
        var run = Travel.forecast(input(moves, "vault"), player);
        var air = run.airPhase();
        for (int i = 1; i < 60; i++)
            test.assertTrue(
                    air.advance(run, i - 1, i, false) == run && run.tick(i) < air.landing(),
                    "lost hold");
        test.assertTrue(air.advance(run, 59, 60, false) == null, "unbounded wait");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "hammer_floor")
    public void wheelCeilingWaterAndLedge(GameTestHelper test) {
        var plan = plan();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var origin = test.absoluteVec(new Vec3(3.5, 2, 2.5));
        var stone = net.minecraft.world.level.block.Blocks.STONE;
        test.setBlock(3, 1, 2, stone);
        player.setPos(origin);
        player.setOnGround(true);
        var stride = new Stride(player, Crowd.of(player), Stride.STANDING);
        var ram = input(plan, "ram");
        for (int i = 1; i <= 15; i++) stride.go(ram, new Stand(player.position(), 0, 0), i);
        test.assertTrue(
                player.getZ() - origin.z < .85 && player.getY() >= origin.y - .01,
                "ram across ledge");
        for (int z = 2; z <= 5; z++) {
            test.setBlock(3, 1, z, stone);
            test.setBlock(3, 4, z, stone);
        }
        player.setPos(origin);
        player.setOnGround(true);
        player.setDeltaMovement(Vec3.ZERO);
        player.jumpFromGround();
        var wheel = Travel.forecast(input(plan, "wheel_air"), player);
        boolean ceiling = false;
        for (int i = 1; i <= 6; i++) {
            test.assertTrue(!Stride.carries(wheel, i), "wheel replaced jump");
            player.travel(Vec3.ZERO);
            wheel = wheel.airPhase().advance(wheel, i - 1, i, Travel.supported(player));
            if (player.verticalCollision && !player.onGround())
                test.assertTrue(wheel.airPhase().waiting(wheel), "landed on ceiling");
            ceiling |= player.verticalCollision && !player.onGround();
            test.assertTrue(player.getBoundingBox().maxY <= origin.y + 2.001, "through ceiling");
        }
        test.assertTrue(ceiling, "no ceiling contact");
        player.setPos(origin);
        test.setBlock(3, 2, 2, net.minecraft.world.level.block.Blocks.WATER);
        player.tick();
        var facts = new Rules.Movement(player).visual(player, Steering.NONE, 1);
        test.assertTrue(
                facts.contains(Profile.Condition.WADING) && !facts.contains(Profile.Condition.AIR),
                "water opens wheel");
        test.succeed();
    }
}
