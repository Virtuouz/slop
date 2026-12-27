package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.BowPose;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.RollPose;
import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Vanilla synchronizes use to observers. Keep the last draw through the follow-through. */
public final class BowMotion {
    private static final Map<Player, BowMotion> PLAYERS = new WeakHashMap<>();
    private int release = -100;
    private int last;
    private int using;
    private InteractionHand hand = InteractionHand.MAIN_HAND;
    private BowPose.Hands outside;
    private BowPose.Hands sight;
    private int sightTick;

    private BowMotion() {}

    static void tick(Player player) {
        if (!ClientSettings.get().drawnAnimations()
                || player.isPassenger()
                || player.isFallFlying()
                || player.isSleeping()
                || player.isVisuallySwimming()
                || (!(player.getMainHandItem().getItem() instanceof DrawnBow)
                        && !(player.getOffhandItem().getItem() instanceof DrawnBow))) {
            PLAYERS.remove(player);
            return;
        }
        BowMotion state = PLAYERS.computeIfAbsent(player, p -> new BowMotion());
        if (player.getUseItem().getItem() instanceof DrawnBow) {
            state.hand = player.getUsedItemHand();
            state.using = player.getTicksUsingItem();
        } else if (state.using > 0) {
            state.release = player.tickCount;
            state.last = state.using;
            state.using = 0;
        } else if (player.tickCount - state.release > 16) {
            state.hand = InteractionHand.MAIN_HAND;
        }
    }

