package io.github.virtuouz.slop.biomes.growth;

import io.github.virtuouz.slop.biomes.growth.shape.Cells;
import io.github.virtuouz.slop.biomes.growth.shape.Dice;
import io.github.virtuouz.slop.biomes.growth.shape.Land;
import io.github.virtuouz.slop.biomes.growth.shape.Noise;
import io.github.virtuouz.slop.biomes.growth.shape.Role;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Puts a thing's blocks into the world. If two things meet in one block, the same one wins
 * whichever comes first, so that chunks can be made in any order.
 */
final class Writer {
    /** Which chunks may be written. */
    interface Where {
        boolean has(int chunkX, int chunkZ);
    }

    /** What our lands are made of, to know whether another of our things was there first. */
    static final class Known {
        private final Set<Block> plants = new HashSet<>();
        private final Set<Block> patches = new HashSet<>();
        private final Set<Block> bodies = new HashSet<>();
        private final Set<Block> beds = new HashSet<>();
        private final Set<Block> rings = new HashSet<>();

        void add(Palette palette) {
            plants.addAll(palette.plants());
            patches.addAll(palette.patches());
            bodies.addAll(palette.bodies());
            beds.addAll(palette.beds());
            rings.addAll(palette.rings());
        }
    }

    /** A foot goes down so far to find the ground. */
    private static final int DEEPEST = 24;

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final LevelAccessor level;
    private final Region region;
    private final Where where;
    private final Known known;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    Writer(LevelAccessor level, Region region, Where where, Known known) {
        this.level = level;
        this.region = region;
        this.where = where;
        this.known = known;
    }

    void write(Cells cells, Kind kind, long seed, BlockPos foot) {
        Noise noise = new Noise(seed);
        // First, while the land is still as high as it was.
        cells.each((dx, dy, dz, cell) -> {
            if (Cells.role(cell) == Role.TURF) {
                turf(foot.getX() + dx, foot.getY() + dy, foot.getZ() + dz, Cells.number(cell));
            }
        });
        // Plants come last, as they need something to stand on.
        cells.each((dx, dy, dz, cell) -> {
            if (!plantRole(Cells.role(cell))) {
                one(kind, noise, foot.getX() + dx, foot.getY() + dy, foot.getZ() + dz, cell);
            }
        });
        boolean piece = kind.thing().piece().isPresent();
        cells.each((dx, dy, dz, cell) -> {
            int x = foot.getX() + dx;
            int y = foot.getY() + dy;
            int z = foot.getZ() + dz;
            Role role = Cells.role(cell);
            if (plantRole(role)) {
                one(kind, noise, x, y, z, cell);
            } else if ((role == Role.WOOD || role == Role.ROOT) && kind.palette().sides != null) {
                for (Direction face : Direction.Plane.HORIZONTAL) {
                    attach(kind.palette().sides, face, seed, x, y, z);
                }
            }
            if (kind.palette().underside != null) {
                attach(kind.palette().underside, Direction.DOWN, seed, x, y, z);
            }
            if (piece && where.has(x >> 4, z >> 4)) {
                // Walls and fences hold on to each other.
                BlockState state = level.getBlockState(pos.set(x, y, z));
                BlockState joined = Block.updateFromNeighbourShapes(state, level, pos);
                if (joined != state && !joined.isAir()) {
                    level.setBlock(pos, joined, FLAGS);
                }
            }
        });
    }

    private static boolean plantRole(Role role) {
        return role == Role.PLANT || role == Role.CENTER || role == Role.COVER;
    }

    private void attach(Palette.Attachment plant, Direction face, long seed, int x, int y, int z) {
        int toX = x + face.getStepX();
        int toZ = z + face.getStepZ();
        // Both blocks must be in the chunk being written, whichever neighbor grows first.
        if ((x >> 4) != (toX >> 4) || (z >> 4) != (toZ >> 4) || !where.has(x >> 4, z >> 4)) return;
        // Nearby supports on the same face share a roll, even across chunk borders.
        int group = plant.group();
        long cell =
                BlockPos.asLong(
                        Math.floorDiv(x, group), Math.floorDiv(y, group), Math.floorDiv(z, group));
        if (Dice.fraction(Dice.mix(seed ^ cell ^ Dice.mix(face.ordinal()))) >= plant.share())
            return;
        BlockState state = plant.state();
        if (face.getAxis().isHorizontal()
                && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, face);
        plant(toX, y + face.getStepY(), toZ, state);
    }

