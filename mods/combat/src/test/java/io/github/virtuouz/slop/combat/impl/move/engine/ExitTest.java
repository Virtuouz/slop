package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Profile.Condition;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ExitTest {
    private static <T> T read(String folder, Codec<T> codec) throws IOException {
        Path path =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/gametest/resources/data/slop_combat_test/slop_combat",
                        folder,
                        "exits.json");
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path)))
                .getOrThrow();
    }

    private static Run wrath() throws IOException {
        var id = ResourceLocation.parse("slop_combat_test:exits");
        var plan =
                new Plan(id, read("graph", Graph.CODEC), Map.of(), read("profile", Profile.CODEC));
        var ask = new Ask(id, 1.6, 1, 1, false, Set.of(), Steering.NONE);
        return Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
    }

    @Test
    void automaticContinuationCurrentlyResetsVictimCap() throws IOException {
        var id = ResourceLocation.parse("slop_combat_test:exits");
        var path = read("path", BladePath.CODEC);
        var plan =
                new Plan(
                        id,
                        read("graph", Graph.CODEC),
                        Map.of("flurry", path, "middle", path),
                        read("profile", Profile.CODEC));
        var ask = new Ask(id, 1.6, 1, 1, false, Set.of(Graph.From.SPRINT), Steering.NONE);
        var first = Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
        assertEquals("flurry", first.node());
        var course = new Course(100, first);
        class Crowd implements Course.Striker, Course.Decisions, Field {
            final Set<Integer> hit = new HashSet<>();

            public double due(Run run) {
                return Rules.Order.automatic(run).due(run);
            }

            public Run decide(Run run, double at) {
                var target =
                        Rules.choose(run, Rules.Order.automatic(run), at, Set.of()).orElseThrow();
                return run.linked(plan, ask, target.node(), at, 8, true);
            }

            public boolean able(Run run) {
                return true;
            }

            public boolean strike(Run run, Graph.Blow blow, Contact contact) {
                assertEquals(first.action(), run.action());
                hit.add(contact.victim());
                return true;
            }

            public List<Target> near(AABB bounds) {
                var box = new AABB(-1, 0, -1, 1, 3, 2);
                return IntStream.rangeClosed(course.run().node().equals("middle") ? 17 : 1, 17)
                        .mapToObj(n -> new Target(n, box, box))
                        .toList();
            }

            public boolean clear(Vec3 from, Vec3 to) {
                return true;
            }

            public double eyes() {
                return 1.62;
            }
        }
        var crowd = new Crowd();
        var stand = new Stand(Vec3.ZERO, 0, 0);
        for (int tick = 1; tick <= 16; tick++) {
            course.tick(new Footing(tick, stand, stand, true), crowd, crowd);
            if (tick == 12) {
                assertEquals("middle", course.run().node());
                assertEquals(16, crowd.hit.size());
            }
        }
        // C3 must carry the cap across the whole action. Today a seventeenth victim gets hit.
        assertEquals(17, crowd.hit.size());
    }

    @Test
    void downYieldSettlementAndExpiry() throws IOException {
        Run r = wrath();
        for (double at :
                new double[] {3.19, 3.2, 3.21, 6.49, 6.5, 6.51, 7.99, 8, 8.01, 17.99, 18, 18.01}) {
            var order = Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, at, at);
            assertEquals(
                    at < 3.2 || at > 18 ? Double.POSITIVE_INFINITY : Math.max(8, at), order.due(r));
        }
        var held = Rules.Order.attack(Graph.Input.HEAVY, Steering.NONE, 5, 10);
        assertEquals(10, held.due(r));
        assertTrue(Rules.choose(r, held, 9, Set.of(Condition.HELD, Condition.LEFT)).isEmpty());
        assertTrue(Rules.choose(r, held, 10, Set.of(Condition.LEFT)).isEmpty());
        assertEquals(
                "loaded",
                Rules.choose(r, held, 10, Set.of(Condition.HELD, Condition.LEFT))
                        .orElseThrow()
                        .entry());
        assertTrue(Rules.choose(r, held, 18.01, Set.of(Condition.HELD, Condition.LEFT)).isEmpty());
    }

    @Test
    void refusalEndsSearchAndRollIsHalfOpen() throws IOException {
        Run r = wrath();
        var order = Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, 5, 5);
        assertTrue(Rules.choose(r, order, 8, Set.of(Condition.BACK)).isEmpty());
        assertEquals(
                "low",
                Rules.choose(
                                r,
                                order,
                                8,
                                Set.of(
                                        Condition.ROLL,
                                        Condition.AIR,
                                        Condition.RISING,
                                        Condition.BACK))
                        .orElseThrow()
                        .entry());
        assertEquals(3, Rules.roll(r, 1).orElseThrow());
        assertEquals(3, Rules.roll(r, 3).orElseThrow());
        assertEquals(6.99, Rules.roll(r, 6.99).orElseThrow());
        assertTrue(Rules.roll(r, 7).isEmpty());
        assertEquals(24, Rules.expires(Rules.resume(r, 2, 6)));
    }
}
