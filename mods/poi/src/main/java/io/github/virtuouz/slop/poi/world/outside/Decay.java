package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import io.github.virtuouz.slop.poi.world.Prepared;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What the rain leaves on a house after the loose parts have fallen. */
public final class Decay {
    private static final Set<Block> PLASTER =
            Set.of(Blocks.WHITE_TERRACOTTA, Blocks.PACKED_MUD, Blocks.MUD_BRICKS);
    private static final Set<Block> STONE =
            Set.of(
                    Blocks.COBBLESTONE,
                    Blocks.MOSSY_COBBLESTONE,
                    Blocks.ANDESITE,
                    Blocks.STONE,
                    Blocks.TUFF,
                    Blocks.DIORITE,
                    Blocks.CALCITE,
                    Blocks.COBBLED_DEEPSLATE);
    private static final Set<Block> BRICKS =
            Set.of(
                    Blocks.STONE_BRICKS,
                    Blocks.CRACKED_STONE_BRICKS,
                    Blocks.TUFF_BRICKS,
                    Blocks.DEEPSLATE_BRICKS,
                    Blocks.CRACKED_DEEPSLATE_BRICKS);

    private final Palette paint;
    private final Plan plan;
    private final Damage damage;
    private final Map<BlockPos, BlockState> blocks;
    private final Map<BlockPos, BlockState> changes;
    private final Set<BlockPos> path = new HashSet<>();

    private Decay(
            Prepared place, Map<BlockPos, BlockState> blocks, Map<BlockPos, BlockState> changes) {
        paint = new Palette(place);
        plan = place.saved().plan();
        damage = plan.damage().orElseThrow();
        this.blocks = blocks;
        this.changes = changes;
        for (BlockPos pos : OutsideBuilder.walked(place.saved())) {
            path.add(pos.subtract(place.saved().origin()));
        }
    }

