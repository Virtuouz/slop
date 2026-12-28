package io.github.virtuouz.slop.poi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.HistoryTest;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import io.github.virtuouz.slop.poi.world.outside.Decay;
import io.github.virtuouz.slop.poi.world.outside.OutsideBuilder;
import io.github.virtuouz.slop.poi.world.outside.Setting;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WeatheringTest {
    @BeforeAll
    static void load() throws IOException {
        HistoryTest.load();
    }

    @Test
    void anOldPlaceStillGetsTheOldBuilder() throws IOException {
        Path old =
                Path.of(System.getProperty("slop.poi.examples"))
                        .resolveSibling("outside/saved149.json");
        SavedPlace place =
                SavedPlace.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(old)))
                        .getOrThrow();
        assertTrue(place.plan().damage().isEmpty());
        assertEquals(place.history().damage(), place.history().legacyDamage());
        assertTrue(Prepared.of(place).changes().isEmpty());
    }

    @Test
    void thePictureSeedLosesRoofAndGainsGrowthOrChar() {
        Map<String, Map<BlockPos, BlockState>> pictures = new HashMap<>();
        for (String history :
                List.of(
                        "review:whole",
                        "slop_poi:abandoned",
                        "slop_poi:burned",
                        "slop_poi:occupied")) {
            Recipe recipe = HistoryTest.house(history);
            Plan plan = HistoryTest.plan(recipe, 16, Damage.Climate.MILD);
            Prepared place =
                    Prepared.of(
                            new SavedPlace(
                                    BlockPos.ZERO,
                                    plan,
                                    recipe.styles().get(plan.theme().style()),
                                    recipe.histories().get(history)));
            Map<BlockPos, BlockState> picture = new HashMap<>();
            PoiWorld.BUILDER.build(place, new Drawing(-64, 63, picture));
            pictures.put(history, picture);
        }
        var whole = pictures.get("review:whole");
        var abandoned = pictures.get("slop_poi:abandoned");
        var burned = pictures.get("slop_poi:burned");
        var occupied = pictures.get("slop_poi:occupied");
        assertTrue(abandoned.values().stream().anyMatch(s -> s.is(Blocks.MOSS_BLOCK)));
        assertTrue(abandoned.values().stream().anyMatch(s -> s.is(Blocks.COBWEB)));
        assertTrue(burned.values().stream().anyMatch(s -> s.is(Blocks.BLACKSTONE)));
        assertTrue(occupied.values().stream().anyMatch(s -> s.is(Blocks.LANTERN)));
        assertTrue(whole.keySet().stream().anyMatch(p -> p.getY() > 5 && !burned.containsKey(p)));
    }

    @Test
    void clearedGroundIsSavedAndBuiltInEitherOrder() {
        Recipe recipe = HistoryTest.house("review:whole");
        Plan plan = HistoryTest.plan(recipe, 16, Damage.Climate.MILD);
        BlockState top = Blocks.COARSE_DIRT.defaultBlockState();
        Setting setting =
                new Setting(
                        recipe.poi().purpose(),
                        List.of(),
                        21,
                        21,
                        List.of(),
                        List.of(),
                        List.of(),
                        Optional.empty(),
                        Optional.of(top));
        SavedPlace place =
                new SavedPlace(
                        BlockPos.ZERO,
                        plan,
                        recipe.styles().get(plan.theme().style()),
                        recipe.histories().get(plan.theme().history()),
                        Optional.of(setting));
        var tag = SavedPlace.CODEC.encodeStart(NbtOps.INSTANCE, place).getOrThrow();
        SavedPlace loaded = SavedPlace.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(place.setting(), loaded.setting());
        Map<BlockPos, BlockState> whole = new HashMap<>();
        PoiWorld.BUILDER.build(Prepared.of(place), new Drawing(-64, 63, whole));
        Map<BlockPos, BlockState> parts = new HashMap<>();
        PoiWorld.BUILDER.build(Prepared.of(place), new Drawing(10, 63, parts));
        PoiWorld.BUILDER.build(Prepared.of(loaded), new Drawing(-64, 9, parts));
        assertEquals(whole, parts);
        assertTrue(whole.containsValue(top));
        SavedPlace old =
                new SavedPlace(
                        place.origin(),
                        plan,
                        place.style(),
                        place.history(),
                        Optional.of(setting.withEdge(Optional.empty())));
        var oldTag = SavedPlace.CODEC.encodeStart(NbtOps.INSTANCE, old).getOrThrow();
        var oldPlace = SavedPlace.CODEC.parse(NbtOps.INSTANCE, oldTag).getOrThrow();
        Map<BlockPos, BlockState> before = new HashMap<>();
        PoiWorld.BUILDER.build(Prepared.of(oldPlace), new Drawing(-64, 63, before));
        assertFalse(before.containsValue(top));
        whole.forEach((pos, state) -> {
            if (state == top) {
                assertEquals(0, pos.getY());
                assertTrue(plan.volumes().stream().noneMatch(v -> inside(v.box(), pos)));
                assertFalse(before.containsKey(pos));
            }
        });
        whole.values().removeIf(state -> state == top);
        assertEquals(before, whole);
    }

    private static boolean inside(Box box, BlockPos pos) {
        Pos from = box.from();
        return from.y() == 0
                && pos.getX() >= from.x()
                && pos.getX() < from.x() + box.width()
                && pos.getZ() >= from.z()
                && pos.getZ() < from.z() + box.length();
    }

    @Test
    void chunksMayBeReversedWithARestartInBetween() {
        for (String history : List.of("slop_poi:abandoned", "slop_poi:burned")) {
            Recipe recipe = HistoryTest.house(history);
            for (int seed = 0; seed < 24; seed++) {
                Plan plan = HistoryTest.plan(recipe, seed, Damage.Climate.values()[seed % 4]);
                SavedPlace place =
                        new SavedPlace(
                                BlockPos.ZERO,
                                plan,
                                recipe.styles().get(plan.theme().style()),
                                recipe.histories().get(history));
                var saved = SavedPlace.CODEC.encodeStart(NbtOps.INSTANCE, place).getOrThrow();
                Prepared first = Prepared.of(place);
                Prepared again =
                        Prepared.of(SavedPlace.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
                assertEquals(first.changes(), again.changes());
                assertFalse(first.changes().isEmpty());
                Map<BlockPos, BlockState> whole = new HashMap<>();
                PoiWorld.BUILDER.build(first, new Drawing(-64, 63, whole));
                Map<BlockPos, BlockState> parts = new HashMap<>();
                PoiWorld.BUILDER.build(first, new Drawing(10, 63, parts));
                PoiWorld.BUILDER.build(again, new Drawing(-64, 9, parts));
                assertEquals(whole, parts);
                checkSupport(whole, seed);
                checkHoles(plan, whole);
                if (plan.damage().orElseThrow().fire()) {
                    Pos source = plan.damage().orElseThrow().source();
                    BlockState floor =
                            whole.get(new BlockPos(source.x(), source.y() - 1, source.z()));
                    assertTrue(
                            floor.is(Blocks.BLACKSTONE) || floor.is(Blocks.BASALT), "seed " + seed);
                } else {
                    checkDecay(first, whole);
                }
            }
        }
    }

    private static void checkDecay(Prepared place, Map<BlockPos, BlockState> after) {
        Plan plan = place.saved().plan();
        Map<BlockPos, BlockState> before = new HashMap<>();
        PoiWorld.BUILDER.build(
                new Prepared(place.saved(), place.blocks(), Map.of()),
                new Drawing(-64, 63, before));
        int moss = 0;
        int plants = 0;
        int plaster = 0;
        int stone = 0;
        var path = OutsideBuilder.walked(place.saved());
        for (var entry : place.changes().entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            BlockState old = before.get(pos);
            if (state.isAir() || state.is(Blocks.COBBLESTONE_SLAB)) {
                continue;
            }
            if (state.is(Blocks.DARK_OAK_LOG)) {
                assertTrue(old.is(Blocks.DARK_OAK_STAIRS) || old.is(Blocks.DARK_OAK_PLANKS));
                Direction.Axis axis = state.getValue(RotatedPillarBlock.AXIS);
                assertFalse(axis.isVertical());
                assertTrue(after.containsKey(pos.relative(axis, -1)));
                assertTrue(after.containsKey(pos.relative(axis, 1)));
                continue;
            }
            if (state.is(Blocks.VINE) || state.is(Blocks.OAK_LEAVES)) {
                plants++;
                assertFalse(before.containsKey(pos));
                assertFalse(path.contains(pos.offset(place.saved().origin())));
                checkPlant(pos, state, after);
                continue;
            }
            // A wall stain cannot change a timber, the chimney, or even one roof tile.
            assertTrue(plan.volumes().stream().anyMatch(v -> onWall(v.box(), pos)), pos::toString);
            boolean infill =
                    old.is(Blocks.WHITE_TERRACOTTA)
                            || old.is(Blocks.PACKED_MUD)
                            || old.is(Blocks.MUD_BRICKS);
            assertTrue(
                    infill
                            || old.is(Blocks.COBBLESTONE)
                            || old.is(Blocks.MOSSY_COBBLESTONE)
                            || old.is(Blocks.ANDESITE),
                    old::toString);
            switch (plan.damage().orElseThrow().climate()) {
                case COLD -> assertTrue(state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.ANDESITE));
                case DESERT ->
                        assertTrue(state.is(Blocks.SANDSTONE) || state.is(Blocks.CUT_SANDSTONE));
                case NETHER ->
                        assertTrue(state.is(Blocks.NETHER_WART_BLOCK) || state.is(Blocks.BASALT));
                case MILD -> {
                    if (infill) {
                        assertTrue(state.is(Blocks.COARSE_DIRT) || state.is(Blocks.COBBLESTONE));
                        plaster++;
                    } else if (state.is(Blocks.MOSS_BLOCK)) {
                        moss++;
                    } else {
                        assertTrue(state.is(Blocks.MOSSY_COBBLESTONE));
                        stone++;
                    }
                }
            }
        }
        assertTrue(moss <= 4);
        if (plan.damage().orElseThrow().climate() != Damage.Climate.MILD) {
            assertEquals(0, plants);
        }
        if (plan.seed() == 16) {
            assertTrue(plaster > 0 && stone > moss);
            assertTrue(after.values().stream().anyMatch(s -> s.is(Blocks.VINE)));
            assertTrue(after.values().stream().anyMatch(s -> s.is(Blocks.OAK_LEAVES)));
        }
    }

    private static boolean onWall(Box box, BlockPos pos) {
        int x = pos.getX() - box.from().x();
        int y = pos.getY() - box.from().y();
        int z = pos.getZ() - box.from().z();
        return y > 0
                && y < box.height() - 1
                && x >= 0
                && x < box.width()
                && z >= 0
                && z < box.length()
                && (x == 0 || x == box.width() - 1 || z == 0 || z == box.length() - 1);
    }

    private static void checkPlant(
            BlockPos pos, BlockState state, Map<BlockPos, BlockState> after) {
        if (state.is(Blocks.OAK_LEAVES)) {
            assertTrue(state.getValue(LeavesBlock.PERSISTENT));
            assertTrue(
                    state.equals(after.get(pos.above())) || state.equals(after.get(pos.below())));
        }
        boolean attached = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.is(Blocks.VINE) && !state.getValue(VineBlock.getPropertyForFace(side))) {
                continue;
            }
            BlockPos back = pos.relative(side);
            BlockState wall = after.get(back);
            attached |= wall != null && wall.isSolidRender(EmptyBlockGetter.INSTANCE, back);
        }
        assertTrue(attached, pos::toString);
    }

    @Test
    void stoneIsMossiestUnderTheLeakAndAtTheFoot() {
        Theme theme = new Theme("review:timber", "slop_poi:abandoned");
        Recipe recipe = HistoryTest.house(theme.history());
        Volume hall = new Volume("hall", new Box(new Pos(0, 0, 0), 41, 12, 9));
        Damage leak = new Damage(new Pos(20, 11, 1), Damage.Climate.MILD, false, 5, List.of());
        Plan plan =
                new Plan(
                        recipe.id(),
                        theme,
                        16,
                        RoomMap.EMPTY,
                        List.of(hall),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        Optional.of(leak));
        SavedPlace saved =
                new SavedPlace(
                        BlockPos.ZERO,
                        plan,
                        recipe.styles().get(theme.style()),
                        recipe.histories().get(theme.history()));
        Map<BlockPos, BlockState> wall = new HashMap<>();
        for (int x = 1; x < 40; x++) {
            for (int y = 1; y <= 10; y++) {
                wall.put(new BlockPos(x, y, 0), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        Map<BlockPos, BlockState> changes = new HashMap<>();
        Decay.draw(new Prepared(saved, Map.of(), Map.of()), wall, changes, Set.of());
        int foot = 0;
        int high = 0;
        int near = 0;
        int far = 0;
        for (var entry : changes.entrySet()) {
            if (!entry.getValue().is(Blocks.MOSSY_STONE_BRICKS)) {
                continue;
            }
            BlockPos pos = entry.getKey();
            if (pos.getY() <= 2) {
                foot++;
            }
            if (pos.getY() >= 9) {
                high++;
            }
            if (Math.abs(pos.getX() - 20) <= 3) {
                near++;
            }
            if (Math.abs(pos.getX() - 6) <= 3) {
                far++;
            }
        }
        assertTrue(foot > high, foot + " at the foot, " + high + " high up");
        assertTrue(near > far, near + " near the leak, " + far + " far away");
    }

    @Test
    void aRafterNeedsBothEndsAndAtLeastTwoMissingTiles() {
        Recipe recipe = HistoryTest.house("slop_poi:abandoned");
        Plan plan = HistoryTest.plan(recipe, 16, Damage.Climate.MILD);
        Prepared place =
                Prepared.of(
                        new SavedPlace(
                                BlockPos.ZERO,
                                plan,
                                recipe.styles().get(plan.theme().style()),
                                recipe.histories().get(plan.theme().history())));
        BlockPos start = new BlockPos(5, 12, 6);
        Map<BlockPos, BlockState> roof = new HashMap<>();
        for (int i = -1; i <= 3; i++) {
            roof.put(start.east(i), Blocks.DARK_OAK_STAIRS.defaultBlockState());
        }
        for (int length : List.of(1, 3, 4)) {
            Map<BlockPos, BlockState> changes = new HashMap<>();
            for (int i = 0; i < length; i++) {
                changes.put(start.east(i), Blocks.AIR.defaultBlockState());
            }
            Decay.draw(place, roof, changes, Set.copyOf(changes.keySet()));
            for (int i = 0; i < length; i++) {
                BlockState tile = changes.get(start.east(i));
                if (length == 3) {
                    assertTrue(tile.is(Blocks.DARK_OAK_LOG));
                    assertEquals(Direction.Axis.X, tile.getValue(RotatedPillarBlock.AXIS));
                } else {
                    assertTrue(tile.isAir());
                }
            }
        }
    }

    private static void checkHoles(Plan plan, Map<BlockPos, BlockState> blocks) {
        plan.openings().stream()
                .filter(o -> o.kind().equals("breach"))
                .forEach(o -> {
                    Pos hole = o.box().from();
                    assertTrue(
                            blocks.keySet().stream()
                                    .noneMatch(pos ->
                                            pos.getX() == hole.x()
                                                    && pos.getZ() == hole.z()
                                                    && pos.getY() >= hole.y()));
                });
    }

    private static void checkSupport(Map<BlockPos, BlockState> blocks, int seed) {
        Set<BlockPos> left = new HashSet<>(blocks.keySet());
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos pos : blocks.keySet()) {
            if (pos.getY() <= 0) {
                queue.add(pos);
                left.remove(pos);
            }
        }
        while (!queue.isEmpty()) {
            BlockPos pos = queue.remove();
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (left.remove(next)) {
                    queue.add(next);
                }
            }
        }
        assertTrue(left.isEmpty(), () -> "seed " + seed + " leaves " + left);
    }

    private record Drawing(int minX, int maxX, Map<BlockPos, BlockState> blocks) implements Canvas {
        @Override
        public int minZ() {
            return -64;
        }

        @Override
        public int maxZ() {
            return 63;
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            if (x >= minX && x <= maxX) {
                BlockPos pos = new BlockPos(x, y, z);
                if (state.isAir()) {
                    blocks.remove(pos);
                } else {
                    blocks.put(pos, state);
                }
            }
        }

        @Override
        public void chest(int x, int y, int z, Direction facing, String lootTable) {
            set(x, y, z, Blocks.CHEST.defaultBlockState());
        }

        @Override
        public void mob(int x, int y, int z, Direction facing, String type) {}
    }
}
