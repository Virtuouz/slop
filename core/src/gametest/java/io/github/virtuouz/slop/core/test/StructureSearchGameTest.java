package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.world.StructureSearch;
import io.github.virtuouz.slop.core.api.world.StructureSearch.Place;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** In the Nether of the test server, which is a real one. */
public final class StructureSearchGameTest implements FabricGameTest {
    private static final String MOD = "slop_core_test";
    private static final int WAIT = 100000;
    // Each test has its own corner, as they write to the chunks.
    private static final BlockPos FIRST = new BlockPos(100, 64, -300);
    private static final BlockPos SECOND = new BlockPos(20000, 64, 20000);
    private static final BlockPos THIRD = new BlockPos(-20000, 64, 20000);

    private static ServerLevel nether(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(Level.NETHER);
    }

    /** Fortresses and bastions, which share their spots. */
    private static StructureSearch search(ServerLevel nether, BlockPos from, int blocks) {
        return StructureSearch.near(nether, from, blocks)
                .only(structure ->
                        structure
                                .unwrapKey()
                                .map(key -> key.location().getPath())
                                .filter(path ->
                                        path.equals("fortress") || path.equals("bastion_remnant"))
                                .isPresent());
    }

    private static void ask(
            GameTestHelper helper,
            StructureSearch search,
            Object key,
            Consumer<Optional<Place>> found) {
        helper.assertTrue(
                search.start(
                        MOD,
                        key,
                        () -> true,
                        place -> found.accept(place),
                        () -> found.accept(null)),
                "Can't begin");
    }

    private static StructureStart start(ServerLevel level, Structure structure, ChunkPos chunk) {
        StructureStart start =
                level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS)
                        .getStartForStructure(structure);
        return start != null && start.isValid() ? start : null;
    }

    /** The nearest is one that the world generator really makes, and none is nearer. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = WAIT)
    public void findsTheNearestThereIs(GameTestHelper helper) {
        ServerLevel nether = nether(helper);
        List<Place> found = new ArrayList<>();
        ask(
                helper,
                search(nether, FIRST, 3000),
                "nearest",
                place -> {
                    found.add(place.orElseThrow());
                    ask(
                            helper,
                            search(nether, FIRST, 3000)
                                    .except(LongSet.of(place.orElseThrow().chunk().toLong())),
                            "nearest",
                            next -> found.add(next.orElseThrow()));
                });
        helper.succeedWhen(() -> {
            helper.assertTrue(found.size() == 2, "No answer yet");
            var structures = nether.registryAccess().registryOrThrow(Registries.STRUCTURE);
            for (Place place : found) {
                helper.assertTrue(
                        start(nether, structures.get(place.structure()), place.chunk()) != null,
                        "Nothing at " + place);
            }
            var set =
                    nether.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).stream()
                            .filter(each ->
                                    each.structures().stream()
                                            .anyMatch(entry ->
                                                    entry.structure()
                                                            .is(found.getFirst().structure())))
                            .findFirst()
                            .orElseThrow();
            var placement = (RandomSpreadStructurePlacement) set.placement();
            double nearest = distance(found.get(0));
            double next = distance(found.get(1));
            helper.assertTrue(nearest < next, "In the wrong order: " + found);
            int spacing = placement.spacing();
            int around = (int) Math.sqrt(next) / 16 / spacing + 2;
            ChunkPos middle = new ChunkPos(FIRST);
            for (int x = -around; x <= around; x++) {
                for (int z = -around; z <= around; z++) {
                    ChunkPos spot =
                            placement.getPotentialStructureChunk(
                                    nether.getSeed(),
                                    middle.x + x * spacing,
                                    middle.z + z * spacing);
                    double away = spot.getMiddleBlockPosition(64).distSqr(FIRST);
                    if (away < next && away != nearest) {
                        for (var entry : set.structures()) {
                            helper.assertTrue(
                                    start(nether, entry.structure().value(), spot) == null,
                                    "Missed one at " + spot);
                        }
                    }
                }
            }
        });
    }

    private static double distance(Place place) {
        return place.chunk().getMiddleBlockPosition(64).distSqr(FIRST);
    }

    /** What a saved chunk says goes before what the generator would do. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = WAIT)
    public void believesSavedChunks(GameTestHelper helper) {
        ServerLevel nether = nether(helper);
        List<Place> found = new ArrayList<>();
        ask(
                helper,
                search(nether, SECOND, 3000),
                "saved",
                place -> {
                    ChunkPos chunk = place.orElseThrow().chunk();
                    found.add(place.orElseThrow());
                    var full = nether.getChunk(chunk.x, chunk.z);
                    full.setAllStarts(Map.of());
                    full.setUnsaved(true);
                    nether.getChunkSource().save(true);
                    ask(
                            helper,
                            search(nether, SECOND, 3000),
                            "saved",
                            next -> found.add(next.orElseThrow()));
                });
        helper.succeedWhen(() -> {
            helper.assertTrue(found.size() == 2, "No answer yet");
            helper.assertTrue(
                    !found.get(0).chunk().equals(found.get(1).chunk()),
                    "Still finds what is no longer there");
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = WAIT)
    public void saysWhenThereIsNothing(GameTestHelper helper) {
        ServerLevel nether = nether(helper);
        List<Optional<Place>> answers = new ArrayList<>();
        ask(helper, search(nether, FIRST, 1), "near", answers::add);
        // Those of the Overworld don't exist here, so there is nothing to look for.
        TagKey<Structure> villages =
                TagKey.create(Registries.STRUCTURE, ResourceLocation.parse("village"));
        ask(
                helper,
                StructureSearch.near(nether, FIRST, 3000).only(each -> each.is(villages)),
                "villages",
                answers::add);
        helper.succeedWhen(() ->
                helper.assertTrue(
                        answers.equals(List.of(Optional.empty(), Optional.empty())),
                        "Answers " + answers));
    }

    /** Who is gone gets no answer, and of two questions the later one counts. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = WAIT)
    public void answersOnlyWhoStillWaits(GameTestHelper helper) {
        ServerLevel nether = nether(helper);
        List<String> answers = new ArrayList<>();
        AtomicBoolean waits = new AtomicBoolean(true);
        search(nether, THIRD, 3000)
                .start(
                        MOD,
                        "gone",
                        waits::get,
                        place -> answers.add("gone"),
                        () -> answers.add("failed"));
        waits.set(false);
        ask(helper, search(nether, THIRD, 3000), "twice", place -> answers.add("first"));
        ask(helper, search(nether, THIRD, 3000), "twice", place -> answers.add("second"));
        helper.succeedWhen(() -> {
            helper.assertTrue(!answers.isEmpty(), "No answer yet");
            helper.assertTrue(answers.equals(List.of("second")), "Answers " + answers);
        });
    }
}
