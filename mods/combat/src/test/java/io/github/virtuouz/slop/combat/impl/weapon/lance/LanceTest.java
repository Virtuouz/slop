package io.github.virtuouz.slop.combat.impl.weapon.lance;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.HashMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class LanceTest {
    private static final Path DATA =
            Path.of(
                    System.getProperty("slop.combat.folder"),
                    "src/main/resources/data/slop_combat/slop_combat");

    @Test
    void linkedSlicesKeepTheLanceClockOnly() throws IOException {
        for (String variant : new String[] {"main", "shield_main", "special", "shield_special"}) {
            for (var node : graph(variant).nodes().values()) {
                assertTrue(Lance.drawnClock(node.clip()));
            }
        }
        assertFalse(Lance.drawnClock(ResourceLocation.parse("slop_combat:sword/main")));
        assertFalse(Lance.drawnClock(ResourceLocation.parse("pack:lance/main")));
    }

    @Test
    void compressionRequiresAnotherBody() {
        assertEquals(1, Lance.compression(0, 1));
        assertEquals(1.0, Lance.compression(0, 3), 1e-6);
        assertEquals(1.32, Lance.compression(1, 2), 1e-6);
        assertEquals(1.64, Lance.compression(2, 4), 1e-6);
    }

    @Test
    void speedAndLoadHaveSeparateCaps() {
        assertEquals(.6, Lance.factor(0, .504, .504), 1e-5);
        assertEquals(.4125, Lance.factor(3, .252, .504), 1e-5);
        assertEquals(.90, Lance.factor(4, 1, .504), 1e-5);
        assertEquals(0, Lance.factor(4, 0, .504));
    }

    @Test
    void steerThroughNorthOrSpill() {
        assertFalse(Lance.spill(179, -171));
        assertFalse(Lance.spill(0, 12));
        assertTrue(Lance.spill(-179, 168));
        assertTrue(Lance.spill(0, -13));
    }

    @Test
    void braceSpendsOneCatchOnItsSource() {
        var guard = new io.github.virtuouz.slop.combat.impl.weapon.WeaponActions.Parry(2, 8);
        var first = java.util.UUID.randomUUID();
        var second = java.util.UUID.randomUUID();
        assertFalse(guard.catchHit(first, 1, 24));
        assertTrue(guard.catchHit(first, 2, 24));
        assertFalse(guard.catchHit(second, 4, 24));
        assertFalse(guard.counter(second, 6));
        assertTrue(guard.counter(first, 7));
        assertFalse(guard.counter(first, 8));
        var late = new io.github.virtuouz.slop.combat.impl.weapon.WeaponActions.Parry(2, 8);
        assertFalse(late.catchHit(first, 8, 24));
    }

    private Graph graph(String name) throws IOException {
        var paths = new HashMap<ResourceLocation, BladePath>();
        try (var files = Files.list(DATA.resolve("path/lance"))) {
            for (var f : files.toList()) {
                var path =
                        BladePath.CODEC
                                .parse(
                                        JsonOps.INSTANCE,
                                        JsonParser.parseString(Files.readString(f)))
                                .getOrThrow();
                paths.put(
                        ResourceLocation.parse(
                                "slop_combat:lance/"
                                        + f.getFileName().toString().replace(".json", "")),
                        path);
            }
        }
        var id = ResourceLocation.parse("slop_combat:lance/" + name);
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(
                                                DATA.resolve("graph/lance/" + name + ".json"))))
                        .getOrThrow();
        Plan.of(id, graph, paths::get).getOrThrow();
        return graph;
    }

    @Test
    void pressWindowsPreserveTheDrawnClock() throws IOException {
        for (String variant : new String[] {"", "shield_"}) {
            Graph g = graph(variant + "main");
            var rushed = g.nodes().get("main_short");
            assertEquals(6, rushed.from());
            assertTrue(rushed.links().isEmpty());
            assertEquals(1, rushed.blows().size());
            assertEquals(.61, rushed.blows().getFirst().damage(), 1e-5);
            for (String key : new String[] {"main", "giant_main"}) {
                var opening = g.nodes().get(key);
                var drive = g.nodes().get(key + "_drive");
                var plant = g.nodes().get(key + "_plant");
                assertEquals(7, opening.links().size());
                assertEquals(14, opening.ticks());
                assertEquals(14, drive.from());
                assertEquals(0, drive.distance().orElseThrow());
                assertEquals(0, plant.distance().orElseThrow());
                assertEquals(0, drive.blows().getFirst().damage());
                assertEquals(36, plant.from());
                assertEquals(42, plant.from() + plant.blows().getFirst().contact().orElseThrow());
                assertEquals(50, plant.from() + plant.ticks());
                assertEquals(variant.equals("shield_"), plant.clip().getPath().contains("shield-"));
                assertFalse(opening.blows().getFirst().interrupts());
            }
        }
    }

    @Test
    void holdCannotHitAndReleaseUsesOnePath() throws IOException {
        for (String name : new String[] {"special", "shield_special"}) {
            Graph g = graph(name);
            assertTrue(g.nodes().get("special").blows().isEmpty());
            var release = g.nodes().get("release");
            var recoil = g.nodes().get("withdraw");
            assertEquals(21, recoil.ticks());
            assertTrue(recoil.blows().isEmpty());
            assertEquals(-2.427, recoil.step().getLast().at().z, .002);
            assertEquals(5, release.from());
            assertEquals(68, release.from() + release.blows().getLast().contact().orElseThrow());
            assertEquals("release", g.charges().get("special").level(14).node());
            assertEquals("spent", g.charges().get("special").level(15).node());
            assertTrue(g.nodes().get("spent").blows().isEmpty());
        }
    }
}
