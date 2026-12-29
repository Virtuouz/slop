package io.github.virtuouz.slop.vigils.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.List;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** The campfire: a hooded figure of stone that bends over a flame. */
public final class Vigil extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Stance> STANCE = EnumProperty.create("stance", Stance.class);

    /** While the keeper changes its stance, players' games draw it themselves. */
    public static final BooleanProperty MOVING = BooleanProperty.create("moving");

    private static final VoxelShape SHAPE =
            Shapes.or(Block.box(0, 0, 0, 16, 2, 16), Block.box(2, 2, 2, 14, 16, 14));
    private static final MapCodec<Vigil> CODEC = simpleCodec(Vigil::new);

    public static final Vigil BLOCK =
            new Vigil(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.STONE)
                            // Nothing but a hand that takes it away.
                            .strength(2.5F, 1200)
                            .sound(SoundType.DEEPSLATE)
                            .lightLevel(state -> state.getValue(STANCE).light)
                            .pushReaction(PushReaction.BLOCK)
                            .noOcclusion());

    /** On the item: it was private, and will be again. */
    public static final DataComponentType<Boolean> CLOSED =
            DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build();

    public static final Item ITEM = new Taken(BLOCK, new Item.Properties().stacksTo(16));
    public static final BlockEntityType<VigilEntity> ENTITY =
            BlockEntityType.Builder.of(VigilEntity::new, BLOCK).build(null);

    private Vigil(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(
                stateDefinition
                        .any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(STANCE, Stance.OPEN)
                        .setValue(MOVING, false));
    }

    public static void register() {
        var id = SlopVigils.id("campfire");
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, SlopVigils.id("private"), CLOSED);
        Registry.register(BuiltInRegistries.BLOCK, id, BLOCK);
        Registry.register(BuiltInRegistries.ITEM, id, ITEM);
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, ENTITY);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(ITEM));
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
            if (!(entity instanceof VigilEntity vigil)) {
                return true;
            }
            if (vigil.mayTake(player)) {
                vigil.takenBy(player);
                return true;
            }
            Visits.tell((ServerPlayer) player, Component.translatable("slop_vigils.not_yours"));
            return false;
        });
    }

    /** The item, which says what it will be once it stands. */
    private static final class Taken extends BlockItem {
        Taken(Block block, Properties properties) {
            super(block, properties);
        }

        @Override
        public void appendHoverText(
                ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            if (stack.getOrDefault(CLOSED, false)) {
                lines.add(
                        Component.translatable("slop_vigils.private")
                                .withStyle(ChatFormatting.GRAY));
            }
        }
    }

    // What is about the server

    /** Has the keeper sit as it should. It takes a moment. */
    static void refresh(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(level.getBlockEntity(pos) instanceof VigilEntity vigil) || !state.is(BLOCK)) {
            return;
        }
        Stance now = state.getValue(STANCE);
        Stance wanted = wanted(level, vigil.isOpen());
        if (now == wanted) {
            return;
        }
        vigil.moves(now, level.getGameTime());
        level.setBlock(
                pos, state.setValue(STANCE, wanted).setValue(MOVING, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, BLOCK, Stance.MOVES + 1);
        if (wanted == Stance.OUT) {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 0.7F);
        } else {
            level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25F, 0.5F);
        }
    }

    private static Stance wanted(ServerLevel level, boolean open) {
        return BloodMoon.isOver(level) ? Stance.OUT : open ? Stance.OPEN : Stance.CLOSED;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(MOVING)) {
            level.setBlock(pos, state.setValue(MOVING, false), Block.UPDATE_ALL);
        }
        if (level.getBlockEntity(pos) instanceof VigilEntity vigil) {
            // One that the world built is known from now on, and embers may lead to it.
            vigil.fire(level);
        }
        // Something may have changed while it moved, or while nobody was here.
        refresh(level, pos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean open = !context.getItemInHand().getOrDefault(CLOSED, false);
        Stance stance =
                context.getLevel() instanceof ServerLevel level
                        ? wanted(level, open)
                        : open ? Stance.OPEN : Stance.CLOSED;
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(STANCE, stance);
    }

    @Override
    public void setPlacedBy(
            Level level,
            BlockPos pos,
            BlockState state,
            @Nullable LivingEntity by,
            ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof VigilEntity vigil) {
            vigil.placed(server, by instanceof ServerPlayer player ? player : null, stack);
            // Whoever put it there may not have thought of how the keeper sits.
            refresh(server, pos);
        }
    }

    @Override
    protected void onRemove(
            BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!now.is(this)
                && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof VigilEntity vigil) {
            vigil.gone(server);
        }
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer visitor
                && level.getBlockEntity(pos) instanceof VigilEntity vigil) {
            Visits.use(visitor, vigil);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A coal held to a fire one knows carries an ember away. */
    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (EmberItem.carries(stack, level)) {
            if (level.isClientSide) {
                // The server knows whether they take one or sit down.
                return ItemInteractionResult.CONSUME;
            }
            if (player instanceof ServerPlayer visitor
                    && level.getBlockEntity(pos) instanceof VigilEntity vigil
                    && Visits.takeEmber(visitor, hand, vigil)) {
                return ItemInteractionResult.SUCCESS;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Nobody sees it crack under a hand that can't take it. */
    @Override
    protected float getDestroyProgress(
            BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof VigilEntity vigil && !vigil.mayTake(player)
                ? 0
                : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(STANCE) != Stance.OUT && random.nextInt(10) == 0) {
            level.playLocalSound(
                    pos,
                    SoundEvents.CAMPFIRE_CRACKLE,
                    SoundSource.BLOCKS,
                    0.5F + random.nextFloat() * 0.5F,
                    0.6F + random.nextFloat() * 0.6F,
                    false);
        }
    }

    // What every block has

    @Override
    protected MapCodec<Vigil> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VigilEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STANCE, MOVING);
    }

    @Override
    protected VoxelShape getShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