    private void one(Kind kind, Noise noise, int x, int y, int z, int cell) {
        if (!where.has(x >> 4, z >> 4) || level.isOutsideBuildHeight(y)) {
            return;
        }
        BlockState state = kind.palette().state(cell, x, y, z, noise);
        if (state == null) {
            return;
        }
        switch (Cells.role(cell)) {
            case WOOD, ROOT, ROCK, SLAB, TOP, PIECE, BANK -> solid(x, y, z, state);
            case BED -> {
                // Beside the water only where there is nothing else to hold it.
                if (Cells.extra(cell) == 0) {
                    set(x, y, z, state);
                } else if (region.open(x, y, z)) {
                    solid(x, y, z, state);
                } else if (!holds(x, y, z)) {
                    set(x, y, z, state);
                }
            }
            case FLUID -> {
                BlockState there = level.getBlockState(pos.set(x, y, z));
                if (!region.open(x, y, z) || firmness(there) == 0) {
                    halve(x, y, z, there);
                    set(x, y, z, state);
                    unroot(x, y + 1, z);
                }
            }
            case AIR -> {
                if (!region.open(x, y, z)) {
                    set(x, y, z, state);
                    unroot(x, y + 1, z);
                }
            }
            case TURF -> {
                // Lies there already.
            }
            case SOIL -> soil(x, y, z, state);
            case LEAF, STRAND, TIP, PAINT -> soft(x, y, z, state);
            case COVER -> plant(x, y, z, state);
            case PLANT, CENTER -> {
                if (!region.touched(x, y, z)) {
                    plant(x, y, z, state);
                }
            }
        }
        if (Cells.foot(cell)) {
            down(x, y - 1, z, state);
        }
    }

    private void turf(int x, int y, int z, int deeper) {
        if (where.has(x >> 4, z >> 4) && holds(x, y + deeper, z)) {
            set(x, y, z, level.getBlockState(pos.set(x, y + deeper, z)));
        }
    }

    /** Fills what is between a foot and the ground, and lets it stand in the ground. */
    private void down(int x, int from, int z, BlockState state) {
        int floor = region.floor(x, from, z);
        if (floor == Land.NONE || from - floor > DEEPEST) {
            return;
        }
        for (int y = from; y >= floor - 1; y--) {
            solid(x, y, z, state);
        }
    }

    private void solid(int x, int y, int z, BlockState state) {
        BlockState there = level.getBlockState(pos.set(x, y, z));
        boolean open = region.open(x, y, z);
        // A pool cuts into the floor. A narrow gap above a cave ceiling can still take a branch.
        boolean dug = !open && !BareLand.solid(there) && y <= region.floor(x, y, z);
        boolean other = open || laid(there);
        if (dug || there.is(BlockTags.FEATURES_CANNOT_REPLACE) || other && !wins(state, there)) {
            return;
        }
        halve(x, y, z, there);
        set(x, y, z, soaked(state, x, y, z));
        unroot(x, y + 1, z);
    }

    /** Only on top of the land, and not where something of ours lies in it. */
    private void soil(int x, int y, int z, BlockState state) {
        BlockState there = level.getBlockState(pos.set(x, y, z));
        if (region.open(x, y, z)
                || !region.open(x, y + 1, z)
                || !holds(x, y, z)
                || laid(there)
                || there.is(BlockTags.FEATURES_CANNOT_REPLACE)
                || known.rings.contains(there.getBlock()) && order(there) >= order(state)) {
            return;
        }
        set(x, y, z, state);
    }

    /** Whether it can be from one of our things, and not only from the land. */
    private boolean laid(BlockState state) {
        return known.bodies.contains(state.getBlock()) || known.beds.contains(state.getBlock());
    }

    private void soft(int x, int y, int z, BlockState state) {
        BlockState there = level.getBlockState(pos.set(x, y, z));
        boolean pool = firmness(state) == 0 && poured(there, x, y, z);
        if (region.open(x, y, z)
                && !pool
                && !there.is(BlockTags.FEATURES_CANNOT_REPLACE)
                && wins(state, there)) {
            halve(x, y, z, there);
            set(x, y, z, soaked(state, x, y, z));
            if (state.is(Blocks.BEE_NEST)
                    && level.getBlockEntity(pos.set(x, y, z)) instanceof BeehiveBlockEntity nest
                    && nest.isEmpty()) {
                nest.storeBee(BeehiveBlockEntity.Occupant.create(120));
                nest.storeBee(BeehiveBlockEntity.Occupant.create(480));
            }
            unroot(x, y + 1, z);
        }
    }

    /** Of two blocks for one place the same one always wins, whichever is there first. */
    private boolean wins(BlockState state, BlockState there) {
        int firmer = Integer.compare(firmness(state), firmness(there));
        if (firmer == 0) {
            firmer =
                    Boolean.compare(
                            known.bodies.contains(state.getBlock()),
                            known.bodies.contains(there.getBlock()));
        }
        return firmer > 0 || firmer == 0 && order(state) > order(there);
    }

    /** Whether it is water or lava that wasn't there before something grew. */
    private boolean poured(BlockState there, int x, int y, int z) {
        return there.getBlock() instanceof LiquidBlock && !region.wet(x, y, z);
    }

