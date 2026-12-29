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
import org.joml.Vector3f;

/** Vanilla synchronizes use to observers. Keep the last draw through the follow-through. */
public final class BowMotion {
    private static final Map<Player, BowMotion> PLAYERS = new WeakHashMap<>();
    private int seen;
    private int release = -100;
    private int last;
    private int using;
    private InteractionHand hand = InteractionHand.MAIN_HAND;
    private BowPose.Hands outside;
    private BowPose.Hands sight;
    private int sightTick;
    private boolean showOther;

    private boolean transfer(Player player) {
        return hand == InteractionHand.MAIN_HAND && !player.getOffhandItem().isEmpty();
    }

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
        if (state.seen > player.tickCount) {
            // Back after a death or from out of sight, with the same number and a new age.
            PLAYERS.remove(player);
            state = new BowMotion();
            PLAYERS.put(player, state);
        }
        state.seen = player.tickCount;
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
                || !player.isUsingItem() && player.swinging
                || Bodies.of(player, partial) != null) return null;
        int full = bow.drawTicks(stack, player.registryAccess());
        return BowPose.at(
                bow.shape(stack, player.registryAccess()).stance(),
                player.isUsingItem() ? player.getTicksUsingItem() + partial : 0,
                full,
                bow.shakeAfter(full),
                player.tickCount - release + partial,
                last);
    }

    private HumanoidArm slotArm(Player player) {
        return hand == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
    }

    static boolean own(
            AbstractClientPlayer player,
            InteractionHand hand,
            ItemStack shownStack,
            float lowered,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            Runnable vanilla) {
        BowMotion state = PLAYERS.get(player);
        if (state == null) return false;
        BowPose move = state.pose(player, partial);
        if (move == null) return false;
        boolean transfer = state.transfer(player);
        if (hand != state.hand) {
            if (transfer && move.take() < 1) {
                pose.pushPose();
                pose.translate(0, -1.5f * move.take(), 0);
                vanilla.run();
                pose.popPose();
            }
            return true;
        }
        // The last weapon goes down first.
        if (!(shownStack.getItem() instanceof DrawnBow)) return false;
        HumanoidArm arm = player.getMainArm();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        var stack = player.getItemInHand(hand);
        var walk = player.walkAnimation;
        float step =
                Math.min(1, 4 * walk.speed(partial))
                        * (float) Math.sin(.6662f * walk.position(partial));
        var hands =
                move.own(
                        side,
                        ((DrawnBow) stack.getItem()).shape(stack, player.registryAccess()),
                        step,
                        transfer);
        if (player.isUsingItem() && move.lift() == 1) {
            state.sight = hands;
            state.sightTick = player.tickCount;
        }
        pose.pushPose();
        // Keep the inverse camera transform, but no trailing turn or view bob on the shaft.
        pose.setIdentity();
        pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        // It comes up when taken out. The wear of a shot also makes the game lower the item.
        if (player.tickCount - state.release > 20) {
            pose.translate(0, -.7f * lowered * (1 - move.lift()), 0);
        }
        var shown = PlayerPoses.of(player, partial);
        if (shown != null && shown.roll() >= 0)
            pose.translate(0, -.85 * RollPose.duck(shown.roll()), 0);
        if (!player.isInvisible()) {
            FirstPerson.arm(
                    player,
                    move.arm(hands, side, Bodies.slim(player), true, transfer),
                    arm.getOpposite(),
                    pose,
                    buffers,
                    light);
            FirstPerson.arm(
                    player,
                    move.arm(hands, side, Bodies.slim(player), false),
                    arm,
                    pose,
                    buffers,
                    light);
        }
        render(player, stack, hands, pose, buffers, light);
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
        int side = player.getMainArm() == HumanoidArm.RIGHT ? -1 : 1;
        var stack = player.getItemInHand(state.hand);
        boolean transfer = state.transfer(player);
        state.showOther = transfer && move.take() < .4f;
        var archer =
                move.outside(
                        -side,
                        Bodies.slim(player),
                        yaw,
                        pitch,
                        ((DrawnBow) stack.getItem()).shape(stack, player.registryAccess()),
                        transfer);
        var figure = archer.figure();
        var shown = PlayerPoses.of(player, partial);
        float tuck = shown != null && shown.roll() >= 0 ? (float) RollPose.tuck(shown.roll()) : 0;
        float how = 1 - tuck;
        ThirdPerson.place(model.head, new Limb(figure.body().at(), figure.head(), Bend.NONE), how);
        ThirdPerson.place(model.body, figure.body(), how);
        // Keep the support foot forward while letting the walking stride show through.
        float feet =
                move.lift()
                        * how
                        * (1 - .75f * Math.min(1, player.walkAnimation.speed(partial) * 3));
        ThirdPerson.place(side > 0 ? model.rightLeg : model.leftLeg, figure.foot(), feet);
        ThirdPerson.place(side > 0 ? model.leftLeg : model.rightLeg, figure.otherFoot(), feet);
        var support = side > 0 ? model.rightArm : model.leftArm;
        var drawing = side > 0 ? model.leftArm : model.rightArm;
        ThirdPerson.place(support, archer.bow(), how);
        ThirdPerson.place(drawing, archer.string(), how);
        var hands = archer.hands();
        boolean passing = transfer && move.take() < 1;
        Vector3f grip =
                ThirdPerson.fist(
                        passing ? drawing : support,
                        (passing ? side : -side) * (Bodies.slim(player) ? .5f : 1));
        state.outside =
                new BowPose.Hands(
                        grip.fma(move.gripHeight(passing), hands.up()).div(16),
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
        if (arm != state.slotArm(player)) return !state.showOther;
        if (!(stack.getItem() instanceof DrawnBow)) return false;
        render(player, stack, state.outside, pose, buffers, light);
        return true;
    }

    private static void render(
            Player player,
            ItemStack stack,
            BowPose.Hands hands,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        pose.pushPose();
        pose.mulPose(hands.model());
        pose.translate(
                .5f - ((DrawnBow) stack.getItem()).shape(stack, player.registryAccess()).gripX(),
                0,
                0);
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
