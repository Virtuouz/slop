package io.github.virtuouz.slop.bosses.client;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.celophane.SkyShard;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The shard of the sky is flat in menus, where its picture shows both of its sides, and a piece of
 * glass with a day side and a night side everywhere else. There it has the light of its own sky.
 */
final class SkyShardLook extends ForwardingBakedModel {
    private static final ResourceLocation SOLID = SlopBosses.id("item/sky_shard_solid");

    private final BakedModel flat;

    private SkyShardLook(BakedModel flat, BakedModel solid) {
        this.flat = flat;
        wrapped = solid;
    }

    static void register() {
        ModelResourceLocation item = ModelResourceLocation.inventory(SkyShard.ID);
        ModelLoadingPlugin.register(plugin -> {
            plugin.addModels(SOLID);
            plugin.modifyModelAfterBake()
                    .register((model, context) -> {
                        if (model == null || !item.equals(context.topLevelId())) {
                            return model;
                        }
                        BakedModel solid = context.baker().bake(SOLID, BlockModelRotation.X0_Y0);
                        return solid == null ? model : new SkyShardLook(model, solid);
                    });
        });
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitItemQuads(
            ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
        if (context.itemTransformationMode() == ItemDisplayContext.GUI) {
            flat.emitItemQuads(stack, random, context);
            return;
        }
        RenderMaterial glowing = glowing();
        var quads = context.getEmitter();
        for (BakedQuad quad : wrapped.getQuads(null, null, random.get())) {
            quads.fromVanilla(quad, glowing, null).emit();
        }
        for (Direction side : Direction.values()) {
            for (BakedQuad quad : wrapped.getQuads(null, side, random.get())) {
                quads.fromVanilla(quad, glowing, side).emit();
            }
        }
    }

    @Nullable
    private static RenderMaterial glowing() {
        Renderer renderer = RendererAccess.INSTANCE.getRenderer();
        return renderer == null
                ? null
                : renderer.materialFinder()
                        .emissive(true)
                        .disableDiffuse(true)
                        .ambientOcclusion(TriState.FALSE)
                        .find();
    }
}
