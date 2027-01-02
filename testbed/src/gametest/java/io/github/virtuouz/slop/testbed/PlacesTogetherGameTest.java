package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.poi.world.PlanPiece;
import io.github.virtuouz.slop.poi.world.SavedPlace;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.Structure;

/** The same seed, chunk and house as the BossShots script. */
public final class PlacesTogetherGameTest implements FabricGameTest {
    private static final String TEST = "slop_places_test:";

    @GameTest(template = EMPTY_STRUCTURE, batch = "biome_places")
    public void oneHouseOnTwoKindsOfLand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // As slop_poi:surface, but without the places of the other mods.
        Structure surface =
                level.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE)
                        .getOrThrow(
                                ResourceKey.create(
                                        Registries.STRUCTURE,
                                        ResourceLocation.parse(TEST + "house")));
        // The recipe names rust directly and frost only by tag.
        FlatLevelSource rust = flat(level, TEST + "rust", Blocks.TERRACOTTA);
        FlatLevelSource frost = flat(level, TEST + "frost", Blocks.PACKED_ICE);
        FlatLevelSource plains = flat(level, "minecraft:plains", Blocks.GRASS_BLOCK);
        helper.assertTrue(start(level, surface, plains, 0).isEmpty(), "No house on plains");

        SavedPlace warm = house(helper, start(level, surface, rust, 0).orElseThrow());
        SavedPlace cold = house(helper, start(level, surface, frost, 0).orElseThrow());
        helper.assertTrue(warm.plan().seed() == cold.plan().seed(), "Different plan seeds");
        helper.assertTrue(warm.plan().volumes().equals(cold.plan().volumes()), "Different layouts");
        check(helper, warm, "timber", Blocks.COARSE_DIRT);
        check(helper, cold, "gloom", Blocks.SNOW_BLOCK);

        // Count starts, before planning and before the game draws any blocks.
        int kept = 0;
        int n = 256;
        for (int i = 0; i < n; i++) {
            helper.assertTrue(start(level, surface, rust, i).isPresent(), "Missing start " + i);
            if (start(level, surface, frost, i).isPresent()) {
                kept++;
            }
        }
        System.out.printf("Frost starts: %d of %d%n", kept, n);
        helper.assertTrue(
                Math.abs(kept - n * 0.8) <= 5 * Math.sqrt(n * 0.8 * 0.2),
                "Frost kept " + kept + " of " + n);
        helper.succeed();
    }

    private static FlatLevelSource flat(ServerLevel level, String id, Block top) {
        var biome =
                level.registryAccess()
                        .registryOrThrow(Registries.BIOME)
                        .getHolderOrThrow(
                                ResourceKey.create(Registries.BIOME, ResourceLocation.parse(id)));
        var settings = new FlatLevelGeneratorSettings(Optional.empty(), biome, List.of());
        return new FlatLevelSource(
                settings.withBiomeAndLayers(
                        List.of(new FlatLayerInfo(127, Blocks.STONE), new FlatLayerInfo(1, top)),
                        Optional.empty(),
                        biome));
    }

    private static Optional<Structure.GenerationStub> start(
            ServerLevel level, Structure surface, FlatLevelSource generator, int x) {
        return surface.findValidGenerationPoint(
                new Structure.GenerationContext(
                        level.registryAccess(),
                        generator,
                        generator.getBiomeSource(),
                        level.getChunkSource().randomState(),
                        level.getStructureManager(),
                        1L,
                        new ChunkPos(x, 0),
                        LevelHeightAccessor.create(-64, 384),
                        surface.biomes()::contains));
    }

    private static SavedPlace house(GameTestHelper helper, Structure.GenerationStub start) {
        helper.assertTrue(start.position().equals(new BlockPos(8, 64, 7)), "Camera off center");
        var pieces = start.getPiecesBuilder().build();
        helper.assertFalse(pieces.isEmpty(), "No house plan");
        return ((PlanPiece) pieces.pieces().getFirst()).saved();
    }

    private static void check(GameTestHelper helper, SavedPlace place, String style, Block top) {
        helper.assertTrue(place.plan().poi().equals(TEST + "house"), "Wrong place");
        helper.assertTrue(place.plan().theme().style().equals(TEST + style), "Expected " + style);
        helper.assertTrue(
                place.setting().orElseThrow().edge().orElseThrow().is(top), "Expected " + top);
    }
}
