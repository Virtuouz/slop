package io.github.virtuouz.slop.biomes.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.biomes.data.Mistake;
import io.github.virtuouz.slop.biomes.data.PartKind;
import io.github.virtuouz.slop.biomes.data.Thing;
import io.github.virtuouz.slop.biomes.growth.shape.Cells;
import io.github.virtuouz.slop.biomes.growth.shape.Land;
import io.github.virtuouz.slop.biomes.growth.shape.Paint;
import io.github.virtuouz.slop.biomes.growth.shape.Role;
import io.github.virtuouz.slop.biomes.growth.shape.Shapes;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What holds for every shape, tried with many seeds on uneven land. */
class ShapesTest {
    private static final int SEEDS = 60;

    private record Pos(int x, int y, int z) {
        private List<Pos> beside() {
            return List.of(
                    new Pos(x + 1, y, z),
                    new Pos(x - 1, y, z),
                    new Pos(x, y + 1, z),
                    new Pos(x, y - 1, z),
                    new Pos(x, y, z + 1),
                    new Pos(x, y, z - 1));
        }
    }

    /** Gentle hills, and the foot stands on the ground. */
    private static final Land HILLS =
            new Land() {
                private int height(int x, int z) {
                    return (int) Math.round(2 * Math.sin(x * 0.13) + 1.5 * Math.cos(z * 0.17));
                }

                @Override
                public int at(int x, int z) {
                    return height(x, z) - height(0, 0) - 1;
                }

                @Override
                public int above() {
                    return 100;
                }
            };

    private static final List<String> TREES =
            List.of(
                    "{'trunk': {'height': {'min': 8, 'max': 16}, 'width': 1}, 'crown': {'size': {'min': 3, 'max': 6}}, 'roots': {}}",
                    "{'trunk': {'height': 18, 'width': 3}, 'crown': {'size': 11}, 'roots': {}}",
                    "{'trunk': {'shape': 'crooked', 'height': 14, 'width': 2, 'lean': 0.6}, 'crown': {'shape': 'flat', 'size': 9}, 'roots': {'shape': 'stilts'}}",
                    "{'trunk': {'height': 28, 'width': 9, 'hollow': true}, 'crown': {'shape': 'flat', 'size': 16}, 'roots': {'length': 6}}",
                    "{'trunk': {'height': 22, 'width': 2}, 'crown': {'shape': 'ragged', 'size': 7, 'full': 0.5}}",
                    "{'trunk': {'shape': 'crooked', 'height': 12, 'width': 2}, 'crown': {'shape': 'bare', 'size': 9}, 'roots': {}}");

    private static final String WINGED =
            "{'trunk': {'height': {'min': 13, 'max': 25}, 'width': {'min': 3.5, 'max': 6}, 'lean': 0.12, 'taper': 0.5}, 'crown': {'shape': 'wings', 'size': {'min': 12, 'max': 23.2}, 'wings': {'shut': 0.3, 'blind': 0.2}}, 'roots': {'shape': 'legs', 'length': {'min': 4, 'max': 11}, 'count': 6}, 'hanging': {'share': 0.006, 'length': {'min': 1, 'max': 4}, 'cocoon': {}}, 'ring': {'size': {'min': 4, 'max': 8.5}}}";

    private static final String FALLEN_WING =
            "{'crown': {'shape': 'wings', 'size': {'min': 13, 'max': 22}}}";

    private static final List<String> OTHERS =
            List.of(
                    WINGED,
                    FALLEN_WING,
                    "{'trunk': {'shape': 'fallen', 'height': 16, 'width': 2}, 'roots': {}}",
                    "{'trunk': {'shape': 'fallen', 'height': 24, 'width': 6, 'hollow': true}}",
                    "{'trunk': {'shape': 'stump', 'height': 7, 'width': 11, 'hollow': true}, 'roots': {}}",
                    "{'rock': {'size': 6}}",
                    "{'rock': {'shape':'ridge','size':8,'width':6,'height':5,'lobes':[{'along':-0.4,'radius':0.6},{'along':0.4,'radius':0.6,'side':1}]}}",
                    "{'rock': {'shape': 'spike', 'count': 5, 'height': 20}}",
                    "{'rock': {'shape': 'arch', 'size': 12, 'height': 14, 'width': 5}}",
                    "{'rock': {'shape': 'arch', 'size': 8, 'gap': 0.25, 'count': 5}}",
                    "{'rock': {'shape': 'fan', 'size': 8, 'height': 14}}");

