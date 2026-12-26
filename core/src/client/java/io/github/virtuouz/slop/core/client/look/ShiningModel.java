package io.github.virtuouz.slop.core.client.look;

import java.util.List;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.MeshBuilder;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.model.ModelHelper;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block with faces that shine in the dark, such as the flame in a lamp. They may have holes, too.
 * It lights nothing around it.
 */
final class ShiningModel extends ForwardingBakedModel {
    private final Mesh mesh;

    ShiningModel(BakedModel model, List<ResourceLocation> shines, Renderer renderer) {
        super(model);
        RenderMaterial plain = renderer.materialFinder().find();
        RenderMaterial shining =
                renderer.materialFinder()
                        .emissive(true)
                        .disableDiffuse(true)
                        .ambientOcclusion(TriState.FALSE)
                        .blendMode(BlendMode.CUTOUT)
                        .find();
        MeshBuilder builder = renderer.meshBuilder();
        for (int i = 0; i <= ModelHelper.NULL_FACE_ID; i++) {
            Direction side = ModelHelper.faceFromIndex(i);
            for (BakedQuad quad : model.getQuads(null, side, RandomSource.create(0))) {
                boolean shine = shines.contains(quad.getSprite().contents().name());
                builder.getEmitter().fromVanilla(quad, shine ? shining : plain, side).emit();
            }
        }
        mesh = builder.build();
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
        mesh.outputTo(context.getEmitter());
    }

    @Override
    public void emitItemQuads(
            ItemStack stack, Supplier<RandomSource> random, RenderContext context) {
        mesh.outputTo(context.getEmitter());
    }
}