    private BowPose pose(Player player, float partial) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof DrawnBow bow)
                || player.isUsingItem() && player.getUsedItemHand() != hand
                || Bodies.of(player, partial) != null) return null;
        int full = bow.drawTicks(stack, player.registryAccess());
        return BowPose.at(
                player.isUsingItem() ? player.getTicksUsingItem() + partial : 0,
                full,
                bow.shakeAfter(full),
                player.tickCount - release + partial,
                last);
    }

    private HumanoidArm arm(Player player) {
        return hand == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
    }

    static boolean own(
            AbstractClientPlayer player,
            InteractionHand hand,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        BowMotion state = PLAYERS.get(player);
        if (state == null) return false;
        BowPose move = state.pose(player, partial);
        if (move == null) return false;
        if (hand != state.hand) return true;
        HumanoidArm arm = state.arm(player);
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        var stack = player.getItemInHand(hand);
        var walk = player.walkAnimation;
        float step =
                Math.min(1, 4 * walk.speed(partial))
                        * (float) Math.sin(.6662f * walk.position(partial));
        var hands = move.own(side, ((DrawnBow) stack.getItem()).shape(stack), step);
        if (player.isUsingItem() && move.lift() == 1) {
            state.sight = hands;
            state.sightTick = player.tickCount;
        }
        pose.pushPose();
        // Keep the inverse camera transform, but no trailing turn or view bob on the shaft.
        pose.setIdentity();
        pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        var shown = PlayerPoses.of(player, partial);
        if (shown != null && shown.roll() >= 0)
            pose.translate(0, -.85 * RollPose.duck(shown.roll()), 0);
        if (!player.isInvisible()) {
            FirstPerson.arm(
                    player,
                    move.arm(hands, side, Bodies.slim(player), true),
                    arm,
                    pose,
                    buffers,
                    light);
            FirstPerson.arm(
                    player,
                    move.arm(hands, side, Bodies.slim(player), false),
                    arm.getOpposite(),
                    pose,
                    buffers,
                    light);
        }
        // Seen almost edge-on, the raised grip would otherwise hide the arrowhead.
        render(player, stack, hands, pose, buffers, light, .34f);
        pose.popPose();
        return true;
    }

    /** Only the shooter's own view needs the transition from hand to world coordinates. */
    public static void flying(AbstractArrow arrow, float partial, PoseStack pose) {
        Minecraft game = Minecraft.getInstance();
        var camera = game.gameRenderer.getMainCamera();
        if (arrow.tickCount > 2
                || arrow.shakeTime > 0
                || camera.isDetached()
                || game.player == null
                || arrow.getOwner() != game.player) return;
        BowMotion state = PLAYERS.get(game.player);
        if (state == null || state.sight == null || game.player.tickCount - state.sightTick > 6)
            return;
        Vector3f at = arrow.getPosition(partial).subtract(camera.getPosition()).toVector3f();
        camera.rotation().transformInverse(at);
        // Leave point-blank collisions, off-axis arrows and shots already downrange alone.
        if (at.z > -.5f
                || at.z < -5
                || Math.abs(at.x) > -.11f * at.z
                || Math.abs(at.y) > .16f - .11f * at.z) return;
        Vector3f offset = state.sight.flight(at, RenderSystem.getProjectionMatrix().m11());
        camera.rotation().transform(offset);
        pose.translate(offset.x, offset.y, offset.z);
    }

    static boolean body(
            PlayerModel<?> model, Player player, float yaw, float pitch, float partial) {
        BowMotion state = PLAYERS.get(player);
        if (state == null) return false;
        state.outside = null;
        BowPose move = state.pose(player, partial);
        if (move == null) return false;
        int side = state.arm(player) == HumanoidArm.RIGHT ? 1 : -1;
        var stack = player.getItemInHand(state.hand);
        var archer =
                move.outside(
                        side,
                        Bodies.slim(player),
                        yaw,
                        pitch,
                        ((DrawnBow) stack.getItem()).shape(stack));
        var figure = archer.figure();
        var shown = PlayerPoses.of(player, partial);
        float tuck = shown != null && shown.roll() >= 0 ? (float) RollPose.tuck(shown.roll()) : 0;
        float how = 1 - tuck;
        ThirdPerson.place(model.head, new Limb(figure.body().at(), figure.head(), Bend.NONE), how);
        ThirdPerson.place(model.body, figure.body(), how);
        float feet = move.lift() * how * (1 - Math.min(1, player.walkAnimation.speed(partial) * 3));
        ThirdPerson.place(side > 0 ? model.rightLeg : model.leftLeg, figure.foot(), feet);
        ThirdPerson.place(side > 0 ? model.leftLeg : model.rightLeg, figure.otherFoot(), feet);
        var main = side > 0 ? model.rightArm : model.leftArm;
        var other = side > 0 ? model.leftArm : model.rightArm;
        ThirdPerson.place(main, archer.bow(), how);
        ThirdPerson.place(other, archer.string(), how);
        var hands = archer.hands();
        Vector3f grip = ThirdPerson.fist(main, -side * (Bodies.slim(player) ? .5f : 1));
        state.outside =
                new BowPose.Hands(
                        grip.add(hands.up()).div(16),
                        hands.draw().div(16),
                        hands.back(),
                        hands.up(),
                        hands.width() / 16);
        return true;
    }

    public static boolean held(
            LivingEntity entity,
            ItemStack stack,
            HumanoidArm arm,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        if (!(entity instanceof Player player)) return false;
        BowMotion state = PLAYERS.get(player);
        if (state == null || state.outside == null) return false;
        if (arm == state.arm(player)) {
            if (!(stack.getItem() instanceof DrawnBow)) return false;
            render(player, stack, state.outside, pose, buffers, light, 1);
        }
        return true;
    }

    private static void render(
            Player player,
            ItemStack stack,
            BowPose.Hands hands,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            float depth) {
        pose.pushPose();
        Vector3f grip = hands.grip();
        pose.translate(grip.x, grip.y, grip.z);
        Matrix3f basis =
                new Matrix3f(
                        hands.back(), hands.up(), new Vector3f(hands.back()).cross(hands.up()));
        pose.mulPose(new Quaternionf().setFromNormalized(basis));
        pose.scale(hands.width(), hands.width(), hands.width() * depth);
        pose.translate(.5f - ((DrawnBow) stack.getItem()).shape(stack).gripX(), 0, 0);
        var items = Minecraft.getInstance().getItemRenderer();
        items.render(
                stack,
                ItemDisplayContext.NONE,
                false,
                pose,
                buffers,
                light,
                OverlayTexture.NO_OVERLAY,
                items.getModel(stack, player.level(), player, player.getId()));
        pose.popPose();
    }
}
