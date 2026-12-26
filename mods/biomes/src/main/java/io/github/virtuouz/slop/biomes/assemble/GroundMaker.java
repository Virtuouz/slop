package io.github.virtuouz.slop.biomes.assemble;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.biomes.data.Ground;
import io.github.virtuouz.slop.biomes.data.Ground.Face;
import io.github.virtuouz.slop.biomes.world.GroundBlocks;
import io.github.virtuouz.slop.biomes.world.Support;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import org.jetbrains.annotations.Nullable;

/**
 * Looks up the blocks of a ground. What can't be ground is left out and reported, and so is what
 * can be but will surprise the player.
 */
final class GroundMaker {
    /** More of a land than this shouldn't hurt who walks on it. */
    private static final double HARMFUL = 0.15;

    private final Consumer<String> hints;
    private final Biome biome;

    GroundMaker(Consumer<String> hints, Biome biome) {
        this.hints = hint -> hints.accept("ground." + hint);
        this.biome = biome;
    }

    GroundBlocks make(Ground ground) {
        Map<Integer, GroundBlocks> above = new TreeMap<>();
        // Each has what the ones below it say, too.
        Ground whole = ground;
        for (Map.Entry<Integer, Ground> tier : new TreeMap<>(ground.above()).entrySet()) {
            whole = tier.getValue().over(whole);
            String where = "above." + tier.getKey() + ".";
            // Only once what it has from below is known to be reported there.
            make(tier.getValue(), where, Map.of());
            above.put(tier.getKey(), make(whole, null, Map.of()));
        }
        return make(ground, "", above);
    }

    /**
     * @param where the fields' place in the file, null to report nothing
     */
    private GroundBlocks make(
            Ground ground, @Nullable String where, Map<Integer, GroundBlocks> above) {
        Consumer<String> report = where == null ? hint -> {} : hint -> hints.accept(where + hint);
        BlockState top =
                ground.top().flatMap(name -> solid("top", name, true, report)).orElse(null);
        GroundBlocks.Layers rock = layers("rock", ground.rock(), false, report);
        Map<Face, List<GroundBlocks.Patch>> patches = patches(ground, report);
        harm(top, patches.getOrDefault(Face.TOP, List.of()), report);
        ores(ground, report);
        return new GroundBlocks(
                top,
                layers("below", ground.below(), false, report),
                rock,
                layers("underside", ground.underside(), false, report),
                layers("cliff", ground.cliff(), true, report),
                layers("under_water", ground.underWater(), false, report),
                layers("shore", ground.shore(), true, report),
                patches,
                above);
    }

    private static @Nullable GroundBlocks.Layers layers(
            String field, Optional<Ground.Layers> layers, boolean open, Consumer<String> report) {
        List<BlockState> blocks = new ArrayList<>();
        for (Ground.Layers.Layer layer : layers.map(Ground.Layers::list).orElse(List.of())) {
            solid(field, layer.block(), open, report)
                    .ifPresent(block -> {
                        for (int i = 0; i < layer.thickness(); i++) {
                            blocks.add(block);
                        }
                    });
        }
        return blocks.isEmpty() ? null : new GroundBlocks.Layers(blocks);
    }

    private static Map<Face, List<GroundBlocks.Patch>> patches(
            Ground ground, Consumer<String> report) {
        Map<Face, List<GroundBlocks.Patch>> patches = new EnumMap<>(Face.class);
        ground.patches()
                .orElse(Map.of())
                .forEach((name, patch) -> {
                    BlockState block = block("patches", name, report).orElse(null);
                    if (block == null) {
                        return;
                    }
                    boolean fluid = block.getBlock() instanceof LiquidBlock;
                    if (!fluid
                            && !block.is(Blocks.POWDER_SNOW)
                            && !fine(
                                    "patches",
                                    name,
                                    block,
                                    patch.on().contains(Face.TOP)
                                            || patch.on().contains(Face.CLIFF),
                                    report)) {
                        return;
                    }
                    if (fluid && !patch.on().equals(List.of(Face.TOP))) {
                        report.accept("patches: " + name + " can only be on top");
                        return;
                    }
                    for (Face face : patch.on()) {
                        patches.computeIfAbsent(face, f -> new ArrayList<>())
                                .add(
                                        new GroundBlocks.Patch(
                                                block,
                                                patch.share(),
                                                patch.size(),
                                                patch.shape() == Ground.Shape.VEINS,
                                                patch.edge() == Ground.Edge.FRAYED,
                                                patch.depth()));
                    }
                });
        return patches;
    }

