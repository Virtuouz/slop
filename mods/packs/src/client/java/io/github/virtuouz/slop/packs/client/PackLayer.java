package io.github.virtuouz.slop.packs.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.packs.client.PackModel.Fit;
import io.github.virtuouz.slop.packs.impl.Messages;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** Draws the pack on a player's back. */
final class PackLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    // The back of a head with a helmet: how far behind the neck, and how high.
    private static final float BEHIND = 5;
    private static final float HIGH = 9;
    private static final float NECK = 24;
    private static final float MOST_LEAN = 0.45F;

    // Those who sit have less room below: this is about where the seat ends.
    private static final float SEAT = 9;

    private PackLayer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    static void register() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (type, renderer, helper, context) -> {
                    if (renderer instanceof PlayerRenderer player) {
                        helper.register(new PackLayer(player));
                    }
                });
        // It would hang through the pack.
        LivingEntityFeatureRenderEvents.ALLOW_CAPE_RENDER.register(
                player -> SeenPacks.on(player) == null);
    }

    private static Fit fit(AbstractClientPlayer wearer) {
        ItemStack chest = wearer.getItemBySlot(EquipmentSlot.CHEST);
        return chest.isEmpty()
                ? Fit.PLAIN
                : chest.getItem() instanceof ElytraItem ? Fit.WINGS : Fit.ARMOR;
    }

    @Override
    public void render(
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            AbstractClientPlayer wearer,
            float walked,
            float walking,
            float partialTick,
            float age,
            float headYaw,
            float headPitch) {
        SeenPacks.Seen seen = SeenPacks.on(wearer);
        PackModels.Look look = seen == null ? null : PackModels.get(seen.kind());
        if (look == null) {
            return;
        }
        PackModel model = look.model();
        Fit fit = fit(wearer);
        int detail = ClientSettings.get().detailBlocks();
        boolean near =
                wearer.distanceToSqr(
                                Minecraft.getInstance()
                                        .gameRenderer
                                        .getMainCamera()
                                        .getPosition())
                        < detail * detail;
        // Not in the inventory, and not when a shader looks from the sun: both draw without
        // perspective.
        boolean fromCamera = RenderSystem.getProjectionMatrix().m33() == 0;
        VertexConsumer out = buffers.getBuffer(look.type());

        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        PackModel.Group straps = model.straps(fit);
        if (straps != null) {
            PackModel.draw(straps, near, pose.last(), out, light, fromCamera);
        }
        pose.translate(0, 0, model.back(fit) - model.back(Fit.PLAIN));
        if (seen.small()) {
            float size = Messages.shared().shown().smallPercent() / 100F;
            Vector3f hold = model.hold();
            pose.translate(hold.x, hold.y, hold.z);
            pose.scale(size, size, size);
            pose.translate(-hold.x, -hold.y, -hold.z);
        } else {
            makeRoom(pose, model, fit, wearer);
        }
        float step = Mth.cos(walked * 0.6662F) * Math.min(walking, 1);
        float breath = Mth.sin(age * 0.067F + wearer.getId());
        for (PackModel.Group group : model.pack()) {
            float forth = group.sway()[0];
            float aside = group.sway()[1];
            boolean swings = near && (forth != 0 || aside != 0);
            if (swings) {
                Vector3f pivot = group.pivot();
                pose.pushPose();
                pose.translate(pivot.x, pivot.y, pivot.z);
                // Only away from the back.
                pose.mulPose(
                        Axis.XP.rotation(forth * (Math.abs(step) * 0.3F + breath * 0.02F + 0.02F)));
                pose.mulPose(Axis.ZP.rotation(aside * (step * 0.3F + breath * 0.02F)));
                pose.translate(-pivot.x, -pivot.y, -pivot.z);
            }
            PackModel.draw(group, near, pose.last(), out, light, fromCamera);
            if (swings) {
                pose.popPose();
            }
        }
        pose.popPose();
    }

    /** A tall pack leans back from a head that looks up, and a long one moves up from a seat. */
    private void makeRoom(
            PoseStack pose, PackModel model, Fit fit, AbstractClientPlayer wearer) {
        float up = getParentModel().body.xRot - getParentModel().head.xRot;
        float lean = 0;
        if (model.near() > 0 && up > 0) {
            float front = model.near() + (model.back(fit) - model.back(Fit.PLAIN)) * 16;
            float reach = BEHIND * Mth.cos(up) + HIGH * Mth.sin(up) - front;
            float height = NECK + HIGH * Mth.cos(up) - BEHIND * Mth.sin(up) - model.low();
            lean = Mth.clamp((float) Mth.atan2(reach, height), 0, MOST_LEAN);
        }
        float lift = wearer.isPassenger() ? Math.max(0, SEAT - model.low()) / 16 : 0;
        if (lean > 0 || lift > 0) {
            float foot = (NECK - model.low()) / 16;
            pose.translate(0, foot - lift, model.back(Fit.PLAIN));
            pose.mulPose(Axis.XP.rotation(-lean));
            pose.translate(0, -foot, -model.back(Fit.PLAIN));
        }
    }
}
