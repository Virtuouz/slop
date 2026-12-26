package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import io.github.virtuouz.slop.poi.world.outside.Decay;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draw the whole styled house in memory once, so that a spire can rest on a wall in another chunk.
 * Keep only the changes. All changes inside the rooms are already in the walked plan.
 */
final class Weathering implements Canvas {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final Map<BlockPos, BlockState> changes = new LinkedHashMap<>();
    private final Map<BlockPos, BlockState> rubble = new LinkedHashMap<>();
    private final Set<BlockPos> contents = new HashSet<>();
    // Break ties between equal rafter spans by position.
    private final Set<BlockPos> gaps = new TreeSet<>();
    private final Set<BlockPos> holes = new HashSet<>();
    private final Plan plan;
    private final Damage damage;

    private Weathering(Plan plan, Damage damage) {
        this.plan = plan;
        this.damage = damage;
        plan.markers().forEach(marker -> contents.add(at(marker.pos())));
        plan.openings().stream()
                .filter(opening -> opening.kind().equals("breach"))
                .forEach(opening -> holes.add(at(opening.box().from())));
    }

    private static BlockPos at(Pos pos) {
        return new BlockPos(pos.x(), pos.y(), pos.z());
    }

    static Map<BlockPos, BlockState> draw(Prepared place, Damage damage) {
        Weathering drawing = new Weathering(place.saved().plan(), damage);
        PoiWorld.BUILDER.build(place, drawing);
        drawing.blocks.forEach(drawing::weather);
        drawing.support();
        if (!damage.fire()) {
            Decay.draw(place, drawing.blocks, drawing.changes, drawing.gaps);
        }
        return Collections.unmodifiableMap(drawing.changes);
    }

    private void weather(BlockPos pos, BlockState state) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        if (holes.contains(pos)) {
            changes.put(pos, AIR);
            return;
        }
        if (contents.contains(pos)) {
            return;
        }
        // Overhangs go with their roof. Where two meet, keep the walls of the taller one.
        int roof = Integer.MIN_VALUE;
        int overhang = Integer.MIN_VALUE;
        for (Volume volume : plan.volumes()) {
            Box box = volume.box();
            Pos from = box.from();
            int dx = Math.max(from.x() - x, x - from.x() - box.width() + 1);
            int dz = Math.max(from.z() - z, z - from.z() - box.length() + 1);
            int edge = Math.max(dx, dz);
            int top = from.y() + box.height() - 1;
            if (edge <= 0) {
                roof = Math.max(roof, top);
            } else if (edge <= 2) {
                overhang = Math.max(overhang, top);
            }
        }
        if (roof == Integer.MIN_VALUE) {
            roof = overhang;
        }
        if (roof != Integer.MIN_VALUE && y > roof) {
            boolean breach = holes.contains(new BlockPos(x, roof, z));
            if (breach || damage.roofReach(x, roof, z) > share(x, 0, z) * 2 - 1) {
                changes.put(pos, AIR);
                // Leave a clear shaft over every hole in the ceiling.
                if (!breach && !damage.fire()) {
                    gaps.add(pos);
                }
                return;
            }
        }
        // Preserve the shape of steps, rails, window bars and furnishings.
        if (!state.isSolidRender(EmptyBlockGetter.INSTANCE, pos)
                || !state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, pos)
                || state.hasBlockEntity()) {
            return;
        }
        double grain = share(x, y, z);
        if (y == roof
                && damage.roofReach(x, y, z) > 1
                && grain < 0.22
                && (blocks.containsKey(pos.above()) || blocks.containsKey(pos.above(2)))) {
            // A beam that didn't break through the ceiling came to rest on it.
            Block slab = damage.fire() ? Blocks.BLACKSTONE_SLAB : Blocks.COBBLESTONE_SLAB;
            rubble.put(pos.above(), slab.defaultBlockState());
        }
        if (damage.fire()) {
            double reach = damage.reach(x, y, z);
            if (reach > -1.6 * grain || y == roof && damage.roofReach(x, y, z) > -grain) {
                Block charred =
                        grain < 0.25
                                ? Blocks.BASALT
                                : reach > 0 ? Blocks.BLACKSTONE : Blocks.COBBLED_DEEPSLATE;
                changes.put(pos, charred.defaultBlockState());
            }
        }
    }

    private double share(int x, int y, int z) {
        long value = (plan.seed() ^ BlockPos.asLong(x, y, z)) * 0x9E3779B97F4A7C15L;
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        return ((value ^ value >>> 27) >>> 11) * 0x1.0p-53;
    }

    /** Keep only what still has a chain of touching faces down to the ground. */
    private void support() {
        if (plan.volumes().isEmpty()) {
            return;
        }
        Set<BlockPos> loose = new HashSet<>(blocks.keySet());
        changes.forEach((pos, state) -> {
            if (state.isAir()) {
                loose.remove(pos);
            }
        });
        blocks.forEach((pos, state) -> {
            if (state.getBlock() instanceof LanternBlock) {
                BlockPos hook = state.getValue(LanternBlock.HANGING) ? pos.above() : pos.below();
                if (!loose.contains(hook)) {
                    loose.remove(pos);
                    changes.put(pos, AIR);
                }
            }
        });
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (BlockPos pos : blocks.keySet()) {
            if (pos.getY() == 0 && loose.remove(pos)) {
                queue.add(pos);
            }
        }
        Direction[] directions = Direction.values();
        while (!queue.isEmpty()) {
            BlockPos pos = queue.remove();
            for (Direction side : directions) {
                BlockPos next = pos.relative(side);
                if (loose.remove(next)) {
                    queue.add(next);
                }
            }
        }
        loose.forEach(pos -> changes.put(pos, AIR));
        rubble.forEach((pos, state) -> {
            if (changes.get(pos.below()) != AIR) {
                changes.put(pos, state);
            }
        });
    }

    @Override
    public int minX() {
        return Integer.MIN_VALUE;
    }

    @Override
    public int maxX() {
        return Integer.MAX_VALUE;
    }

    @Override
    public int minZ() {
        return Integer.MIN_VALUE;
    }

    @Override
    public int maxZ() {
        return Integer.MAX_VALUE;
    }

    @Override
    public void set(int x, int y, int z, BlockState state) {
        BlockPos pos = new BlockPos(x, y, z);
        if (state.isAir()) {
            blocks.remove(pos);
        } else {
            blocks.put(pos, state);
        }
    }

    @Override
    public void chest(int x, int y, int z, Direction facing, String lootTable) {
        set(x, y, z, Blocks.CHEST.defaultBlockState());
    }

    @Override
    public void mob(int x, int y, int z, Direction facing, String type) {}
}
