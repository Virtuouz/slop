package io.github.virtuouz.slop.magic.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.magic.client.SpellPainters;
import io.github.virtuouz.slop.magic.impl.Focus;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.ForceStaff;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Both views pass the hand's pose here. Only the root moves with it, the fork points ahead. */
@Mixin(ItemInHandRenderer.class)
abstract class WandMixin {
    // Only swap the display side. Client and server inventory hands stay unchanged.
    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
    private InteractionHand slop_magic$staffSide(InteractionHand hand) {
        var player = Minecraft.getInstance().player;
        if (player == null
                || player.getMainArm() != HumanoidArm.RIGHT
                || !ForceStaff.isForceStaff(player.getMainHandItem())) return hand;
        return hand == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND
                : InteractionHand.MAIN_HAND;
    }

    @Shadow
    private void renderPlayerArm(
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            float lowered,
            float swing,
            HumanoidArm arm) {}

    @Inject(method = "renderHandsWithItems", at = @At("TAIL"))
    private void slop_magic$hand(
            float partial,
            PoseStack poses,
            MultiBufferSource.BufferSource buffers,
            LocalPlayer player,
            int light,
            CallbackInfo ci) {
        if (SpellPainters.gathering(player)
                && player.getOffhandItem().isEmpty()
                && !player.isInvisible()) {
            poses.pushPose();
            renderPlayerArm(
                    poses,
                    buffers,
                    light,
                    0,
                    0,
                    ForceStaff.isForceStaff(player.getMainHandItem())
                            ? HumanoidArm.RIGHT
                            : player.getMainArm().getOpposite());
            poses.popPose();
        }
    }

    @Inject(method = "renderItem", at = @At("TAIL"))
    private void slop_magic$tongue(
            LivingEntity holder,
            ItemStack stack,
            ItemDisplayContext display,
            boolean left,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (!stack.is(MagicItems.WAND) && !(stack.getItem() instanceof Focus)) return;
        var frame = SpellPainters.onWand(holder);
        if (frame == null) return;
        var model =
                Minecraft.getInstance()
                        .getItemRenderer()
                        .getModel(
                                stack, holder.level(), holder, holder.getId() + display.ordinal());
        poses.pushPose();
        model.getTransforms().getTransform(display).apply(left, poses);
        // The center of the wand's stone, measured from the middle of the model.
        Vec3 root = new Vec3(poses.last().pose().transformPosition(new Vector3f(.25F, .25F, 0)));
        poses.popPose();
        SpellPainters.drawWand(
                new Facets(buffers, new PoseStack().last(), Vec3.ZERO),
                frame,
                root,
                display.firstPerson());
    }
}