    private static int firmness(BlockState state) {
        if (state.getBlock() instanceof LeavesBlock) {
            return 2;
        }
        if (BareLand.solid(state)) {
            return 3;
        }
        return state.is(BlockTags.CLIMBABLE) || !state.canBeReplaced() && !isPlant(state) ? 1 : 0;
    }

    private static boolean isPlant(BlockState state) {
        return state.getBlock() instanceof BushBlock;
    }

    private void plant(int x, int y, int z, BlockState state) {
        BlockState there = level.getBlockState(pos.set(x, y, z));
        if (!region.open(x, y, z) || poured(there, x, y, z)) {
            return;
        }
        boolean wet = region.wet(x, y, z);
        boolean free = there.isAir() || wet && there.is(Blocks.WATER);
        // What the game has strewn beyond its own chunk gives way, or it would matter who was
        // first.
        boolean ours = known.plants.contains(there.getBlock());
        if (!free && (ours ? !wins(state, there) : firmness(there) > 0)) {
            return;
        }
        BlockState soaked = soaked(state, x, y, z);
        if (wet && !soaked.getFluidState().is(FluidTags.WATER) || !soaked.canSurvive(level, pos)) {
            return;
        }
        if (soaked.getBlock() instanceof DoublePlantBlock) {
            BlockState above = level.getBlockState(pos.set(x, y + 1, z));
            if (firmness(above) > 0 || yields(state, above) || !region.open(x, y + 1, z)) {
                return;
            }
            halve(x, y, z, there);
            set(x, y, z, soaked.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
            set(x, y + 1, z, soaked.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
            return;
        }
        halve(x, y, z, there);
        set(x, y, z, soaked);
    }

    /** Whether a plant of ours that is there already stays instead of this one. */
    private boolean yields(BlockState state, BlockState there) {
        return known.plants.contains(there.getBlock()) && order(there) >= order(state);
    }

    /** A high plant goes as a whole if something takes the place of one of its halves. */
    private void halve(int x, int y, int z, BlockState there) {
        if (there.getBlock() instanceof DoublePlantBlock) {
            boolean lower = there.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER;
            int other = lower ? y + 1 : y - 1;
            if (level.getBlockState(pos.set(x, other, z)).is(there.getBlock())) {
                drain(x, other, z);
            }
        }
    }

    private void clear(int x, int y, int z) {
        halve(x, y, z, level.getBlockState(pos.set(x, y, z)));
        drain(x, y, z);
    }

    private void drain(int x, int y, int z) {
        BlockState state = level.getBlockState(pos.set(x, y, z));
        set(x, y, z, state.getFluidState().createLegacyBlock());
    }

    /** Takes a plant away whose ground is gone. */
    private void unroot(int x, int y, int z) {
        BlockState state = level.getBlockState(pos.set(x, y, z));
        if (state.isAir()
                || state.getBlock() instanceof LiquidBlock
                || firmness(state) > 0
                || state.canSurvive(level, pos)) {
            return;
        }
        clear(x, y, z);
    }

    private BlockState soaked(BlockState state, int x, int y, int z) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED)
                ? state.setValue(
                        BlockStateProperties.WATERLOGGED,
                        region.wet(x, y, z) && !level.dimensionType().ultraWarm())
                : state;
    }

    private boolean holds(int x, int y, int z) {
        BlockState there = level.getBlockState(pos.set(x, y, z));
        return there.isCollisionShapeFullBlock(level, pos)
                && !(there.getBlock() instanceof LeavesBlock);
    }

    /**
     * Some order of all blocks. Of the same leaves, those nearer to wood come last. High plants
     * come before all others: whether there is room for one can depend on what is written later.
     */
    private static long order(BlockState state) {
        if (state.getBlock() instanceof LeavesBlock) {
            int near = Cells.LEAF_FAR + 1 - state.getValue(LeavesBlock.DISTANCE);
            BlockState plain = state.getBlock().defaultBlockState();
            return 16L * Block.getId(plain) + (state.getValue(LeavesBlock.PERSISTENT) ? 0 : near);
        }
        if (state.getBlock() instanceof DoublePlantBlock) {
            // Both halves alike.
            return 16L * (Block.getId(state.getBlock().defaultBlockState()) - Integer.MAX_VALUE);
        }
        return 16L * Block.getId(state);
    }

    private void set(int x, int y, int z, BlockState state) {
        level.setBlock(pos.set(x, y, z), state, FLAGS);
        if (region.touch(x, y, z)) {
            BlockState above = level.getBlockState(pos.set(x, y + 1, z));
            if (isPlant(above) || known.patches.contains(above.getBlock())) {
                clear(x, y + 1, z);
            }
        }
    }
}
