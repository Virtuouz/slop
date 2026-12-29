package io.github.virtuouz.slop.blocks;

import java.util.function.Supplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

public final class BlocksClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SlopBlocks.PLANTS
                .values()
                .forEach(
                        block -> BlockRenderLayerMap.INSTANCE.putBlock(block, RenderType.cutout()));
        ModelLoadingPlugin.register(plugin ->
                plugin.modifyModelAfterBake()
                        .register((model, context) -> {
                            var id = context.topLevelId();
                            if (model == null
                                    || id == null
                                    || !SlopBlocks.PLANTS.containsKey(id.id())
                                    || id.variant().equals("inventory")) return model;
                            var renderer = RendererAccess.INSTANCE.getRenderer();
                            return renderer == null
                                    ? model
                                    : new Glow(
                                            model,
                                            renderer.materialFinder()
                                                    .emissive(true)
                                                    .disableDiffuse(true)
                                                    .find());
                        }));
    }

    private static final class Glow extends ForwardingBakedModel {
        private final RenderMaterial glow;

        Glow(BakedModel base, RenderMaterial glow) {
            super(base);
            this.glow = glow;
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
            // A separate cutout with tint index 1 carries just the luminous pixels.
            context.pushTransform(quad -> {
                if (quad.colorIndex() == 1) quad.colorIndex(-1).material(glow);
                return true;
            });
            try {
                super.emitBlockQuads(level, state, pos, random, context);
            } finally {
                context.popTransform();
            }
        }
    }
}
