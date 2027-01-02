package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.OwnArm;
import io.github.virtuouz.slop.combat.impl.pose.OwnView;
import io.github.virtuouz.slop.combat.impl.pose.RollPose;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The hands in one's own view. Only they move: the view is never turned or tilted, which is what
 * makes people sick.
 */
public final class FirstPerson {
    // Where vanilla holds an item at rest.
    private static final Vector3f REST = new Vector3f(0.56F, -0.52F, -0.72F);

    // A weapon with drawn animations is this large next to the same one in the hand of someone
    // else: as vanilla shows it, or larger with both hands on it, which are held further away. It
    // is never longer than that many blocks.
    static final float ONE_HANDED = 0.8F;
    private static final float TWO_HANDED = 1.18F;
    static final float LONGEST = 1.6F;

    private FirstPerson() {}

    /** Vanilla's drawing of a bare arm, rising from below as {@code lowered} goes to 0. */
    @FunctionalInterface
    public interface Arm {
        void draw(float lowered, HumanoidArm side);
    }

    /** The hands as a mod says through {@code BodyMoves}, or whatever else they do. */
    public static void render(
            AbstractClientPlayer player,
            float partialTick,
            InteractionHand hand,
            ItemStack stack,
            float lowered,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            Arm bareArm,
            Runnable vanilla) {
        if (BowMotion.own(
                player, hand, stack, lowered, partialTick, poseStack, buffers, light, vanilla)) {
            return;
        }
        float sunk = OwnBody.sunk(player, partialTick);
        if (sunk < 1) {
            poseStack.pushPose();
            poseStack.translate(0, -sunk, 0);
            weapons(
                    player,
                    partialTick,
                    hand,
                    stack,
                    lowered,
                    poseStack,
                    buffers,
                    light,
                    bareArm,
                    vanilla);
            poseStack.popPose();
        } else if (hand == InteractionHand.MAIN_HAND) {
            OwnBody.render(player, partialTick, poseStack, buffers, light);
        }
    }

    private static void weapons(
            AbstractClientPlayer player,
            float partialTick,
            InteractionHand hand,
            ItemStack stack,
            float lowered,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            Arm bareArm,
            Runnable vanilla) {
        boolean shield =
                player.getOffhandItem().is(Items.SHIELD)
                        && (hand == InteractionHand.MAIN_HAND || stack.is(Items.SHIELD));
        if (OwnMoves.render(
                player, partialTick, hand, stack, shield, lowered, poseStack, buffers, light)) {
            return;
        }
        PlayerPoses.Shown shown = PlayerPoses.of(player, partialTick);
        if (shown == null || player.isScoping()) {
            vanilla.run();
            return;
        }
        boolean main = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        poseStack.pushPose();
        PlayerPoses.Body body = shown.body();
        boolean both = body != null && body.holding() == Holding.BOTH;
        boolean bare = !main && stack.isEmpty() && !player.isInvisible() && !both;
        if (shown.roll() >= 0 && bare) {
            // The other hand comes up and reaches for the ground, toward the middle.
            float duck = (float) RollPose.duck(shown.roll());
            int side = arm == HumanoidArm.RIGHT ? 1 : -1;
            if (body != null) {
                boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
                arm(player, OwnView.reaching(duck, side, slim), arm, poseStack, buffers, light);
            } else {
                poseStack.translate(-side * 0.2F * duck, 0.14F * duck, 0);
                bareArm.draw(1 - duck, arm);
            }
        } else if (shown.roll() >= 0) {
            roll(player, partialTick, shown, arm, poseStack);
        }
        Frame frame = main ? shown.frame() : shown.off();
        boolean drawn = body != null && (main || body.holding() == Holding.PAIR);
        if (drawn && posable(player, hand, stack)) {
            // Until the new weapon comes up, the game still lowers the last one.
            boolean last = stack.getItem() != player.getItemInHand(hand).getItem();
            float down = last || !main ? lowered : (float) body.lowered();
            poseStack.translate(0, -0.7F * down, 0);
            drawn(player, stack, body, shown.flash(), main, arm, poseStack, buffers, light);
        } else if (frame != null && posable(player, hand, stack)) {
            weapon(player, stack, frame, lowered, shown.flash(), arm, poseStack, buffers, light);
        } else {
            vanilla.run();
            if (shown.flash() > 0 && posable(player, hand, stack)) {
                boolean left = arm == HumanoidArm.LEFT;
                ItemDisplayContext context =
                        left
                                ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                                : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
                poseStack.translate(left ? -REST.x : REST.x, REST.y - .6F * lowered, REST.z);
                Flash.held(
                        poseStack,
                        buffers,
                        ItemGrip.of(player, stack, context, left),
                        .34F,
                        shown.flash());
            }
        }
        poseStack.popPose();
    }

