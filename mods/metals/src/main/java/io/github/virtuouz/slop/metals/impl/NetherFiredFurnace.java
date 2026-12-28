package io.github.virtuouz.slop.metals.impl;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.metals.SlopMetals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

/** Melts what a blast furnace does, and as the only one what lies beyond diamond. */
public final class NetherFiredFurnace extends AbstractFurnaceBlock {
    private static final MapCodec<NetherFiredFurnace> CODEC = simpleCodec(NetherFiredFurnace::new);

    /** Burns far longer here than it does elsewhere, if it does at all. */
    public static final TagKey<Item> FUELS =
            TagKey.create(Registries.ITEM, SlopMetals.id("nether_fuels"));

    public static final NetherFiredFurnace BLOCK =
            new NetherFiredFurnace(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.NETHER)
                            .instrument(NoteBlockInstrument.BASEDRUM)
                            .requiresCorrectToolForDrops()
                            .strength(3.5F)
                            .sound(SoundType.NETHER_BRICKS)
                            .noOcclusion()
                            .lightLevel(state -> state.getValue(LIT) ? 13 : 0));
    static final BlockEntityType<NetherFiredEntity> ENTITY =
            BlockEntityType.Builder.of(NetherFiredEntity::new, BLOCK).build();

    private NetherFiredFurnace(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<NetherFiredFurnace> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NetherFiredEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return createFurnaceTicker(level, type, ENTITY);
    }

    @Override
    protected void openContainer(Level level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof NetherFiredEntity furnace) {
            player.openMenu(furnace);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        if (random.nextInt(10) == 0) {
            level.playLocalSound(
                    x,
                    pos.getY(),
                    z,
                    SoundEvents.BLASTFURNACE_FIRE_CRACKLE,
                    SoundSource.BLOCKS,
                    1,
                    0.7F,
                    false);
        }
        // The fire burns behind the bars, and its smoke leaves through the flue.
        Direction front = state.getValue(FACING);
        double aside = random.nextDouble() * 0.44 - 0.22;
        level.addParticle(
                ParticleTypes.SMALL_FLAME,
                x + front.getStepX() * 0.24 + front.getStepZ() * aside,
                pos.getY() + 0.24 + random.nextDouble() * 0.2,
                z + front.getStepZ() * 0.24 + front.getStepX() * aside,
                0,
                0,
                0);
        level.addParticle(
                ParticleTypes.SMOKE,
                x + random.nextDouble() * 0.2 - 0.1,
                pos.getY() + 1.15,
                z + random.nextDouble() * 0.2 - 0.1,
                0,
                0.03,
                0);
    }
}