    private static Thing thing(String json) {
        return PartKind.THING.read(
                JsonParser.parseString(json.replace('\'', '"')).getAsJsonObject());
    }

    private static Map<Pos, Integer> blocks(Thing thing, long seed, Land land) {
        Map<Pos, Integer> blocks = new HashMap<>();
        Cells cells = Shapes.make(thing, seed, land);
        if (cells != null) {
            cells.each((x, y, z, cell) -> blocks.put(new Pos(x, y, z), cell));
        }
        return blocks;
    }

    @Test
    void aRidgeHasTwoHighPointsAndACoverAboveTheStone() {
        Thing ridge =
                thing(
                        """
                        {"rock":{"shape":"ridge","size":8,"angle":0,"width":6,"height":6,"slab":"minecraft:andesite_slab",
                          "lobes":[{"along":-0.375,"radius":0.625},{"along":0.375,"radius":0.625}]},
                         "cover":{"share":1}}
                        """);
        var raised = blocks(ridge, 416, HILLS);
        assertTrue(raised.values().stream().anyMatch(cell -> Cells.role(cell) == Role.SLAB));
        raised.forEach((p, cell) -> {
            if (Cells.role(cell) == Role.COVER) {
                assertEquals(Role.ROCK, Cells.role(raised.get(new Pos(p.x, p.y - 1, p.z))));
            }
        });
        assertEquals(raised, blocks(ridge, 416, HILLS));
        for (int x : List.of(-3, 3)) {
            assertEquals(Role.COVER, Cells.role(raised.get(new Pos(x, 6, 0))));
            assertEquals(Role.ROCK, Cells.role(raised.get(new Pos(x, 5, 0))));
        }
        assertEquals(Role.COVER, Cells.role(raised.get(new Pos(0, 5, 0))));
        assertTrue(raised.keySet().stream().allMatch(p -> Math.abs(p.z) < 3));
        assertThrows(
                Mistake.class,
                () -> thing("{'rock':{'shape':'ridge','lobes':[{'along':0.7,'radius':0.4}]}}"));
    }

    @Test
    void aNarrowPatchFollowsItsBearingAndACushionFollowsTheGround() {
        Thing strip = thing("{'patch':{'size':10,'share':1,'breadth':0.15,'angle':90}}");
        var grass = blocks(strip, 382, HILLS);
        assertTrue(grass.keySet().stream().anyMatch(p -> Math.abs(p.z) > 4));
        assertTrue(grass.keySet().stream().allMatch(p -> Math.abs(p.x) <= 1));
        Thing cushion = thing("{'crown':{'size':5,'layers':1}}");
        var leaves = blocks(cushion, 382, HILLS);
        assertTrue(leaves.size() > 20);
        leaves.keySet().forEach(p -> assertEquals(HILLS.at(p.x, p.z) + 1, p.y));
    }

    @Test
    void theSameSeedGivesTheSameAndAnotherSomethingElse() {
        for (String json : TREES) {
            Thing thing = thing(json);
            assertEquals(blocks(thing, 5, HILLS), blocks(thing, 5, HILLS), json);
            Set<Map<Pos, Integer>> all = new HashSet<>();
            for (int seed = 0; seed < SEEDS; seed++) {
                all.add(blocks(thing, seed, HILLS));
            }
            assertEquals(SEEDS, all.size(), "Some are alike: " + json);
        }
    }

    @Test
    void nothingGoesBeyondItsReach() {
        for (List<String> some : List.of(TREES, OTHERS)) {
            for (String json : some) {
                Thing thing = thing(json);
                int farthest = 0;
                for (int seed = 0; seed < SEEDS; seed++) {
                    for (Pos pos : blocks(thing, seed, HILLS).keySet()) {
                        farthest = Math.max(farthest, Math.max(Math.abs(pos.x), Math.abs(pos.z)));
                    }
                }
                assertTrue(farthest <= thing.reach(), farthest + " of " + json);
                assertNotEquals(0, farthest, json);
            }
        }
    }

