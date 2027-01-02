package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.world.Prepared;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The style's blocks by role, each with what stands in for it, and numbers that belong to a spot.
 */
record Palette(Prepared place) {
    /** Roles, the first one that the style has being used. */
    record Role(Block fallback, List<String> names) {
        static Role of(Block fallback, String... names) {
            return new Role(fallback, List.of(names));
        }
    }

    static final Role WALL = Role.of(Blocks.STONE_BRICKS, "wall");
    static final Role BASE = Role.of(Blocks.STONE_BRICKS, "base");
    static final Role TRIM = Role.of(Blocks.STONE_BRICKS, "trim");
    static final Role FLOOR = Role.of(Blocks.STONE_BRICKS, "floor");
    static final Role ROOF = Role.of(Blocks.DEEPSLATE_TILES, "roof");
    static final Role ROOF_STAIR = Role.of(Blocks.DEEPSLATE_TILE_STAIRS, "roof_stair", "roof");
    static final Role ROOF_SLAB = Role.of(Blocks.DEEPSLATE_TILE_SLAB, "roof_slab", "roof");
    static final Role SUPPORT = Role.of(Blocks.STONE_BRICKS, "support", "trim");
    static final Role ACCENT = Role.of(Blocks.CHISELED_STONE_BRICKS, "accent", "trim");
    static final Role FOUNDATION = Role.of(Blocks.COBBLESTONE, "foundation", "base");
    static final Role PATH = Role.of(Blocks.COBBLESTONE, "path", "base");
    static final Role RAMPART = Role.of(Blocks.STONE_BRICKS, "rampart", "wall");
    static final Role BATTLEMENT = Role.of(Blocks.STONE_BRICKS, "battlement", "rampart", "wall");
    static final Role YARD = Role.of(Blocks.COBBLESTONE, "yard", "path", "base");
    static final Role STAIR = Role.of(Blocks.STONE_BRICK_STAIRS, "wall_stair");
    static final Role PATH_STAIR = Role.of(Blocks.COBBLESTONE_STAIRS, "path_stair", "wall_stair");
    static final Role RAIL = Role.of(Blocks.COBBLESTONE_WALL, "rail");
    static final Role WINDOW = Role.of(Blocks.IRON_BARS, "window");
    static final Role SHUTTER = Role.of(Blocks.DARK_OAK_TRAPDOOR, "shutter");
    static final Role CHIMNEY = Role.of(Blocks.BRICKS, "chimney");
    static final Role SMOKE = Role.of(Blocks.CAMPFIRE, "smoke");
    static final Role CHAIN = Role.of(Blocks.CHAIN, "chain");
    static final Role LIGHT = Role.of(Blocks.LANTERN, "light");

    static final Role BAR = Role.of(Blocks.RED_CONCRETE, "bar");
    static final Role STRIPE = Role.of(Blocks.WHITE_CONCRETE, "stripe");

    /** A block that shines behind the bars of turrets, only where the style names one. */
    static final Role GLOW = Role.of(Blocks.AIR, "glow");

    /** Whether the style names a block for just this, rather than one that stands in for it. */
    boolean has(Role role) {
        return place.blocks().containsKey(role.names().get(0));
    }

    BlockState state(int x, int y, int z, Role role) {
        for (String name : role.names()) {
            List<Prepared.Choice> choices = place.blocks().get(name);
            if (choices != null) {
                int total = 0;
                for (Prepared.Choice choice : choices) {
                    total += choice.weight();
                }
                double left = share(x, y, z, 0) * total;
                for (Prepared.Choice choice : choices) {
                    left -= choice.weight();
                    if (left < 0) {
                        return choice.state();
                    }
                }
            }
        }
        return role.fallback().defaultBlockState();
    }

    /** With the high side towards {@code facing}; upside down hangs under something. */
    BlockState stair(int x, int y, int z, Role role, Direction facing, boolean upsideDown) {
        BlockState state = state(x, y, z, role);
        if (state.getBlock() instanceof StairBlock) {
            state =
                    state.setValue(StairBlock.FACING, facing)
                            .setValue(StairBlock.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
        }
        return state;
    }

    BlockState slab(int x, int y, int z, Role role, boolean upper) {
        BlockState state = state(x, y, z, role);
        if (state.getBlock() instanceof SlabBlock) {
            state = state.setValue(SlabBlock.TYPE, upper ? SlabType.TOP : SlabType.BOTTOM);
        }
        return state;
    }

    /** A log or chain lying along the direction. */
    BlockState beam(int x, int y, int z, Role role, Direction.Axis axis) {
        BlockState state = state(x, y, z, role);
        if (state.getBlock() instanceof RotatedPillarBlock) {
            state = state.setValue(RotatedPillarBlock.AXIS, axis);
        }
        return state;
    }

    /** Standing open, flat against the wall behind it. */
    BlockState shutter(int x, int y, int z, Direction out) {
        BlockState state = state(x, y, z, SHUTTER);
        if (state.getBlock() instanceof TrapDoorBlock) {
            state = state.setValue(TrapDoorBlock.FACING, out).setValue(TrapDoorBlock.OPEN, true);
        }
        return state;
    }

    BlockState lantern(int x, int y, int z, boolean hanging) {
        BlockState state = state(x, y, z, LIGHT);
        if (state.getBlock() instanceof LanternBlock) {
            state = state.setValue(LanternBlock.HANGING, hanging);
        }
        return state;
    }

    /** Whether a light here still burns. */
    boolean lit(int x, int y, int z) {
        return share(x, y, z, 2) < place.saved().history().light();
    }

    /**
     * Whether a lamp that marks the outline burns: more often than others, but never where the
     * history has no light at all.
     */
    boolean glows(int x, int y, int z) {
        double light = place.saved().history().light();
        return light > 0 && share(x, y, z, 2) < Math.max(light, 0.75);
    }

    double damage() {
        return place.saved().history().legacyDamage();
    }

    /** A number from 0 to 1 that belongs to this spot of this place. */
    double share(int x, int y, int z, int use) {
        long value = place.saved().plan().seed() * 0x9E3779B97F4A7C15L + use;
        for (int part : new int[] {x, y, z}) {
            value = (value ^ part) * 0xBF58476D1CE4E5B9L;
            value ^= value >>> 31;
        }
        return (value >>> 11) * 0x1.0p-53;
    }

    static Direction direction(Facing facing) {
        return switch (facing) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
    }
}