    public static void draw(
            Prepared place,
            Map<BlockPos, BlockState> blocks,
            Map<BlockPos, BlockState> changes,
            Set<BlockPos> gaps) {
        Decay decay = new Decay(place, blocks, changes);
        decay.rafter(gaps);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            decay.walls(side);
        }
    }

    /** Pick the wettest suitable spot on a side, even when several wings face that way. */
    private static final class Patch {
        private BlockPos pos;
        private double wettest;

        void consider(BlockPos candidate, double wet) {
            if (wet > wettest) {
                wettest = wet;
                pos = candidate;
            }
        }
    }

    private void walls(Direction side) {
        Patch moss = new Patch();
        Patch leaves = new Patch();
        for (Volume volume : plan.volumes()) {
            Job.Face face = new Job.Face(volume.box(), side);
            int low = volume.box().from().y();
            int top = Job.top(volume.box());
            for (int along = 0; along < face.length(); along++) {
                if (covered(face.x(along, 1), face.z(along, 1))) {
                    continue;
                }
                int x = face.x(along, 0);
                int z = face.z(along, 0);
                double streak = paint.share(x, 0, z, 41);
                for (int y = top - 1; y > low; y--) {
                    wear(new BlockPos(x, y, z), side, y - low, streak, moss);
                }
                if (damage.climate() == Damage.Climate.MILD) {
                    hang(new BlockPos(x, top - 1, z), side, low, runoff(x, top, z), streak, leaves);
                }
            }
        }
        if (moss.pos != null) {
            changes.put(moss.pos, Blocks.MOSS_BLOCK.defaultBlockState());
        }
        if (leaves.pos != null) {
            BlockState pair =
                    Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            changes.put(leaves.pos, pair);
            changes.put(leaves.pos.below(), pair);
        }
    }

    private void wear(BlockPos wall, Direction side, int course, double streak, Patch moss) {
        BlockState state = blocks.get(wall);
        if (state == null || changes.containsKey(wall)) {
            return;
        }
        Block material = state.getBlock();
        boolean plaster = PLASTER.contains(material);
        if (!plaster && !STONE.contains(material) && !BRICKS.contains(material)) {
            return;
        }
        // A streak follows one column. The edges of a patch vary by course.
        int x = wall.getX();
        int y = wall.getY();
        int z = wall.getZ();
        double foot = Math.max(0, 4 - course) * 0.16;
        double wet = foot + runoff(x, y, z) * 0.54 + streak * 0.22;
        double grain = paint.share(x, y, z, 42);
        double patch = paint.share(x >> 1, y >> 1, z >> 1, 43);
        if (grain * 0.65 + patch * 0.35 >= Math.min(0.8, wet + (plaster ? 0.14 : 0))) {
            return;
        }
        Block worn = worn(material, plaster, paint.share(x, y, z, 44));
        if (worn != material) {
            changes.put(wall, worn.defaultBlockState());
        }
        if (damage.climate() == Damage.Climate.MILD
                && !plaster
                && course <= 2
                && !blocks.containsKey(wall.relative(side))) {
            moss.consider(wall, wet);
        }
    }

    private boolean covered(int x, int z) {
        for (Volume volume : plan.volumes()) {
            if (Job.covers(volume.box(), x, z)) {
                return true;
            }
        }
        return false;
    }

    private double runoff(int x, int y, int z) {
        return Math.clamp((damage.reach(x, y, z) + 2) / (damage.radius() + 2), 0, 1);
    }

    private Block worn(Block material, boolean plaster, double grain) {
        return switch (damage.climate()) {
            case COLD -> grain < 0.35 ? Blocks.SNOW_BLOCK : Blocks.ANDESITE;
            case DESERT -> grain < 0.5 ? Blocks.SANDSTONE : Blocks.CUT_SANDSTONE;
            case NETHER -> grain < 0.25 ? Blocks.NETHER_WART_BLOCK : Blocks.BASALT;
            case MILD -> {
                if (plaster) {
                    yield grain < 0.45 ? Blocks.COARSE_DIRT : Blocks.COBBLESTONE;
                }
                yield BRICKS.contains(material)
                        ? Blocks.MOSSY_STONE_BRICKS
                        : Blocks.MOSSY_COBBLESTONE;
            }
        };
    }

    private void hang(
            BlockPos wall, Direction side, int low, double rain, double streak, Patch leaves) {
        if (streak < 0.74 - rain * 0.54) {
            return;
        }
        BlockPos start = wall.relative(side);
        int length = 1 + (int) (paint.share(wall.getX(), 0, wall.getZ(), 45) * (3 + rain * 3));
        int free = 0;
        while (free < length && wall.getY() - free > low && canHang(wall.below(free), side)) {
            free++;
        }
        // Hang leaves in pairs against the infill. Fine tendrils can run across a post.
        if (free >= 2) {
            Block material = blocks.get(wall).getBlock();
            if (PLASTER.contains(material)
                    || STONE.contains(material)
                    || BRICKS.contains(material)) {
                leaves.consider(start, streak + rain);
            }
        }
        BlockState vine =
                Blocks.VINE
                        .defaultBlockState()
                        .setValue(VineBlock.getPropertyForFace(side.getOpposite()), true);
        for (int down = 0; down < free; down++) {
            changes.put(start.below(down), vine);
        }
    }

    private boolean canHang(BlockPos wall, Direction side) {
        BlockPos out = wall.relative(side);
        if (path.contains(out) || blocks.containsKey(out) || changes.containsKey(out)) {
            return false;
        }
        BlockState state = changes.getOrDefault(wall, blocks.get(wall));
        return blocks.containsKey(wall)
                && state.isSolidRender(EmptyBlockGetter.INSTANCE, wall)
                && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, wall);
    }

    /** The longest row of lost tiles still tied into the roof at both ends. */
    private void rafter(Set<BlockPos> gaps) {
        BlockPos start = null;
        Direction along = null;
        int longest = 1;
        for (BlockPos pos : gaps) {
            for (Direction side : List.of(Direction.EAST, Direction.SOUTH)) {
                BlockPos before = pos.relative(side.getOpposite());
                if (!roof(before) || changes.containsKey(before)) {
                    continue;
                }
                int length = 0;
                BlockPos end = pos;
                while (gaps.contains(end) && roof(end)) {
                    length++;
                    end = end.relative(side);
                }
                if (length > longest && roof(end) && !changes.containsKey(end)) {
                    start = pos;
                    along = side;
                    longest = length;
                }
            }
        }
        if (start != null) {
            BlockState beam =
                    paint.beam(
                            start.getX(),
                            start.getY(),
                            start.getZ(),
                            Palette.SUPPORT,
                            along.getAxis());
            if (beam.getBlock() instanceof RotatedPillarBlock) {
                for (int i = 0; i < longest; i++) {
                    changes.put(start.relative(along, i), beam);
                }
            }
        }
    }

    private boolean roof(BlockPos pos) {
        BlockState state = blocks.get(pos);
        if (state == null) {
            return false;
        }
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        return state.is(paint.state(x, y, z, Palette.ROOF).getBlock())
                || state.is(paint.state(x, y, z, Palette.ROOF_STAIR).getBlock());
    }
}
