package io.github.virtuouz.slop.biomes.world;

import io.github.virtuouz.slop.biomes.data.Ground.Face;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The part {@code ground} with its blocks looked up, laid out for being asked at every block. What
 * is null stays the dimension's.
 */
public final class GroundBlocks {
    /** A patch or the top block, and by how much the layers are thicker or thinner in places. */
    private static final int VARIES = 4;

    /** A cliff's blocks go down as far as the land beside it, but not farther than this. */
    static final int DEEPEST_CLIFF = 64;

    /** Blocks one after the other, as many entries as they are thick. Never empty. */
    public static final class Layers {
        final BlockState[] blocks;

        /** How thick the first one is. */
        final int first;

        public Layers(List<BlockState> blocks) {
            this.blocks = blocks.toArray(BlockState[]::new);
            int same = 1;
            while (same < this.blocks.length && this.blocks[same] == this.blocks[0]) {
                same++;
            }
            first = same;
        }

        /**
         * @param depth 1 for the first block
         * @param more by how much the first layer is thicker here
         * @return null below the last one
         */
        @Nullable
        BlockState at(int depth, int more) {
            int moved = depth <= 1 ? 0 : Math.max(0, depth - 1 - Math.max(more, 1 - first));
            return moved < blocks.length ? blocks[moved] : null;
        }

        /** Again and again by height, the first one on top. */
        BlockState band(int y) {
            return blocks[Math.floorMod(-y, blocks.length)];
        }
    }

    /**
     * @param share how much of the land it gets, whatever patches were before it
     */
    public record Patch(
            BlockState block, double share, int size, boolean veins, boolean frayed, int depth) {}

    /** A patch among the others of a face. */
    static final class Placed {
        /** Blocks for one step of the noise, so that a patch is about as large as it says. */
        private static final double STEP = 1.75;

        final Patch patch;
        private final double part;
        private final double limit;
        private final double scale;
        private final long salt;
        private final double offset;

        /**
         * @param part how much it gets of the land that the patches before it left
         */
        private Placed(Patch patch, double part) {
            this.patch = patch;
            this.part = part;
            limit = GroundNoise.limit(part, patch.veins, patch.frayed);
            scale = 1 / (patch.size * STEP);
            // By name, so the patch lies in the same places after others came or went.
            salt = patch.block.toString().hashCode() * 0x9E3779B97F4A7C15L;
            offset = (salt >>> 44) + 0.5;
        }

        boolean covers(GroundNoise noise, int x, int z) {
            if (patch.size == 1) {
                return noise.grain(x, z, salt) < part;
            }
            double value = noise.at(x * scale + offset, z * scale - offset);
            if (patch.frayed) {
                value = GroundNoise.frayed(value, noise.grain(x, z, salt));
            }
            return patch.veins ? Math.abs(value) < limit : value > limit;
        }
    }

    final @Nullable BlockState top;
    final @Nullable Layers below;
    final @Nullable Layers rock;
    final @Nullable Layers underside;
    final @Nullable Layers cliff;
    final @Nullable Layers underWater;
    final @Nullable Layers shore;
    private final Map<Face, Placed[]> patches = new EnumMap<>(Face.class);

    /** From which heights others take its place, the highest first. */
    private final int[] heights;

    private final GroundBlocks[] above;
    private final Set<Block> blocks = new HashSet<>();

    /** Below this depth only rock and undersides are ours. */
    final int deepest;

    /** Up to this height over the lowest block the underside is ours. */
    final int hanging;

    /** Whether there is rock at any height. */
    final boolean rocky;

    /**
     * @param above what takes its place from a height up, whole and without an above of its own
     */
    public GroundBlocks(
            @Nullable BlockState top,
            @Nullable Layers below,
            @Nullable Layers rock,
            @Nullable Layers underside,
            @Nullable Layers cliff,
            @Nullable Layers underWater,
            @Nullable Layers shore,
            Map<Face, List<Patch>> patches,
            Map<Integer, GroundBlocks> above) {
        this.top = top;
        this.below = below;
        this.rock = rock;
        this.underside = underside;
        this.cliff = cliff;
        this.underWater = underWater;
        this.shore = shore;
        for (Face face : Face.values()) {
            this.patches.put(face, placed(patches.getOrDefault(face, List.of())));
        }
        heights = above.keySet().stream().mapToInt(height -> -height).sorted().toArray();
        this.above = new GroundBlocks[heights.length];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = -heights[i];
            this.above[i] = above.get(heights[i]);
            blocks.addAll(this.above[i].blocks);
        }
        if (top != null) {
            blocks.add(top.getBlock());
        }
        Stream.of(below, rock, underside, cliff, underWater, shore)
                .filter(layers -> layers != null)
                .flatMap(layers -> Arrays.stream(layers.blocks))
                .forEach(block -> blocks.add(block.getBlock()));
        patches.values().forEach(all -> all.forEach(patch -> blocks.add(patch.block.getBlock())));
        rocky = anywhere(one -> one.rock != null);
        hanging = thickest(one -> Stream.ofNullable(one.underside), Face.UNDERSIDE);
        deepest =
                anywhere(one -> one.cliff != null)
                        ? DEEPEST_CLIFF
                        : thickest(
                                one -> Stream.of(one.below, one.underWater, one.shore),
                                Face.TOP,
                                Face.UNDER_WATER,
                                Face.CLIFF);
    }

    /** The thickest of these at any height, and as much more as the ground varies. */
    private int thickest(Function<GroundBlocks, Stream<Layers>> layers, Face... faces) {
        int thickest =
                layers.apply(this)
                        .filter(one -> one != null)
                        .mapToInt(one -> one.blocks.length + VARIES)
                        .max()
                        .orElse(0);
        for (Face face : faces) {
            for (Placed placed : patches(face)) {
                thickest = Math.max(thickest, placed.patch.depth);
            }
        }
        for (GroundBlocks other : above) {
            thickest = Math.max(thickest, other.thickest(layers, faces));
        }
        return thickest;
    }

    private boolean anywhere(Predicate<GroundBlocks> what) {
        return what.test(this) || Arrays.stream(above).anyMatch(what);
    }

    private static Placed[] placed(List<Patch> patches) {
        List<Placed> placed = new ArrayList<>();
        double left = 1;
        for (Patch patch : patches) {
            // They lie independently, so of what is left each needs more to get its share of all.
            placed.add(new Placed(patch, left <= 0 ? 0 : Math.min(1, patch.share / left)));
            left -= patch.share;
        }
        return placed.toArray(Placed[]::new);
    }

    Placed[] patches(Face face) {
        return patches.get(face);
    }

    GroundBlocks at(int y) {
        for (int i = 0; i < heights.length; i++) {
            if (y >= heights[i]) {
                return above[i];
            }
        }
        return this;
    }

    /** Whether it lays this block anywhere. */
    public boolean has(Block block) {
        return blocks.contains(block);
    }
}
