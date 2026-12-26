package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.impl.body.BodyChannel;
import io.github.virtuouz.slop.combat.impl.body.OwnHands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/** The own hands while the whole body does what a mod says. The view itself never moves. */
final class OwnBody {
    // So far down a hand is out of sight, in blocks.
    private static final float OUT = 1;

    private OwnBody() {}

    /** How far the hands with their weapons have made way, 0 to 1. The others come only then. */
    static float sunk(AbstractClientPlayer player, float partial) {
        Bodies.Shown shown = Bodies.of(player, partial);
        return shown == null || player.isUsingItem() || player.isScoping()
                ? 0
                : Math.min(1, 2 * shown.amount());
    }

    static void render(
            AbstractClientPlayer player,
            float partial,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        Bodies.Shown shown = Bodies.of(player, partial);
        if (shown == null || player.isInvisible()) {
            return;
        }
        double[] pose = shown.pose();
        int side = Bodies.side(player);
        OwnHands hands = OwnHands.of(pose, side, Bodies.slim(player));
        HumanoidArm main = player.getMainArm();
        poseStack.pushPose();
        poseStack.translate(0, -OUT * (2 - 2 * shown.amount()), 0);
        FirstPerson.arm(player, hands.main(), main, poseStack, buffers, light);
        FirstPerson.arm(player, hands.other(), main.getOpposite(), poseStack, buffers, light);
        ItemStack stack = player.getMainHandItem();
        float size = (float) Math.clamp(pose[BodyChannel.VIEW_ITEM.at()], 0.0, 1.0);
        if (size > 0.01F && !stack.isEmpty() && Bodies.points(player, stack)) {
            item(player, stack, hands, size, main == HumanoidArm.LEFT, poseStack, buffers, light);
        }
        poseStack.popPose();
    }

    private static void item(
            AbstractClientPlayer player,
            ItemStack stack,
            OwnHands hands,
            float size,
            boolean left,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        ItemDisplayContext context =
                left
                        ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        ItemDisplayContext outside =
                left
                        ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                        : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        float length =
                Math.min(
                        FirstPerson.ONE_HANDED * ItemGrip.of(player, stack, outside, left).length(),
                        FirstPerson.LONGEST);
        float scale = size * length / item.length();
        Vector3f grip = hands.main().fist();
        poseStack.pushPose();
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(item.turn(hands.blade(), hands.flat()));
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-item.grip().x, -item.grip().y, -item.grip().z);
        Minecraft.getInstance()
                .gameRenderer
                .itemInHandRenderer
                .renderItem(player, stack, context, left, poseStack, buffers, light);
        poseStack.popPose();
    }
}
