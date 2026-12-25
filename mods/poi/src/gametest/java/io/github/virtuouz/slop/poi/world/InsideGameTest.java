package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.core.api.poi.BossSlots;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.PoiRegistries;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The furniture as it is built in the game, the loot tables and the boss slots. */
public final class InsideGameTest implements FabricGameTest {
    private static final List<String> TABLES =
            List.of(
                    "pantry",
                    "storeroom",
                    "armory",
                    "barracks",
                    "bedroom",
                    "study",
                    "chapel",
                    "prison",
                    "crypt",
                    "valuables",
                    "hoard");

    @GameTest(template = EMPTY_STRUCTURE)
    public void theModsLootTablesGiveSomething(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                        .create(LootContextParamSets.CHEST);
        for (String name : TABLES) {
            var table =
                    level.getServer()
                            .reloadableRegistries()
                            .getLootTable(
                                    ResourceKey.create(
                                            Registries.LOOT_TABLE,
                                            ResourceLocation.fromNamespaceAndPath(
                                                    SlopPoi.MOD_ID, "chests/" + name)));
            helper.assertTrue(!table.getRandomItems(params, 1).isEmpty(), name + " gives nothing");
        }
        helper.succeed();
    }

    /** Every variant of every piece, turned every way: no block may fall or break off. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiPieces")
    public void everyPieceStaysWhereItIsBuilt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<String, Piece> pieces = PoiRegistries.pieces(level.getServer(), new ArrayList<>());
        helper.assertTrue(pieces.size() > 40, "Only " + pieces.size() + " pieces");
        BlockPos corner = helper.absolutePos(new BlockPos(0, 2, 0));
        List<String> broken = new ArrayList<>();
        Canvas canvas = new LevelCanvas(level, corner);
        Prepared plain = Prepared.of(saved(corner, List.of(), List.of()));
        pieces.forEach((id, piece) -> {
            for (Piece.Variant variant : piece.variants()) {
                for (int turn = 0; turn < 4; turn++) {
                    check(level, corner, canvas, plain, id, piece, variant, turn, broken);
                }
            }
        });
        helper.assertTrue(broken.isEmpty(), broken.size() + " fall, such as " + broken);
        helper.succeed();
    }

    private static void check(
            ServerLevel level,
            BlockPos corner,
            Canvas canvas,
            Prepared place,
            String id,
            Piece piece,
            Piece.Variant variant,
            int turn,
            List<String> broken) {
        // A floor, a ceiling and the walls the piece was built against.
        for (BlockPos pos : BlockPos.betweenClosed(-1, -1, -1, 7, variant.height(), 7)) {
            boolean shell =
                    pos.getY() < 0
                            || pos.getY() == variant.height()
                            || wall(piece.at(), turn, variant, pos);
            level.setBlock(
                    corner.offset(pos),
                    shell ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(),
                    2 | 16);
        }
        List<Marker> markers = new ArrayList<>();
        for (Piece.Cell cell : variant.turns().get(turn)) {
            if (cell.kind() != Marker.Kind.LOOT) {
                markers.add(
                        new Marker(
                                cell.kind(),
                                cell.id(),
                                new Pos(cell.x(), cell.y(), cell.z()),
                                cell.facing(),
                                0));
            }
        }
        markers.forEach(marker -> Furnishing.draw(place, canvas, marker));
        for (Marker marker : markers) {
            BlockPos pos = corner.offset(marker.pos().x(), marker.pos().y(), marker.pos().z());
            BlockState state = level.getBlockState(pos);
            BlockState shaped =
                    net.minecraft.world.level.block.Block.updateFromNeighbourShapes(
                            state, level, pos);
            if (state.isAir() || shaped.isAir() || !state.canSurvive(level, pos)) {
                broken.add(id + " turn " + turn + " " + marker.id());
            }
        }
    }

    private static boolean wall(Piece.At at, int turn, Piece.Variant variant, BlockPos pos) {
        boolean north = turn == 0 && pos.getZ() < 0;
        boolean east = turn == 1 && pos.getX() >= variant.width(turn);
        boolean south = turn == 2 && pos.getZ() >= variant.length(turn);
        boolean west = turn == 3 && pos.getX() < 0;
        boolean back = north || east || south || west;
        return switch (at) {
            case WALL -> back;
            // The other wall of a corner is the one before it.
            case CORNER ->
                    back
                            || turn == 0 && pos.getX() < 0
                            || turn == 1 && pos.getZ() < 0
                            || turn == 2 && pos.getX() >= variant.width(turn)
                            || turn == 3 && pos.getZ() >= variant.length(turn);
            default -> false;
        };
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStyleSwapsTheMaterials(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        Style style =
                new Style(
                        Map.of(
                                "wood", List.of(new Weighted("minecraft:dark_oak_planks", 1)),
                                "cloth", List.of(new Weighted("minecraft:black_wool", 1)),
                                "stone",
                                        List.of(
                                                new Weighted(
                                                        "minecraft:polished_blackstone_bricks", 1)),
                                "light", List.of(new Weighted("minecraft:soul_lantern", 1))),
                        List.of(),
                        List.of(),
                        Optional.empty());
        Prepared place = Prepared.of(saved(at, List.of(), List.of(), style));
        Map<String, String> swapped =
                Map.of(
                        "minecraft:oak_stairs[facing=east]",
                                "Block{minecraft:dark_oak_stairs}[facing=east",
                        "minecraft:red_carpet", "Block{minecraft:black_carpet}",
                        "minecraft:red_bed[part=head]", "Block{minecraft:black_bed}",
                        "minecraft:stone_brick_wall",
                                "Block{minecraft:polished_blackstone_brick_wall}",
                        "minecraft:chiseled_stone_bricks", "Block{minecraft:chiseled_stone_bricks}",
                        "minecraft:lantern", "Block{minecraft:soul_lantern}",
                        "minecraft:bone_block", "Block{minecraft:bone_block}");
        level.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
        swapped.forEach((from, to) -> {
            Furnishing.draw(
                    place,
                    new LevelCanvas(level, at),
                    new Marker(Marker.Kind.FURNITURE, from, new Pos(0, 0, 0), Facing.NORTH, 0));
            String got = level.getBlockState(at).toString();
            helper.assertTrue(got.startsWith(to), from + " became " + got);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
        });
        helper.succeed();
    }

    // Boss slots. Each test has its own id and calls the ticker with a time of its own.

    /** Answers in turn what it is told to, then the last again. Null is thrown. */
    private static AtomicInteger provide(String name, BossSlots.Answer... answers) {
        AtomicInteger asked = new AtomicInteger();
        BossSlots.register(
                ResourceLocation.fromNamespaceAndPath("slop_poi_test", name),
                slot -> {
                    int call = asked.getAndIncrement();
                    BossSlots.Answer answer = answers[Math.min(call, answers.length - 1)];
                    if (answer == null) {
                        throw new IllegalStateException("A provider that fails on purpose");
                    }
                    return answer;
                });
        return asked;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiBoss1")
    public void aBossComesOnceAndNotAfterARestart(GameTestHelper helper) {
        AtomicInteger asked = provide("once", BossSlots.Answer.FILLED);
        Slot slot = Slot.make(helper, "once");
        // Two players in the same tick, and again later.
        slot.tick(0);
        slot.tick(0);
        slot.tick(100_000);
        helper.assertTrue(asked.get() == 1, "Asked " + asked.get() + " times");
        helper.assertTrue(slot.guards() == 0, "Guards beside the boss");
        // What a restart reads was written as soon as the boss was there.
        Path file =
                helper.getLevel()
                        .getServer()
                        .getWorldPath(LevelResource.ROOT)
                        .resolve("data/slop_poi_slots.dat");
        try {
            SlotMemory read =
                    SlotMemory.load(
                            NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap())
                                    .getCompound("data"),
                            helper.getLevel().registryAccess());
            helper.assertTrue(read.taken(slot.pos.asLong()), "The slot is not saved as taken");
        } catch (IOException e) {
            helper.fail("Can't read " + file + ": " + e);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiBoss2")
    public void aClosedSlotIsGuardedOnceAndFilledLater(GameTestHelper helper) {
        AtomicInteger asked =
                provide(
                        "later",
                        BossSlots.Answer.NOT_NOW,
                        BossSlots.Answer.NOT_NOW,
                        BossSlots.Answer.FILLED);
        Slot slot = Slot.make(helper, "later");
        slot.tick(0);
        helper.assertTrue(slot.guards() == 3, slot.guards() + " guards");
        slot.tick(20);
        helper.assertTrue(asked.get() == 1, "Asked again at once");
        slot.tick(1_000);
        slot.tick(2_000);
        slot.tick(3_000);
        helper.assertTrue(asked.get() == 3, "Asked " + asked.get() + " times");
        helper.assertTrue(slot.guards() == 3, "Guards came again: " + slot.guards());
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiBoss5")
    public void aClosedSlotIsNotWrittenAgainAndAgain(GameTestHelper helper) {
        BossSlots.Answer[] answers = new BossSlots.Answer[21];
        Arrays.fill(answers, BossSlots.Answer.NOT_NOW);
        answers[20] = BossSlots.Answer.FILLED;
        AtomicInteger asked = provide("closed", answers);
        Slot slot = Slot.make(helper, "closed");
        SlotMemory memory = SlotMemory.of(slot.level);
        int before = memory.writes;
        for (int i = 0; i < 20; i++) {
            slot.tick(i * 1_000L);
        }
        helper.assertTrue(asked.get() == 20, "Asked " + asked.get() + " times");
        helper.assertTrue(
                memory.writes == before, "Written " + (memory.writes - before) + " times");
        slot.tick(20_000);
        helper.assertTrue(memory.writes == before + 1, "Not written once it was filled");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiBoss3")
    public void aFailingProviderIsGivenUp(GameTestHelper helper) {
        AtomicInteger asked = provide("broken", (BossSlots.Answer) null);
        Slot slot = Slot.make(helper, "broken");
        for (long now = 0; now < 1_000_000; now += 100) {
            slot.tick(now);
        }
        helper.assertTrue(asked.get() == 5, "Asked " + asked.get() + " times");
        helper.assertTrue(slot.guards() == 3, slot.guards() + " guards");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiBoss4")
    public void withoutAProviderGuardsStandThere(GameTestHelper helper) {
        Slot slot = Slot.make(helper, "nobody");
        slot.tick(0);
        slot.tick(100_000);
        helper.assertTrue(slot.guards() == 3, slot.guards() + " guards");
        helper.succeed();
    }

    private record Slot(ServerLevel level, SavedPlace place, Marker marker, BlockPos pos) {
        static Slot make(GameTestHelper helper, String name) {
            ServerLevel level = helper.getLevel();
            BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
            for (BlockPos pos : BlockPos.betweenClosed(0, -1, 0, 4, 2, 4)) {
                level.setBlock(
                        origin.offset(pos),
                        pos.getY() < 0
                                ? Blocks.STONE.defaultBlockState()
                                : Blocks.AIR.defaultBlockState(),
                        3);
            }
            Marker marker =
                    new Marker(
                            Marker.Kind.BOSS,
                            "slop_poi_test:" + name,
                            new Pos(2, 0, 2),
                            Facing.NORTH,
                            0);
            SavedPlace place =
                    saved(
                            origin,
                            List.of(new Room(0, new Box(new Pos(0, 0, 0), 5, 3, 5), 0, List.of())),
                            List.of(marker));
            return new Slot(level, place, marker, origin.offset(2, 0, 2));
        }

        void tick(long now) {
            BossSlotTicker.slot(level, place, marker, pos, now);
        }

        int guards() {
            return level.getEntities(EntityType.ZOMBIE, new AABB(pos).inflate(3), Zombie::isAlive)
                    .size();
        }
    }

    private static SavedPlace saved(BlockPos origin, List<Room> rooms, List<Marker> markers) {
        return saved(
                origin,
                rooms,
                markers,
                new Style(Map.of(), List.of(), List.of(), Optional.empty()));
    }

    private static SavedPlace saved(
            BlockPos origin, List<Room> rooms, List<Marker> markers, Style style) {
        Plan plan =
                new Plan(
                        "slop_poi_test:watchtower",
                        new Theme("slop_poi_test:stone", "slop_poi_test:abandoned"),
                        1,
                        RoomMap.EMPTY,
                        List.of(),
                        rooms,
                        List.of(),
                        List.of(),
                        List.of(),
                        markers);
        return new SavedPlace(
                origin,
                plan,
                style,
                new History(0, List.of(new Weighted("minecraft:zombie", 1)), List.of(), 1));
    }

    private record LevelCanvas(ServerLevel level, BlockPos origin) implements Canvas {
        @Override
        public int minX() {
            return -16;
        }

        @Override
        public int maxX() {
            return 16;
        }

        @Override
        public int minZ() {
            return -16;
        }

        @Override
        public int maxZ() {
            return 16;
        }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            level.setBlock(origin.offset(x, y, z), state, 2 | 16);
        }

        @Override
        public void chest(
                int x, int y, int z, net.minecraft.core.Direction facing, String lootTable) {}

        @Override
        public void mob(int x, int y, int z, net.minecraft.core.Direction facing, String type) {}
    }
}
