package io.github.virtuouz.slop.metals.impl.anvil;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * An anvil that does all the game's own does, and never wears out. What it can shape says {@link
 * Anvils}.
 */
public final class MetalAnvil extends AnvilBlock {
    private static final MapCodec<AnvilBlock> CODEC = simpleCodec(MetalAnvil::new);

    public static final MetalAnvil STEEL = new MetalAnvil(MapColor.COLOR_GRAY);
    public static final MetalAnvil NETHERITE = new MetalAnvil(MapColor.COLOR_BLACK);

    private MetalAnvil(BlockBehaviour.Properties properties) {
        super(properties);
    }

    private MetalAnvil(MapColor color) {
        this(
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .requiresCorrectToolForDrops()
                        .strength(5, 1200)
                        .sound(SoundType.ANVIL)
                        .pushReaction(PushReaction.BLOCK));
    }

    @Override
    public MapCodec<AnvilBlock> codec() {
        return CODEC;
    }
}
