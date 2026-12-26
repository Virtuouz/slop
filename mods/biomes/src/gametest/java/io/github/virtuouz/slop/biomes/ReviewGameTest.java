package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.data.Location.Spot;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.review.BiomeList;
import io.github.virtuouz.slop.biomes.review.Here;
import io.github.virtuouz.slop.biomes.review.Nearest;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/** What {@code /slop_biomes} says about the biomes of a world. */
public final class ReviewGameTest implements FabricGameTest {
    private static final String WOOD = "slop_biomes_example:grey_wood";

    @GameTest(template = EMPTY_STRUCTURE)
    public void listSaysWhatIsUsedAndWhyNot(GameTestHelper helper) {
        List<String> lines = BiomeList.lines(helper.getLevel().getServer());
        // The world of the tests is flat.
        has(helper, lines, WOOD + ": not used");
        has(helper, lines, "flat or of one biome, takes no biomes from files");
        has(helper, lines, "slop_biomes_test:broken_field: not used, its file has a mistake");
        has(helper, lines, "slop_biomes_test:isles: not used, it has no location");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hereSaysWhatTheGameHadAndWhichFile(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        String usual = level.getBiome(pos).unwrapKey().orElseThrow().location().toString();
        List<String> before = Here.lines(level, pos);
        has(helper, before, ": " + usual);
        has(helper, before, "from no file of Slop Biomes");
        has(helper, before, "The game had chosen it here too");

        fill(helper, pos, WOOD);
        List<String> lines = Here.lines(level, pos);
        fill(helper, pos, usual);
        has(helper, lines, ": " + WOOD);
        has(
                helper,
                lines,
                "From data/slop_biomes_example/slop_biomes/biome/grey_wood.json of the pack");
        has(helper, lines, "Without us the game had chosen " + usual);
        has(helper, lines, "The map of today has " + usual);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
    public void nearestFindsALandByTheMap(GameTestHelper helper) {
        RegistryAccess access = helper.getLevel().registryAccess();
        for (String id : List.of(WOOD, "slop_biomes_example:grey_moor")) {
            Holder<Biome> biome = biome(access, id);
            Layer layer = overworld(access, biome);
            Spot spot = spot(biome);
            Nearest.Found found = Nearest.find(layer, biome, spot, 0, 0, 16_384, () -> true);
            helper.assertTrue(found != null, "No " + id);
            int x = QuartPos.fromBlock(found.x());
            int y = QuartPos.fromBlock(found.y());
            int z = QuartPos.fromBlock(found.z());
            helper.assertTrue(
                    layer.at(x, y, z, layer.usual(x, y, z)) == biome, id + " isn't there");
            double away = Math.hypot(found.x(), found.z());
            double from = spot.fromMiddle().min();
            // A rare one's middle keeps the distance of its file, and its border may be nearer.
            helper.assertTrue(from <= 0 || away > from - 500, id + " is at " + away);
            helper.assertTrue(
                    Nearest.find(layer, biome, spot, 0, 0, (int) away - 100, () -> true) == null,
                    id + " is found beyond the limit");
        }
        helper.succeed();
    }

    /** Where one stands is found without making the land. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theFloorOfAFlatWorldIsItsTop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        Integer floor = Nearest.floor(level, pos.getX() + 100_000, pos.getZ(), 320);
        helper.assertTrue(floor != null && floor < 0, "The floor is at " + floor);
        helper.succeed();
    }

    private static void fill(GameTestHelper helper, BlockPos pos, String biome) {
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        helper.getLevel()
                                .getServer()
                                .createCommandSourceStack()
                                .withSuppressedOutput(),
                        "fillbiome "
                                + (pos.getX() - 8)
                                + " "
                                + (pos.getY() - 4)
                                + " "
                                + (pos.getZ() - 8)
                                + " "
                                + (pos.getX() + 8)
                                + " "
                                + (pos.getY() + 4)
                                + " "
                                + (pos.getZ() + 8)
                                + " "
                                + biome);
    }

    private static void has(GameTestHelper helper, List<String> lines, String part) {
        helper.assertTrue(
                lines.stream().anyMatch(line -> line.contains(part)),
                "No \"" + part + "\" in " + lines);
    }

    private static Holder<Biome> biome(RegistryAccess access, String id) {
        return access.registryOrThrow(Registries.BIOME)
                .getHolderOrThrow(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(id)));
    }

    private static Spot spot(Holder<Biome> biome) {
        return OwnBiome.of(biome.value())
                .orElseThrow()
                .location()
                .dimensions()
                .get(Level.OVERWORLD.location().toString());
    }

    private static Layer overworld(RegistryAccess access, Holder<Biome> ours) {
        long seed = 380;
        return LayerMaker.make(
                access.registryOrThrow(Registries.BIOME),
                List.of(ours),
                new LayerMaker.Dimension(
                        Level.OVERWORLD,
                        MultiNoiseBiomeSource.createFromPreset(
                                access.registryOrThrow(
                                                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                                        .getHolderOrThrow(
                                                MultiNoiseBiomeSourceParameterLists.OVERWORLD)),
                        RandomState.create(
                                        access.registryOrThrow(Registries.NOISE_SETTINGS)
                                                .getOrThrow(NoiseGeneratorSettings.OVERWORLD),
                                        access.lookupOrThrow(Registries.NOISE),
                                        seed)
                                .sampler(),
                        seed,
                        1,
                        320),
                Settings.DEFAULTS);
    }
}