    /** Items with a picture of their own for being used keep vanilla's movement. */
    private static boolean posable(
            AbstractClientPlayer player, InteractionHand hand, ItemStack stack) {
        return !stack.isEmpty()
                && !stack.is(Items.FILLED_MAP)
                && !(stack.getItem() instanceof CrossbowItem)
                && !(player.isUsingItem() && player.getUsedItemHand() == hand)
                && !player.isAutoSpinAttack();
    }

    private static void roll(
            AbstractClientPlayer player,
            float partialTick,
            PlayerPoses.Shown shown,
            HumanoidArm arm,
            PoseStack poseStack) {
        float duck = (float) RollPose.duck(shown.roll());
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        // How much of the roll goes to the right.
        double yaw = Math.toRadians(player.getViewYRot(partialTick));
        float right = (float) (-shown.rollX() * Math.cos(yaw) - shown.rollZ() * Math.sin(yaw));
        poseStack.translate((right * 0.14F - side * 0.2F) * duck, -0.05F * duck, 0);
        poseStack.translate(side * REST.x, REST.y, REST.z);
        // Mostly in the plane of the screen, so that the weapon isn't seen edge-on.
        poseStack.mulPose(Axis.ZP.rotationDegrees((side * 75 - right * 25) * duck));
        poseStack.mulPose(Axis.XP.rotationDegrees(-22 * duck));
        poseStack.translate(-side * REST.x, -REST.y, -REST.z);
    }

    private static void weapon(
            AbstractClientPlayer player,
            ItemStack stack,
            Frame frame,
            float lowered,
            double flash,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        boolean left = arm == HumanoidArm.LEFT;
        float side = left ? -1 : 1;
        ItemDisplayContext context =
                left
                        ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        float weight = (float) frame.weight();
        // The game lowers the item after an attack. What shows of its pose does as well.
        Vector3f rest =
                new Vector3f(side * REST.x, REST.y - 0.6F * lowered, REST.z).add(item.grip());
        Vector3f grip = rest.lerp(ItemGrip.vector(frame.hand(), side, 1, -1), weight);
        Vector3f blade = ItemGrip.vector(frame.blade(), side, 1, -1);
        Quaternionf turn =
                new Quaternionf()
                        .slerp(
                                item.turn(blade, ItemGrip.vector(frame.face(), side, 1, -1)),
                                weight);
        poseStack.pushPose();
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(turn);
        poseStack.translate(-item.grip().x, -item.grip().y, -item.grip().z);
        Minecraft.getInstance()
                .gameRenderer
                .itemInHandRenderer
                .renderItem(player, stack, context, left, poseStack, buffers, light);
        poseStack.popPose();
        if (flash > 0) {
            Vector3f at = blade.mul((float) Frame.BLADE * 0.6F).add(grip);
            Flash.draw(poseStack, buffers, at, 0.34F, (float) flash);
        }
    }

    /** A weapon with drawn animations, and the arm or arms that hold it. */
    private static void drawn(
            AbstractClientPlayer player,
            ItemStack stack,
            PlayerPoses.Body body,
            double flash,
            boolean main,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        boolean left = arm == HumanoidArm.LEFT;
        ItemDisplayContext context =
                left
                        ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        float larger = body.holding() == Holding.BOTH ? TWO_HANDED : ONE_HANDED;
        float usual = Math.min(larger * outside(player, stack, left), LONGEST);
        var fit = OwnView.Fit.of(body.pose());
        float length = body.holding() == Holding.BOTH && fit.length() > 0 ? fit.length() : usual;
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        OwnView view = OwnView.of(body.pose(), side, length, body.holding(), slim);
        OwnView.Held held = main ? view.main() : view.other();
        if (!player.isInvisible()) {
            arm(player, held.arm(), arm, poseStack, buffers, light);
            if (body.holding() == Holding.BOTH) {
                arm(player, view.other().arm(), arm.getOpposite(), poseStack, buffers, light);
            }
        }
        Vector3f grip = held.grip();
        float scale = length / item.length();
        item(
                player,
                stack,
                context,
                item,
                grip,
                held.blade(),
                held.flat(),
                scale,
                left,
                poseStack,
                buffers,
                light,
                at ->
                        PlayerPoses.trail(
                                player,
                                main,
                                true,
                                item,
                                at,
                                buffers,
                                sample -> {
                                    OwnView moment =
                                            OwnView.of(
                                                    sample.pose(),
                                                    side,
                                                    length,
                                                    body.holding(),
                                                    slim);
                                    OwnView.Held weapon = main ? moment.main() : moment.other();
                                    return new Matrix4f()
                                            .translation(weapon.grip())
                                            .rotate(item.turn(weapon.blade(), weapon.flat()))
                                            .scale(scale)
                                            .translate(
                                                    -item.grip().x, -item.grip().y, -item.grip().z);
                                }));
        if (flash > 0) {
            Vector3f spot = new Vector3f(held.blade()).mul(0.6F * length).add(grip);
            Flash.draw(poseStack, buffers, spot, 0.34F, (float) flash);
        }
    }