    private static Optional<BlockState> solid(
            String field, String name, boolean open, Consumer<String> report) {
        return block(field, name, report)
                .filter(block -> {
                    if (block.getBlock() instanceof LiquidBlock || block.is(Blocks.POWDER_SNOW)) {
                        report.accept(field + ": " + name + " can only be a patch");
                        return false;
                    }
                    return fine(field, name, block, open, report);
                });
    }

    /**
     * @param open whether there is air over it
     */
    private static boolean fine(
            String field, String name, BlockState block, boolean open, Consumer<String> report) {
        boolean whole =
                Stream.of(Direction.values())
                        .allMatch(side ->
                                block.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, side));
        if (!whole || block.hasBlockEntity()) {
            report.accept(field + ": " + name + " can't be ground, it isn't a plain, full block");
            return false;
        }
        if (!open && Support.lives(block)) {
            report.accept(field + ": " + name + " only lives with air above it");
            return false;
        }
        return true;
    }

    private static Optional<BlockState> block(String field, String name, Consumer<String> report) {
        try {
            return Optional.of(
                    BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), name, false)
                            .blockState());
        } catch (CommandSyntaxException e) {
            report.accept(field + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    private static void harm(
            @Nullable BlockState top, List<GroundBlocks.Patch> patches, Consumer<String> report) {
        double patched = 0;
        double harmful = 0;
        for (GroundBlocks.Patch patch : patches) {
            // Fluids are only level with the sea, so nobody knows how much they really get.
            if (patch.block().getFluidState().isEmpty()) {
                patched += patch.share();
                harmful += harms(patch.block()) ? patch.share() : 0;
            }
        }
        if (top != null && harms(top)) {
            harmful += 1 - patched;
        }
        if (harmful > HARMFUL) {
            report.accept(
                    String.format(
                            Locale.ROOT,
                            "%s: %.0f %% of the land hurts who walks there, more than %.0f %%",
                            top != null && harms(top) ? "top" : "patches",
                            harmful * 100,
                            HARMFUL * 100));
        }
    }

    private static boolean harms(BlockState block) {
        return block.is(Blocks.MAGMA_BLOCK) || block.is(Blocks.POWDER_SNOW);
    }

    /** Ores only grow in certain blocks, so other rock has none. */
    private void ores(Ground ground, Consumer<String> report) {
        // While a world starts for the first time nobody knows yet what is in which tag.
        if (ground.rock().isEmpty()
                || !Blocks.STONE.defaultBlockState().is(BlockTags.STONE_ORE_REPLACEABLES)) {
            return;
        }
        Map<BlockState, Integer> rock = new LinkedHashMap<>();
        for (Ground.Layers.Layer layer : ground.rock().get().list()) {
            block("rock", layer.block(), hint -> {})
                    .ifPresent(block -> rock.merge(block, layer.thickness(), Integer::sum));
        }
        int all = rock.values().stream().mapToInt(Integer::intValue).sum();
        List<String> gone =
                biome.getGenerationSettings().features().stream()
                        .flatMap(step -> step.stream())
                        .flatMap(feature -> feature.value().getFeatures())
                        .map(feature -> feature.config())
                        .filter(OreConfiguration.class::isInstance)
                        .map(OreConfiguration.class::cast)
                        .filter(ore -> 2 * holds(ore, rock) < all)
                        .flatMap(ore -> ore.targetStates.stream())
                        .map(target -> target.state.getBlock())
                        .filter(block ->
                                BuiltInRegistries.BLOCK.getKey(block).getPath().contains("ore")
                                        || block == Blocks.ANCIENT_DEBRIS)
                        .map(block -> BuiltInRegistries.BLOCK.getKey(block).getPath())
                        .filter(name -> !name.startsWith("deepslate_"))
                        .distinct()
                        .sorted()
                        .toList();
        if (!gone.isEmpty()) {
            report.accept(
                    "rock: most of it can't hold ores, so whoever digs there won't find "
                            + String.join(", ", gone));
        }
    }

    /** In how much of the rock an ore can be. */
    private static int holds(OreConfiguration ore, Map<BlockState, Integer> rock) {
        RandomSource random = RandomSource.create(0);
        return rock.entrySet().stream()
                .filter(entry ->
                        ore.targetStates.stream()
                                .anyMatch(one -> one.target.test(entry.getKey(), random)))
                .mapToInt(Map.Entry::getValue)
                .sum();
    }
}
