package io.github.virtuouz.slop.packs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.packs.SlopPacks;
import io.github.virtuouz.slop.packs.impl.PackItem;
import io.github.virtuouz.slop.packs.impl.PackItems;
import io.github.virtuouz.slop.packs.impl.PackKind;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** The pack itself in the hand, on the ground and in a frame, and its picture in slots. */
final class PackItemRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
    private PackItemRenderer() {}

    static void register() {
        ModelLoadingPlugin.register(
                context -> PackKind.ALL.forEach(kind -> context.addModels(icon(kind))));
        PackItemRenderer renderer = new PackItemRenderer();
        for (PackKind kind : PackKind.ALL) {
            BuiltinItemRendererRegistry.INSTANCE.register(PackItems.item(kind), renderer);
        }
    }

    private static ResourceLocation icon(PackKind kind) {
        return SlopPacks.id("item/" + kind.id() + "_pack_icon");
    }

    @Override
    public void render(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!(stack.getItem() instanceof PackItem item)) {
            return;
        }
        if (context == ItemDisplayContext.GUI) {
            picture(stack, item.kind(), pose, buffers, light, overlay);
            return;
        }
        PackModels.Look look = PackModels.get(item.kind());
        if (look == null) {
            return;
        }
        PackModel model = look.model();
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        // The game's bodies hang head down. The longer side fills the block.
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        float size = 1 / model.size();
        pose.scale(size, size, size);
        Vector3f middle = model.middle();
        pose.translate(-middle.x, -middle.y, -middle.z);
        VertexConsumer out = buffers.getBuffer(look.type());
        for (PackModel.Group group : model.pack()) {
            PackModel.draw(group, true, pose.last(), out, light, false);
        }
        pose.popPose();
    }

    private static void picture(
            ItemStack stack,
            PackKind kind,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(icon(kind));
        if (model == null) {
            return;
        }
        VertexConsumer out =
                ItemRenderer.getFoilBufferDirect(
                        buffers, Sheets.cutoutBlockSheet(), true, stack.hasFoil());
        for (BakedQuad quad : model.getQuads(null, null, RandomSource.create())) {
            out.putBulkData(pose.last(), quad, 1, 1, 1, 1, light, overlay);
        }
    }
}