    /** As long as it really is, whatever its model says about one's own view. */
    static float outside(AbstractClientPlayer player, ItemStack stack, boolean left) {
        ItemDisplayContext context =
                left
                        ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                        : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        return ItemGrip.of(player, stack, context, left).length();
    }

    /** How long a weapon is in the own view, by whether both hands are on it. */
    static float length(AbstractClientPlayer player, ItemStack stack, boolean left) {
        return fit(player, stack, left).length();
    }

    static OwnView.Fit fit(AbstractClientPlayer player, ItemStack stack, boolean left) {
        Animations.Held held = Animations.of(player);
        boolean both = held != null && held.holding() == Holding.BOTH;
        if (both) {
            var fit = OwnView.Fit.of(held.set().ready());
            if (fit.length() > 0) return fit;
        }
        float length =
                Math.min((both ? TWO_HANDED : ONE_HANDED) * outside(player, stack, left), LONGEST);
        return new OwnView.Fit(length, 0, length * .8F);
    }

    /**
     * A weapon with its grip at a place, pointing and facing as asked.
     *
     * @param trail draws what it leaves behind, given where the weapon is
     */
    static void item(
            AbstractClientPlayer player,
            ItemStack stack,
            ItemDisplayContext context,
            ItemGrip item,
            Vector3f grip,
            Vector3f blade,
            Vector3f flat,
            float scale,
            boolean left,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            Consumer<PoseStack> trail) {
        poseStack.pushPose();
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(item.turn(blade, flat));
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-item.grip().x, -item.grip().y, -item.grip().z);
        trail.accept(poseStack);
        Minecraft.getInstance()
                .gameRenderer
                .itemInHandRenderer
                .renderItem(player, stack, context, left, poseStack, buffers, light);
        poseStack.popPose();
    }

    static void arm(
            AbstractClientPlayer player,
            OwnArm own,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        ResourceLocation skin = player.getSkin().texture();
        if (arm != player.getMainArm()) {
            var chain = DrawnChain.of(player);
            if (chain != null)
                chain.ownArm(
                        player,
                        poseStack
                                .last()
                                .pose()
                                .transformPosition(new org.joml.Vector3f(own.fist())),
                        buffers);
        }
        quads(own, true, buffers.getBuffer(RenderType.entitySolid(skin)), poseStack, light);
        if (player.isModelPartShown(
                arm == HumanoidArm.RIGHT
                        ? PlayerModelPart.RIGHT_SLEEVE
                        : PlayerModelPart.LEFT_SLEEVE)) {
            VertexConsumer layer = buffers.getBuffer(RenderType.entityTranslucent(skin));
            quads(own, false, layer, poseStack, light);
        }
    }

    private static void quads(
            OwnArm own, boolean skin, VertexConsumer out, PoseStack poseStack, int light) {
        PoseStack.Pose pose = poseStack.last();
        for (OwnArm.Quad quad : own.quads()) {
            if (quad.skin() != skin) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                // Skins are 64 pixels wide and high.
                out.addVertex(pose, quad.corners()[i])
                        .setColor(1F, 1, 1, 1)
                        .setUv(quad.uv()[2 * i] / 64, quad.uv()[2 * i + 1] / 64)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(pose, quad.normal().x, quad.normal().y, quad.normal().z);
            }
        }
    }
}
