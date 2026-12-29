package io.github.virtuouz.slop.vigils.client.fire;

import io.github.virtuouz.slop.vigils.fire.Vigil;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

/** Everything about how a campfire looks. */
public final class Fireside {
    private Fireside() {}

    public static void register() {
        StandingKeeper.register();
        FlamePicture.register();
        EmberLook.register();
        Spark.register();
        BlockRenderLayerMap.INSTANCE.putBlock(Vigil.BLOCK, RenderType.cutout());
        BlockEntityRenderers.register(Vigil.ENTITY, context -> new FireRenderer());
        BuiltinItemRendererRegistry.INSTANCE.register(Vigil.ITEM, new FireItem());
    }
}
