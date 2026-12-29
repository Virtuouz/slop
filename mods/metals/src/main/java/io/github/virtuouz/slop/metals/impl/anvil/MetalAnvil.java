package io.github.virtuouz.slop.metals.impl.anvil;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An anvil that does all the game's own does, and never wears out. What it can shape says {@link
 * Anvils}.
 */
public final class MetalAnvil extends AnvilBlock {
    /** A bound stump, a waist, and the face with its horn. */
    public static final MetalAnvil STEEL =
            new MetalAnvil(
                    MapColor.COLOR_GRAY,
                    new double[] {2, 0, 2, 14, 6, 14},
                    new double[] {4, 6, 1.5, 12, 13, 13},
                    new double[] {4, 13, 0, 12, 16, 16});

    /** A block of stone, and on it one block of metal on another. */
    public static final MetalAnvil NETHERITE =
            new MetalAnvil(
                    MapColor.COLOR_BLACK,
                    new double[] {0, 0, 0, 16, 3, 16},
                    new double[] {2, 3, 0.5, 14, 11.5, 15.5},
                    new double[] {2, 11.5, 0, 14, 16, 16});

    // The shapes follow the models, for a face that lies north to south and one east to west. The
    // chains and whatever sticks out past the block are left out.
    private final VoxelShape alongZ;
    private final VoxelShape alongX;

    private MetalAnvil(BlockBehaviour.Properties properties, double[]... boxes) {
        super(properties);
        VoxelShape z = Shapes.empty();
        VoxelShape x = Shapes.empty();
        for (double[] b : boxes) {
            z = Shapes.or(z, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
            x = Shapes.or(x, Block.box(b[2], b[1], b[0], b[5], b[4], b[3]));
        }
        alongZ = z;
        alongX = x;
    }

    private MetalAnvil(MapColor color, double[]... boxes) {
        this(
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .requiresCorrectToolForDrops()
                        .strength(5, 1200)
                        .sound(SoundType.ANVIL)
                        .pushReaction(PushReaction.BLOCK),
                boxes);
    }

    @Override
    protected VoxelShape getShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? alongX : alongZ;
    }

    // Nothing reads anvils from data. The game asks for a codec all the same.
    @Override
    public MapCodec<AnvilBlock> codec() {
        return MapCodec.unit(this);
    }
}
