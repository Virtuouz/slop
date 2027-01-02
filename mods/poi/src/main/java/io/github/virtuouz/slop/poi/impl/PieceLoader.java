package io.github.virtuouz.slop.poi.impl;

import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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

/** Turns a structure as a structure block saves it into a variant of a piece. */
public final class PieceLoader {
    /** The most a piece is wide, high and long: it has to fit into a room. */
    private static final int MOST = 11;

    /** The same for what stands on the land around a house. */
    private static final int MOST_OUTSIDE = 32;

    private static final Rotation[] TURNS = {
        Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90
    };

    private PieceLoader() {}

    private record Block(int x, int y, int z, BlockState state) {}

    /**
     * Air, structure voids, structure blocks and jigsaws are nothing. A chest is filled with the
     * loot of the room, a campfire is a fireplace. A structure block in data mode whose text is
     * {@code guard} or {@code captive} is where one stands, {@code key} where the key hangs, with a
     * mob's id behind it if it has to be that one, and {@code north}, {@code east} or {@code west}
     * if it doesn't look to the front.
     *
     * @throws IllegalArgumentException with what is wrong
     */
    public static Piece.Variant read(CompoundTag structure, Piece.At at) {
        boolean outside = at == Piece.At.OUTSIDE;
        int most = outside ? MOST_OUTSIDE : MOST;
        ListTag size = structure.getList("size", Tag.TAG_INT);
        if (size.size() != 3) {
            throw new IllegalArgumentException("it is no structure file");
        }
        int width = size.getInt(0);
        int height = size.getInt(1);
        int length = size.getInt(2);
        if (width < 1
                || width > most
                || height < 1
                || height > most
                || length < 1
                || length > most) {
            throw new IllegalArgumentException("it is larger than " + most + " blocks");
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
        List<Piece.Post> posts = new ArrayList<>();
        ListTag list = structure.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            BlockState state = states.get(entry.getInt("state"));
            if (state.is(Blocks.STRUCTURE_BLOCK)) {
                ListTag spot = entry.getList("pos", Tag.TAG_INT);
                String text = entry.getCompound("nbt").getString("metadata");
                post(spot.getInt(0), spot.getInt(1), spot.getInt(2), text).ifPresent(posts::add);
            }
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
        for (Block block : blocks) {
            if (block.state.is(Blocks.TRIAL_SPAWNER) && walledIn(block, blocks)) {
                throw new IllegalArgumentException(
                        "the trial spawner has a full block on all four sides, and only brings"
                                + " mobs to where it can see");
            }
        }
        List<List<Piece.Cell>> turns = new ArrayList<>();
        for (int turn = 0; turn < TURNS.length; turn++) {
            List<Piece.Cell> cells = new ArrayList<>();
            for (Block block : blocks) {
                int x = turnedX(block.x, block.z, turn, width, length);
                int z = turnedZ(block.x, block.z, turn, width, length);
                BlockState state = block.state.rotate(TURNS[turn]);
                cells.add(outside ? plain(x, block.y, z, state) : cell(x, block.y, z, state));
            }
            turns.add(List.copyOf(cells));
        }
        List<List<Piece.Post>> standing = new ArrayList<>();
        for (int turn = 0; turn < TURNS.length; turn++) {
            List<Piece.Post> turned = new ArrayList<>();
            for (Piece.Post post : posts) {
                turned.add(
                        new Piece.Post(
                                turnedX(post.x(), post.z(), turn, width, length),
                                post.y(),
                                turnedZ(post.x(), post.z(), turn, width, length),
                                Facing.values()[(post.facing().ordinal() + turn) % 4],
                                post.who(),
                                post.role()));
            }
            standing.add(List.copyOf(turned));
        }
        return new Piece.Variant(width, height, length, turns, standing);
    }

    private static boolean walledIn(Block spawner, List<Block> blocks) {
        return blocks.stream()
                        .filter(other ->
                                other.y == spawner.y
                                        && Math.abs(other.x - spawner.x)
                                                        + Math.abs(other.z - spawner.z)
                                                == 1
                                        && other.state.isCollisionShapeFullBlock(
                                                EmptyBlockGetter.INSTANCE, BlockPos.ZERO))
                        .count()
                == 4;
    }

    private static int turnedX(int x, int z, int turn, int width, int length) {
        return switch (turn) {
            case 1 -> length - 1 - z;
            case 2 -> width - 1 - x;
            case 3 -> z;
            default -> x;
        };
    }

    private static int turnedZ(int x, int z, int turn, int width, int length) {
        return switch (turn) {
            case 1 -> x;
            case 2 -> length - 1 - z;
            case 3 -> width - 1 - x;
            default -> z;
        };
    }

    private static Optional<Piece.Post> post(int x, int y, int z, String text) {
        String[] words = text.trim().split(" +");
        Piece.Post.Role role;
        switch (words[0]) {
            case "guard" -> role = Piece.Post.Role.GUARD;
            case "captive" -> role = Piece.Post.Role.CAPTIVE;
            case "key" -> role = Piece.Post.Role.KEY;
            default -> {
                return Optional.empty();
            }
        }
        Facing facing = Facing.SOUTH;
        Optional<String> who = Optional.empty();
        for (int i = 1; i < words.length; i++) {
            switch (words[i]) {
                case "north" -> facing = Facing.NORTH;
                case "east" -> facing = Facing.EAST;
                case "south" -> facing = Facing.SOUTH;
                case "west" -> facing = Facing.WEST;
                default -> {
                    ResourceLocation id = ResourceLocation.tryParse(words[i]);
                    if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                        throw new IllegalArgumentException("there is no mob " + words[i]);
                    }
                    who = Optional.of(id.toString());
                }
            }
        }
        return Optional.of(new Piece.Post(x, y, z, facing, who, role));
    }

    private static Piece.Cell plain(int x, int y, int z, BlockState state) {
        return new Piece.Cell(
                x, y, z, BlockStateParser.serialize(state), facing(state), Marker.Kind.FURNITURE);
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