    /** From a foot or the ground, by whole sides of blocks, everything solid can be reached. */
    @Test
    void nothingFloats() {
        for (List<String> some : List.of(TREES, OTHERS)) {
            for (String json : some) {
                Thing thing = thing(json);
                for (int seed = 0; seed < SEEDS; seed++) {
                    Map<Pos, Integer> blocks = blocks(thing, seed, HILLS);
                    blocks.values().removeIf(cell -> Cells.role(cell) == Role.AIR);
                    Set<Pos> held = new HashSet<>();
                    Deque<Pos> open = new ArrayDeque<>();
                    blocks.forEach((pos, cell) -> {
                        if (Cells.foot(cell) || pos.y <= HILLS.at(pos.x, pos.z) + 1) {
                            held.add(pos);
                            open.add(pos);
                        }
                    });
                    while (!open.isEmpty()) {
                        for (Pos next : open.pop().beside()) {
                            if (blocks.containsKey(next) && held.add(next)) {
                                open.add(next);
                            }
                        }
                    }
                    Set<Pos> loose = new HashSet<>(blocks.keySet());
                    loose.removeAll(held);
                    assertEquals(Set.of(), loose, "Seed " + seed + " of " + json);
                }
            }
        }
    }

    /** Then they stay while the tree stands and fall when it is felled. */
    @Test
    void leavesAreNearWood() {
        for (String json : TREES) {
            Thing thing = thing(json);
            for (int seed = 0; seed < SEEDS; seed++) {
                int leaves = 0;
                for (int cell : blocks(thing, seed, HILLS).values()) {
                    if (Cells.role(cell) == Role.LEAF) {
                        leaves++;
                        assertTrue(Cells.number(cell) <= Cells.LEAF_FAR, "Too far: " + json);
                    }
                }
                boolean bare = json.contains("bare");
                assertEquals(bare, leaves == 0, leaves + " leaves with seed " + seed + ": " + json);
            }
        }
    }

    /** Terraces as high as in the Wingwood. */
    @Test
    void oneCanWalkOverAFallenWing() {
        Land terraces =
                new Land() {
                    @Override
                    public int at(int x, int z) {
                        return Math.floorDiv(x + 3, 9) * 4 - 1;
                    }

                    @Override
                    public int above() {
                        return 100;
                    }
                };
        Thing wing = thing(FALLEN_WING);
        for (int seed = 0; seed < SEEDS; seed++) {
            Map<Pos, Integer> blocks = blocks(wing, seed, terraces);
            Map<Pos, Integer> tops = new HashMap<>();
            blocks.keySet().forEach(p -> tops.merge(new Pos(p.x, 0, p.z), p.y, Math::max));
            tops.forEach((p, y) -> {
                int next = tops.getOrDefault(new Pos(p.x + 1, 0, p.z), y);
                assertTrue(Math.abs(next - y) <= 1, "A step of " + (next - y));
            });
        }
    }

    @Test
    void blindEyesDoNotGlow() {
        for (int blind = 0; blind <= 1; blind++) {
            String json = WINGED.replace("'blind': 0.2", "'blind': " + blind);
            Set<Paint> paints = new HashSet<>();
            for (int cell : blocks(thing(json), 8, HILLS).values()) {
                if (Cells.role(cell) == Role.PAINT) {
                    paints.add(Paint.of(Cells.number(cell)));
                }
            }
            assertEquals(blind == 0, paints.contains(Paint.GLOW));
            assertEquals(blind == 1, paints.contains(Paint.BLIND));
        }
    }

