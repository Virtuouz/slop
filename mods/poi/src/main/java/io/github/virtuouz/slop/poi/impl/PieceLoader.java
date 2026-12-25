package io.github.virtuouz.slop.poi.impl;

import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** Turns a structure as a structure block saves it into a variant of a piece. */
public final class PieceLoader {
    /** The most a piece is wide, high and long: it has to fit into a room. */
    private static final int MOST = 7;

    private static final Rotation[] TURNS = {
        Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90
    };

    private PieceLoader() {}

    private record Block(int x, int y, int z, BlockState state) {}

    /**
     * Air, structure voids, structure blocks and jigsaws are nothing. A chest is filled with the
     * loot of the room, a campfire is a fireplace.
     *
     * @throws IllegalArgumentException with what is wrong
     */
    public static Piece.Variant read(CompoundTag structure) {
        ListTag size = structure.getList("size", Tag.TAG_INT);
        if (size.size() != 3) {
            throw new IllegalArgumentException("it is no structure file");
        }
        int width = size.getInt(0);
        int height = size.getInt(1);
        int length = size.getInt(2);
        if (width < 1
                || width > MOST
                || height < 1
                || height > MOST
                || length < 1
                || length > MOST) {
            throw new IllegalArgumentException("it is larger than " + MOST + " blocks");
        }
        ListTag palette =
                structure.contains("palettes", Tag.TAG_LIST)
                        ? structure.getList("palettes", Tag.TAG_LIST).getList(0)
                        : structure.getList("palette", Tag.TAG_COMPOUND);
        List<BlockState> states = new ArrayList<>();
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag entry = palette.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(entry.getString("Name"));
            if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
                throw new IllegalArgumentException("there is no block " + entry.getString("Name"));
            }
            states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), entry));
        }
        List<Block> blocks = new ArrayList<>();
        ListTag list = structure.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            BlockState state = states.get(entry.getInt("state"));
            if (state.isAir()
                    || state.is(Blocks.STRUCTURE_VOID)
                    || state.is(Blocks.STRUCTURE_BLOCK)
                    || state.is(Blocks.JIGSAW)) {
                continue;
            }
            ListTag pos = entry.getList("pos", Tag.TAG_INT);
            blocks.add(new Block(pos.getInt(0), pos.getInt(1), pos.getInt(2), state));
        }
        if (blocks.isEmpty()) {
            throw new IllegalArgumentException("it has no blocks");
        }
        List<List<Piece.Cell>> turns = new ArrayList<>();
        for (int turn = 0; turn < TURNS.length; turn++) {
            List<Piece.Cell> cells = new ArrayList<>();
            for (Block block : blocks) {
                int x = block.x;
                int z = block.z;
                switch (turn) {
                    case 1 -> {
                        x = length - 1 - block.z;
                        z = block.x;
                    }
                    case 2 -> {
                        x = width - 1 - block.x;
                        z = length - 1 - block.z;
                    }
                    case 3 -> {
                        x = block.z;
                        z = width - 1 - block.x;
                    }
                    default -> {}
                }
                cells.add(cell(x, block.y, z, block.state.rotate(TURNS[turn])));
            }
            turns.add(List.copyOf(cells));
        }
        return new Piece.Variant(width, height, length, turns);
    }

    private static Piece.Cell cell(int x, int y, int z, BlockState state) {
        Facing facing = facing(state);
        if (state.is(Blocks.CHEST) && y == 0) {
            return new Piece.Cell(x, y, z, "minecraft:chest", facing, Marker.Kind.LOOT);
        }
        if (state.is(Blocks.CAMPFIRE) && y == 0) {
            return new Piece.Cell(x, y, z, Marker.FIREPLACE, facing, Marker.Kind.FURNITURE);
        }
        VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        // What a player steps over is in nobody's way.
        boolean decor = shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.5;
        return new Piece.Cell(
                x,
                y,
                z,
                BlockStateParser.serialize(state),
                facing,
                decor ? Marker.Kind.DECOR : Marker.Kind.FURNITURE);
    }

    private static Facing facing(BlockState state) {
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return Facing.NORTH;
        }
        return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case EAST -> Facing.EAST;
            case SOUTH -> Facing.SOUTH;
            case WEST -> Facing.WEST;
            default -> Facing.NORTH;
        };
    }
}
