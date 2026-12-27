package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.data.Parts;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Places made of parts: the plain test castle, and a village on a slope. */
public class PartsTest {
    private static Catalog catalog;

    static Path pack() {
        try {
            return Path.of(PartsTest.class.getResource("/castle/data").toURI()).getParent();
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    @BeforeAll
    public static void load() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        catalog = PictureTool.read(pack(), FurnishTest.shippedPieces());
        assertEquals(List.of(), catalog.problems());
    }

    public static Recipe recipe(String name) {
        return catalog.recipe("test_castle:" + name).orElseThrow();
    }

    private static Site site(Recipe recipe, Facing front, List<Integer> ground) {
        boolean turned = front == Facing.EAST || front == Facing.WEST;
        int width = recipe.poi().size().width().max();
        int length = recipe.poi().size().length().max();
        return new Site(
                recipe.poi().site().kind(),
                turned ? length : width,
                turned ? width : length,
                recipe.poi().size().height().max(),
                front,
                ground);
    }

    private static Plan plan(Recipe recipe, Site site, long seed) {
        Planner.Result result = Planner.standard().plan(recipe, site, seed);
        return result.plan()
                .orElseThrow(() -> new AssertionError("seed " + seed + ": " + result.reason()));
    }

    private static List<Room> rooms(Plan plan, String name) {
        Set<Integer> spots =
                plan.map().spots().stream()
                        .filter(spot -> spot.room().orElse("").equals("test_castle:" + name))
                        .map(spot -> spot.id())
                        .collect(Collectors.toSet());
        return plan.rooms().stream().filter(room -> spots.contains(room.spot())).toList();
    }

    private static Grounds.Part part(Plan plan, String name) {
        return plan.grounds().orElseThrow().parts().stream()
                .filter(part -> part.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private static int area(Box box) {
        return box.width() * box.length();
    }

    @Test
    void castlesCanBeWalkedFromTheGateToTheThroneAndTheCells() {
        Recipe recipe = recipe("castle");
        for (long seed = 1; seed <= 60; seed++) {
            Facing front = Facing.values()[(int) seed % 4];
            Site site = site(recipe, front, List.of());
            Plan plan = plan(recipe, site, seed);
            assertEquals(List.of(), Walkthrough.walk(plan).problems(), "seed " + seed);

            int top = plan.rooms().stream().mapToInt(Room::floor).max().orElseThrow();
            int low = plan.rooms().stream().mapToInt(Room::floor).min().orElseThrow();
            Room throne = rooms(plan, "throne_room").get(0);
            assertEquals(top, throne.floor(), "seed " + seed);
            assertEquals(-2, low, "seed " + seed);
            assertFalse(rooms(plan, "kegs").isEmpty());
            rooms(plan, "cells").forEach(cells -> assertEquals(-2, cells.floor()));
            assertEquals(throne.spot(), plan.map().goal());
            String way =
                    plan.map().route().stream()
                            .map(spot -> plan.map().spots().get(spot).room().orElseThrow())
                            .collect(Collectors.joining(" "));
            assertTrue(way.contains("courtyard"), way);

            Grounds grounds = plan.grounds().orElseThrow();
            assertTrue(area(grounds.area()) >= 112 * 120);
            Box yard = grounds.open().get(0).box();
            int built =
                    area(part(plan, "nave").box())
                            + area(part(plan, "west_range").box())
                            + area(part(plan, "east_range").box());
            assertTrue(built * 2 > area(yard), "the castle fills most of the wall's inside");
            assertEquals(4, count(grounds, Grounds.TOP));
            assertTrue(count(grounds, Grounds.WALK) >= 5);
            assertTrue(grounds.posts().stream().anyMatch(post -> post.kind().equals("wall_walk")));
        }
    }

    private static long count(Grounds grounds, String kind) {
        return grounds.open().stream().filter(open -> open.kind().equals(kind)).count();
    }

    @Test
    void theGateFacesTheSideTheSiteWants() {
        Recipe recipe = recipe("castle");
        for (Facing front : Facing.values()) {
            Site site = site(recipe, front, List.of());
            Plan plan = plan(recipe, site, 7);
            Box gate = part(plan, "gate").box();
            Box nave = part(plan, "nave").box();
            int dx = gate.from().x() - nave.from().x();
            int dz = gate.from().z() - nave.from().z();
            Facing found =
                    Math.abs(dx) > Math.abs(dz)
                            ? dx > 0 ? Facing.EAST : Facing.WEST
                            : dz > 0 ? Facing.SOUTH : Facing.NORTH;
            assertEquals(front, found);
            Box area = plan.grounds().orElseThrow().area();
            assertEquals(new Pos(0, area.from().y(), 0), area.from());
            assertEquals(site.width(), area.width());
            assertEquals(site.length(), area.length());
        }
    }

    @Test
    void roomsOfDifferentPartsDoNotTouch() {
        Plan plan = plan(recipe("castle"), site(recipe("castle"), Facing.SOUTH, List.of()), 3);
        List<Room> rooms = plan.rooms();
        for (Room a : rooms) {
            for (Room b : rooms) {
                if (a.spot() < b.spot()) {
                    assertFalse(Joints.meet(Joints.grown(a.box(), 1), b.box()), a + " " + b);
                }
            }
        }
    }

    @Test
    void theSameSeedGivesTheSameCastleAndItCanBeSaved() {
        Recipe recipe = recipe("castle");
        Site site = site(recipe, Facing.WEST, List.of());
        Plan plan = plan(recipe, site, 11);
        assertEquals(plan, plan(recipe, site, 11));
        var saved = Plan.CODEC.encodeStart(JsonOps.INSTANCE, plan).getOrThrow();
        assertEquals(plan, Plan.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void villagesFollowTheSlope() {
        Recipe recipe = recipe("village");
        for (long seed = 1; seed <= 60; seed++) {
            Facing front = Facing.values()[(int) seed % 4];
            Site flat = site(recipe, front, List.of());
            List<Integer> land = new ArrayList<>();
            double steep = seed % 3 * 0.15;
            for (int z = 0; z < flat.length(); z++) {
                for (int x = 0; x < flat.width(); x++) {
                    double hills = 4 * Math.sin(x * 0.13 + seed) + 3 * Math.cos(z * 0.17);
                    land.add((int) Math.round(steep * (x - 40) + hills));
                }
            }
            Plan plan = plan(recipe, site(recipe, front, land), seed);
            assertEquals(List.of(), Walkthrough.walk(plan).problems(), "seed " + seed);
            Grounds grounds = plan.grounds().orElseThrow();
            Set<Integer> heights = new HashSet<>();
            grounds.parts().forEach(part -> heights.add(part.box().from().y()));
            assertTrue(heights.size() > 1, "every house at its own height, seed " + seed);
            Grounds.Open green = grounds.open().get(0);
            Pos from = green.box().from();
            for (int z = from.z(); z < from.z() + green.box().length(); z++) {
                for (int x = from.x() + 1; x < from.x() + green.box().width(); x++) {
                    assertTrue(Math.abs(green.feetAt(x, z) - green.feetAt(x - 1, z)) <= 1);
                }
            }
        }
    }

    @Test
    void mistakesInTheFileAreNamed() throws Exception {
        Path file = pack().resolve("data/test_castle/slop_poi/parts/castle.json");
        String good = Files.readString(file);
        assertEquals("", error(good));
        assertTrue(
                error(good.replace("\"goal\": \"crown\"", "\"goal\": \"moon\"")).contains("moon"));
        assertTrue(
                error(good.replace("\"of\": \"nave\"", "\"of\": \"cellar\"")).contains("cellar"));
        assertTrue(error(good.replace("\"thick\": 5", "\"thick\": 2")).contains("thick"));
    }

    private static String error(String json) {
        return Parts.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .error()
                .map(error -> error.message())
                .orElse("");
    }
}