    @Test
    void poolsDoNotRunOut() {
        Thing thing = thing("{'pool': {'size': {'min': 3, 'max': 9}, 'depth': 3}}");
        int pools = 0;
        for (int seed = 0; seed < SEEDS; seed++) {
            Map<Pos, Integer> blocks = blocks(thing, seed, HILLS);
            pools += blocks.isEmpty() ? 0 : 1;
            blocks.forEach((pos, cell) -> {
                if (Cells.role(cell) == Role.FLUID) {
                    for (Pos next : pos.beside()) {
                        Integer other = blocks.get(next);
                        boolean dry = other == null || Cells.role(other) == Role.AIR;
                        boolean ground = other == null && next.y <= HILLS.at(next.x, next.z);
                        assertTrue(next.y > pos.y || !dry || ground, "Open at " + next);
                    }
                }
            });
        }
        assertTrue(pools > SEEDS / 2, "Only " + pools);
    }

    @Test
    void aHollowTrunkHasAWayIn() {
        Thing thing = thing(TREES.get(3));
        for (int seed = 0; seed < SEEDS; seed++) {
            Map<Pos, Integer> blocks = blocks(thing, seed, HILLS);
            // A player is two blocks high.
            Set<Pos> seen = new HashSet<>(Set.of(new Pos(0, 0, 0)));
            Deque<Pos> open = new ArrayDeque<>(seen);
            boolean out = false;
            while (!open.isEmpty() && !out) {
                Pos pos = open.pop();
                out = Math.hypot(pos.x, pos.z) > 9;
                for (Pos next : pos.beside()) {
                    if (next.y == 0
                            && free(blocks, next)
                            && free(blocks, new Pos(next.x, 1, next.z))
                            && seen.add(next)) {
                        open.add(next);
                    }
                }
            }
            assertTrue(out, "No way in with seed " + seed);
        }
    }

    private static boolean free(Map<Pos, Integer> blocks, Pos pos) {
        Integer cell = blocks.get(pos);
        return cell == null || !Cells.role(cell).solid();
    }

    @Test
    void aSolidTrunkHasWoodInTheMiddle() {
        Thing tree = thing("{'trunk': {'width': 5, 'lean': 0, 'height': 8}}");
        Cells cells = Shapes.make(tree, 382, HILLS);
        assertEquals(Role.WOOD, cells.role(0, 1, 0));
    }

    @Test
    void stiltsCanHoldAShortTrunk() {
        Thing tree = thing("{'trunk': {'height': 1, 'lean': 0}, 'roots': {'shape': 'stilts'}}");
        assertEquals(Role.WOOD, Shapes.make(tree, 382, HILLS).role(0, 1, 0));
    }

    @Test
    void aTopBlockStillHasItsFoot() {
        Thing stump =
                thing(
                        "{'trunk': {'shape': 'stump', 'height': 1},"
                                + "'cover': {'instead': true, 'share': 1}}");
        int top = blocks(stump, 382, HILLS).get(new Pos(0, 0, 0));
        assertEquals(Role.TOP, Cells.role(top));
        assertTrue(Cells.foot(top));
    }

    @Test
    void aNarrowWallStaysCenteredAndIsNeverCutOverAHole() {
        Thing wall =
                thing(
                        "{'piece': {'key': {'#': 'minecraft:stone'},"
                                + "'layers': [['#','#','#','#','#']]}}");
        assertEquals(Role.PIECE, Shapes.make(wall, 382, HILLS).role(0, 0, 0));
        Land island =
                new Land() {
                    @Override
                    public int at(int x, int z) {
                        return Math.abs(x) + Math.abs(z) < 2 ? -1 : NONE;
                    }

                    @Override
                    public int above() {
                        return 20;
                    }
                };
        assertTrue(blocks(wall, 382, island).isEmpty());
    }

    @Test
    void whereThereIsNoRoomNothingGrows() {
        Land cave =
                new Land() {
                    @Override
                    public int at(int x, int z) {
                        return -1;
                    }

                    @Override
                    public int above() {
                        return 9;
                    }
                };
        for (String json : TREES) {
            for (int seed = 0; seed < SEEDS; seed++) {
                for (Pos pos : blocks(thing(json), seed, cave).keySet()) {
                    assertTrue(pos.y < 9, "In the ceiling: " + json);
                }
            }
        }
    }
}
