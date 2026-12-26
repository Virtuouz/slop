package io.github.virtuouz.slop.biomes.review;

import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;

/**
 * {@code /slop_biomes here}: the biome of the land, what the game had chosen without us, and the
 * file it comes from.
 */
public final class Here {
    private Here() {}

    public static List<String> lines(ServerLevel level, BlockPos pos) {
        Layer layer = Layer.of(level.getChunkSource().randomState().sampler());
        Holder<Biome> land = level.getBiome(pos);
        // Picked as the game picks the biome of a block, so that borders are where they are seen.
        BiomeManager.NoiseBiomeSource game =
                (x, y, z) -> {
                    int within = within(level, y);
                    return layer != null
                            ? layer.usual(x, within, z)
                            : level.getChunkSource()
                                    .getGenerator()
                                    .getBiomeSource()
                                    .getNoiseBiome(
                                            x,
                                            within,
                                            z,
                                            level.getChunkSource().randomState().sampler());
                };
        Holder<Biome> usual = level.getBiomeManager().withDifferentSource(game).getBiome(pos);
        Holder<Biome> map =
                layer == null
                        ? usual
                        : level.getBiomeManager()
                                .withDifferentSource((x, y, z) ->
                                        layer.at(
                                                x,
                                                within(level, y),
                                                z,
                                                game.getNoiseBiome(x, y, z)))
                                .getBiome(pos);
        List<String> lines = new ArrayList<>();
        lines.add(
                pos.toShortString()
                        + " in "
                        + level.dimension().location()
                        + ": "
                        + Survey.name(land));
        lines.add(origin(level, land));
        lines.add(
                usual.equals(land)
                        ? "The game had chosen it here too, without us."
                        : "Without us the game had chosen " + Survey.name(usual) + " here.");
        if (!map.equals(land)) {
            lines.add(
                    "The map of today has "
                            + Survey.name(map)
                            + " here: the land was made before a file or setting changed, or a"
                            + " command filled it.");
        }
        return lines;
    }

    private static int within(ServerLevel level, int quartY) {
        return Mth.clamp(
                quartY,
                QuartPos.fromBlock(level.getMinBuildHeight()),
                QuartPos.fromBlock(level.getMaxBuildHeight()) - 1);
    }

    private static String origin(ServerLevel level, Holder<Biome> biome) {
        return OwnBiome.of(biome.value())
                .map(own -> {
                    ResourceLocation id = own.id();
                    String path = SlopBiomes.MOD_ID + "/biome/" + id.getPath() + ".json";
                    String file = "data/" + id.getNamespace() + "/" + path;
                    String pack =
                            level.getServer()
                                    .getResourceManager()
                                    .getResource(
                                            ResourceLocation.fromNamespaceAndPath(
                                                    id.getNamespace(), path))
                                    .map(Resource::sourcePackId)
                                    .map(found -> " of the pack " + found)
                                    .orElse(", which is gone since the world started");
                    return "From " + file + pack + ".";
                })
                .orElseGet(() ->
                        "It is from no file of Slop Biomes, but from the game, a mod or a data"
                                + " pack.");
    }
}
