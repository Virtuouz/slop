package io.github.virtuouz.slop.bosses.shatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

/** The two shipped halves of the End's island. */
class BreakShapeTest {
    // As far as the main island reaches, and a little more.
    private static final int ISLAND = 125;
    private static final double SPRINT = 5.6;

    private static String json(String name) throws IOException {
        try (var in =
                BreakShapeTest.class.getResourceAsStream(
                        "/data/slop_bosses/arena_break/" + name + ".json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static BreakShape shape(String name) throws IOException {
        return BreakShape.parse(SlopBosses.id(name), json(name));
    }

    @Test
    void theMiddleNeverGoesAndTheSidesNeverMeet() throws IOException {
        BreakShape west = shape("end_west");
        BreakShape east = shape("end_east");
        int gone = 0;
        for (int x = -ISLAND; x <= ISLAND; x++) {
            for (int z = -ISLAND; z <= ISLAND; z++) {
                for (int y = 0; y <= 100; y += 5) {
                    boolean w = west.contains(x, y, z);
                    boolean e = east.contains(x, y, z);
                    assertFalse(w && e, "Both at " + x + ", " + y + ", " + z);
                    if (Math.hypot(x, z) <= 22 || Math.abs(x) < 18) {
                        assertFalse(w || e, "Gone at " + x + ", " + y + ", " + z);
                    }
                    if (Math.abs(x) > 32
                            && Math.abs(z) > 6
                            && Math.hypot(x, z) > 40
                            && Math.hypot(x, z) < ISLAND) {
                        assertTrue(w || e, "Left at " + x + ", " + y + ", " + z);
                    }
                    gone += w || e ? 1 : 0;
                }
            }
        }
        assertTrue(gone > 0);
    }

    /** From the farthest rim, straight to the ground that stays, before the wave is there. */
    @Test
    void whoeverRunsAtOnceGetsAway() throws IOException {
        for (String name : new String[] {"end_west", "end_east"}) {
            BreakShape shape = shape(name);
            int way = name.endsWith("west") ? -1 : 1;
            for (int z = -100; z <= 100; z += 4) {
                int far = (int) Math.sqrt(Math.max(0, 105 * 105 - z * z));
                int edge = 0;
                while (!shape.contains(edge * way, 60, z) && edge < far) {
                    edge++;
                }
                double seconds = (far - edge) / SPRINT;
                double blow = shape.line(shape.blow()).away(edge * way + 0.5, z);
                double left = shape.warningTicks() / 20.0 + blow / shape.breakSpeed();
                assertTrue(seconds < left, name + " at " + z + ": " + seconds + " of " + left);
            }
        }
    }

    /** Ground and towers are apart, and nothing is left out or done twice. */
    @Test
    void everyBlockHasItsTurnOnce() throws IOException {
        BreakShape west = shape("end_west");
        Tower thin = new Tower(-42, 0, 2, 79);
        Tower thick = new Tower(-34, 24, 5, 103);
        List<Tower> towers = List.of(thin, thick);
        List<Tiles.Tile> breaking =
                Tiles.breaking(west.line(west.blow()), west, west.chunks(), towers);
        List<Tiles.Tile> mending = Tiles.mending(west, west.chunks(), towers);
        for (List<Tiles.Tile> tiles : List.of(breaking, mending)) {
            for (int x = -52; x <= -24; x++) {
                for (int z = -8; z <= 34; z++) {
                    for (int y = 0; y <= 110; y++) {
                        if (west.contains(x, y, z)) {
                            Tiles.Tile only = only(tiles, x, y, z);
                            assertEquals(thin.has(x, y, z) || thick.has(x, y, z), only.falls());
                        }
                    }
                }
            }
        }
        // It stands until the ground around it has gone, and grows upward out of the new ground.
        double foot = only(breaking, -42, 60, 0).away();
        assertEquals(foot, only(breaking, -42, 78, 0).away());
        assertTrue(only(breaking, -46, 60, 0).away() < foot);
        assertTrue(only(mending, -42, 60, 0).away() < only(mending, -42, 78, 0).away());
        assertTrue(only(mending, -46, 60, 0).away() < only(mending, -42, 60, 0).away());
    }

    private static Tiles.Tile only(List<Tiles.Tile> tiles, int x, int y, int z) {
        List<Tiles.Tile> found =
                AT
                        .computeIfAbsent(
                                tiles,
                                all -> {
                                    Map<Long, List<Tiles.Tile>> squares = new HashMap<>();
                                    for (Tiles.Tile tile : all) {
                                        squares.computeIfAbsent(
                                                        ChunkPos.asLong(tile.x(), tile.z()),
                                                        at -> new ArrayList<>())
                                                .add(tile);
                                    }
                                    return squares;
                                })
                        .get(ChunkPos.asLong(x & -4, z & -4))
                        .stream()
                        .filter(tile -> y >= tile.minY() && y <= tile.maxY() && tile.has(x, y, z))
                        .toList();
        assertEquals(1, found.size(), "At " + x + ", " + y + ", " + z);
        return found.getFirst();
    }

    private static final Map<List<Tiles.Tile>, Map<Long, List<Tiles.Tile>>> AT =
            new IdentityHashMap<>();

    @Test
    void theEdgeIsRagged() throws IOException {
        BreakShape west = shape("end_west");
        int least = 100;
        int most = 0;
        for (int z = -100; z <= 100; z++) {
            int edge = 0;
            while (!west.contains(-edge, 60, z)) {
                edge++;
            }
            if (Math.abs(z) > 30) {
                least = Math.min(least, edge);
                most = Math.max(most, edge);
            }
        }
        assertTrue(most - least >= 3, least + " to " + most);
    }

    @Test
    void aMistakeIsRefused() throws IOException {
        String good = json("end_west");
        for (String bad :
                new String[] {
                    good.replace("\"ragged\"", "\"raged\""),
                    good.replace("[-1, 0]", "[0, 0]"),
                    good.replace("\"radius\": 160", "\"radius\": 9999")
                }) {
            assertThrows(
                    JsonParseException.class, () -> BreakShape.parse(SlopBosses.id("bad"), bad));
        }
    }

    @Test
    void theGroundFallsInSlabsThatGoWithTheWave() throws IOException {
        for (String name : List.of("end_west", "end_east")) {
            BreakShape shape = shape(name);
            Blow blow = shape.line(shape.blow());
            Slabs slabs = new Slabs(shape, blow);
            Slabs again = new Slabs(shape, blow);
            for (int x = -ISLAND; x <= ISLAND; x += 3) {
                for (int z = -ISLAND; z <= ISLAND; z += 3) {
                    for (int y = 10; y <= 70; y += 20) {
                        if (!shape.contains(x, y, z)) {
                            continue;
                        }
                        Slabs.Slab slab = slabs.of(x, y, z);
                        assertNotNull(slab, "Nothing falls at " + x + ", " + y + ", " + z);
                        // The wave asks for the middle of its square.
                        double away =
                                blow.away(
                                        Math.floorDiv(x, Tiles.SIZE) * Tiles.SIZE + 2,
                                        Math.floorDiv(z, Tiles.SIZE) * Tiles.SIZE + 2);
                        assertEquals(away, slab.away(), Slabs.TOGETHER, "Another time than its");
                        assertEquals(slab, again.of(x, y, z), "Not the same for everyone");
                    }
                }
            }
            double last = 0;
            for (Slabs.Slab slab : slabs.all()) {
                assertTrue(slab.away() >= last, "Not in the order of the wave");
                last = slab.away();
            }
        }
    }
}
