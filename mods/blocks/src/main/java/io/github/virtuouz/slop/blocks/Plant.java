package io.github.virtuouz.slop.blocks;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

class Plant extends Block {
    private final TagKey<Block> support;
    private final Direction anchor;
    private final VoxelShape shape;

    static Block create(Properties properties, String kind, JsonObject json) {
        TagKey<Block> tag =
                TagKey.create(
                        Registries.BLOCK,
                        ResourceLocation.parse(GsonHelper.getAsString(json, "support")));
        int width = GsonHelper.getAsInt(json, "width", 14);
        int height = GsonHelper.getAsInt(json, "height", 16);
        if (width < 1 || width > 16 || height < 1 || height > 16)
            throw new IllegalArgumentException("Bad plant size");
        double edge = (16 - width) / 2.0;
        VoxelShape shape = box(edge, 0, edge, 16 - edge, height, 16 - edge);
        return switch (kind) {
            case "floor" -> new Plant(properties, tag, Direction.DOWN, shape);
            case "ceiling" ->
                    new Plant(
                            properties,
                            tag,
                            Direction.UP,
                            box(edge, 16 - height, edge, 16 - edge, 16, 16 - edge));
            case "wall" -> new Shelf(properties, tag, width, height);
            case "tall" ->
                    new DoublePlantBlock(properties) {
                        @Override
                        protected boolean mayPlaceOn(
                                BlockState state, BlockGetter level, BlockPos pos) {
                            return state.is(tag);
                        }

                        @Override
                        protected VoxelShape getShape(
                                BlockState state,
                                BlockGetter level,
                                BlockPos pos,
                                CollisionContext context) {
                            return shape;
                        }
                    };
            default -> throw new IllegalArgumentException("Unknown plant kind " + kind);
        };
    }

    private Plant(
            Properties properties, TagKey<Block> support, Direction anchor, VoxelShape shape) {
        super(properties);
        this.support = support;
        this.anchor = anchor;
        this.shape = shape;
    }

    @Override
    protected VoxelShape getShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction side = anchor == null ? state.getValue(Shelf.FACING).getOpposite() : anchor;
        return level.getBlockState(pos.relative(side)).is(support);
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            Direction side,
            BlockState neighbor,
            LevelAccessor level,
            BlockPos pos,
            BlockPos other) {
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    private static final class Shelf extends Plant {
        static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
        private final VoxelShape south, east, west;

        Shelf(Properties properties, TagKey<Block> support, int depth, int height) {
            super(properties, support, null, box(0, 0, 16 - depth, 16, height, 16));
            south = box(0, 0, 0, 16, height, depth);
            east = box(0, 0, 0, depth, height, 16);
            west = box(16 - depth, 0, 0, 16, height, 16);
        }

        @Override
        protected VoxelShape getShape(
                BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return switch (state.getValue(FACING)) {
                case SOUTH -> south;
                case EAST -> east;
                case WEST -> west;
                default -> super.getShape(state, level, pos, context);
            };
        }

        @Override
        protected void createBlockStateDefinition(
                StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            return face.getAxis().isHorizontal()
                    ? defaultBlockState().setValue(FACING, face)
                    : null;
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            return rotate(state, mirror.getRotation(state.getValue(FACING)));
        }
    }
}
