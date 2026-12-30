package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GroundContactTest {
    private static final AABB FLOOR = new AABB(-1, -1, 0, 1, 0, 3);
    private static final AABB WALL = new AABB(-1, 0, 1.5, 1, 2, 2.5);
    private final Run run;

    GroundContactTest() throws IOException {
        var base =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/gametest/resources/data/slop_combat_test/slop_combat");
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(base.resolve("graph/ground.json"))))
                        .getOrThrow();
        var path =
                BladePath.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(base.resolve("path/ground.json"))))
                        .getOrThrow();
        var id = ResourceLocation.parse("slop_combat_test:ground");
        var plan = Plan.of(id, graph, clip -> path).getOrThrow();
        run =
                Run.begin(
                                1,
                                plan,
                                new Ask(id, 1, 1, 1, false, Set.of(), Steering.NONE),
                                0,
                                r -> true)
                        .orElseThrow();
    }

    private record Scene(List<AABB> blocks, List<Sweep.BlockTouch> events)
            implements Course.Striker, Sweep.Collision {
        @Override
        public boolean able(Run current) {
            return true;
        }

        @Override
        public boolean strike(Run current, Graph.Blow blow, Contact hit) {
            throw new AssertionError(hit);
        }

        @Override
        public void ground(Run current, String blow, Graph.Side side, Sweep.BlockTouch touch) {
            events.add(touch);
        }

        @Override
        public List<AABB> blocks(AABB bounds) {
            return blocks;
        }

        @Override
        public List<Vec3> solid(Run current, Graph.Blow blow) {
            throw new AssertionError();
        }

        @Override
        public List<Target> near(AABB bounds) {
            return List.of();
        }

        @Override
        public boolean clear(Vec3 from, Vec3 to) {
            return true;
        }

        @Override
        public double eyes() {
            return 1.62;
        }
    }

    private List<Sweep.BlockTouch> cut(AABB... blocks) {
        var scene = new Scene(List.of(blocks), new ArrayList<>());
        var course = new Course(1, run);
        Stand feet = new Stand(Vec3.ZERO, 0, 0);
        for (int tick = 1; tick <= 4; tick++)
            course.tick(new Footing(tick, feet, feet, true), scene, scene);
        return scene.events;
    }

    @Test
    void oneEventForBothEdgesAcrossTicks() {
        var hits = cut(FLOOR);
        assertEquals(1, hits.size());
        var hit = hits.getFirst();
        assertEquals(Direction.UP, hit.normal());
        assertEquals(0, hit.place().y);
        assertEquals(1.6, hit.place().z, .02);
        assertEquals(2.7, hit.time(), .04);
        assertEquals(Math.sqrt(.5), hit.speed(), 1e-5);
        assertTrue(cut().isEmpty());
    }

    @Test
    void wallBeforeFloor() {
        var hits = cut(FLOOR, WALL);
        assertEquals(1, hits.size());
        assertEquals(Direction.NORTH, hits.getFirst().normal());
        assertEquals(1.5, hits.getFirst().place().z);
    }

    @Test
    void onlyNamedMovesCanReachThree() {
        assertEquals(Optional.empty(), run.part().impact());
        assertEquals(Optional.of(3), run.plan().node("slam").impact());
        assertEquals(0, GroundContact.fallback("dagger"));
        for (var kind : List.of("sword", "axe", "mace"))
            assertEquals(1, GroundContact.fallback(kind));
        for (var kind : List.of("hammer", "ultra_greatsword"))
            assertEquals(2, GroundContact.fallback(kind));
        for (var bad : List.of("-1", "1.5", "4", "true")) {
            assertTrue(
                    DataCodecs.impact(3)
                            .parse(JsonOps.INSTANCE, JsonParser.parseString(bad))
                            .error()
                            .isPresent());
        }
        assertTrue(
                DataCodecs.impact(2)
                        .parse(JsonOps.INSTANCE, JsonParser.parseString("3"))
                        .error()
                        .isPresent());
    }
}
