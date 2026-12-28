package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.metals.SlopMetals;
import java.util.Arrays;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An ore lies in the game's own rock, whatever resource pack that comes from. Its picture stains
 * and shades the rock with pixels that let it shine through, while the rock itself stays solid.
 * Which faces are the ore is said by the model: those with {@link #ORE} as their tint index.
 */
final class OreLook extends ForwardingBakedModel {
    private static final int ORE = 1;

    private final RenderMaterial clear;

    private OreLook(BakedModel model, RenderMaterial clear) {
        wrapped = model;
        this.clear = clear;
    }

    static void register() {
        ModelLoadingPlugin.register(plugin ->
                plugin.modifyModelAfterBake()
                        .register((model, context) -> {
                            ResourceLocation id =
                                    context.resourceId() != null
                                            ? context.resourceId()
                                            : context.topLevelId().id();
                            Renderer renderer = RendererAccess.INSTANCE.getRenderer();
                            if (model == null
                                    || renderer == null
                                    || !id.getNamespace().equals(SlopMetals.MOD_ID)
                                    || !(id.getPath().startsWith("block/")
                                            || id.getPath().endsWith("_ore"))
                                    || !hasOre(model)) {
                                return model;
                            }
                            return new OreLook(
                                    model,
                                    renderer.materialFinder()
                                            .blendMode(BlendMode.TRANSLUCENT)
                                            .find());
                        }));
    }

    private static boolean hasOre(BakedModel model) {
        // The variants of a block are wrapped one by one, so what chooses between them needs
        // nothing.
        return model.isVanillaAdapter()
                && Stream.concat(Stream.of((Direction) null), Arrays.stream(Direction.values()))
                        .flatMap(
                                side -> model.getQuads(null, side, RandomSource.create(0)).stream())
                        .anyMatch(quad -> quad.getTintIndex() == ORE);
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(
            BlockAndTintGetter level,
            BlockState state,
            BlockPos pos,
            Supplier<RandomSource> random,
            RenderContext context) {
        letThrough(context);
        super.emitBlockQuads(level, state, pos, random, context);
        context.popTransform();
    }

    @Override
    public void emitItemQuads(
            ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
        letThrough(context);
        super.emitItemQuads(stack, random, context);
        context.popTransform();
    }

    private void letThrough(RenderContext context) {
        context.pushTransform(quad -> {
            if (quad.colorIndex() == ORE) {
                quad.material(clear).colorIndex(-1);
            }
            return true;
        });
    }
}
