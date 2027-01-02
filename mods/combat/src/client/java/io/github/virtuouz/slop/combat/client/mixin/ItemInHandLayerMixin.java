package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.anchor.AnchorLinks;
import io.github.virtuouz.slop.combat.client.pose.BowMotion;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.client.pose.ThirdPerson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerMixin {
    /**
     * A weapon that is out of the hand is drawn where it is, and a bow that is drawn where its
     * archer holds it.
     */
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void slop_combat$elsewhere(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (io.github.virtuouz.slop.combat.impl.weapon.Torn.hidden(
                entity,
                arm == entity.getMainArm()
                        ? net.minecraft.world.entity.EquipmentSlot.MAINHAND
                        : net.minecraft.world.entity.EquipmentSlot.OFFHAND)) {
            info.cancel();
            return;
        }
        if (entity instanceof Player p
                && arm == p.getMainArm()
                && ((RenderLayer<?, ?>) (Object) this).getParentModel()
                        instanceof PlayerModel<?> model) {
            var chain = io.github.virtuouz.slop.combat.client.pose.DrawnChain.of(p);
            if (chain != null) chain.arm(p, model, poseStack, buffers);
        }
        if (entity instanceof Player player
                && arm == player.getMainArm()
                && AnchorLinks.owns(stack)
                && ((RenderLayer<?, ?>) (Object) this).getParentModel()
                        instanceof PlayerModel<?> model) {
            AnchorLinks.draw(player, model, stack, poseStack, buffers, light);
            info.cancel();
            return;
        }
        if (entity instanceof Player owner
                && arm == owner.getMainArm()
                && io.github.virtuouz.slop.combat.client.effect.DartLine.equipped(owner)
                && ((RenderLayer<?, ?>) (Object) this).getParentModel()
                        instanceof PlayerModel<?> model) {
            io.github.virtuouz.slop.combat.client.effect.DartLine.capture(owner, model, poseStack);
            info.cancel();
            return;
        }
        if (entity instanceof Player player
                && MovePoses.isLoose(player, arm == player.getMainArm())) {
            info.cancel();
        } else if (BowMotion.held(entity, stack, arm, poseStack, buffers, light)) {
            info.cancel();
        }
    }

    @Inject(
            method = "renderArmWithItem",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void slop_combat$blade(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof PlayerModel<?> model) {
            ThirdPerson.holdItem(
                    model,
                    entity,
                    stack,
                    context,
                    arm,
                    poseStack,
                    buffers,
                    Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            io.github.virtuouz.slop.combat.client.effect.HarpoonLine.item(
                    entity, stack, context, arm == HumanoidArm.LEFT, poseStack);
        }
    }
}
