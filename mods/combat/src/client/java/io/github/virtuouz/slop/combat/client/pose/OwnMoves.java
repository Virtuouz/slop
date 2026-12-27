package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.clip.Playing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.OwnView;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** The own hands in a move, as its clip draws them or else as its path has them. */
final class OwnMoves {
    private static final double EYES = 1.62;
    // A blow goes where the body faces. Looking elsewhere leaves it behind by up to this much.
    private static final float ASIDE = (float) Math.toRadians(30);
    // An arm that only now comes into sight comes up from so far below, in blocks.
    private static final float RISES = 0.7F;

    private OwnMoves() {}

    static final class State {
        final MovePoses.Mending<OwnHold> main = new MovePoses.Mending<>();
        final MovePoses.Mending<OwnHold> other = new MovePoses.Mending<>();
    }

    /**
     * Draws one hand, if the player does a move.
     *
     * @return false if everything else may draw it
     */
    static boolean render(
            AbstractClientPlayer player,
            float partial,
            InteractionHand hand,
            ItemStack stack,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        MovePoses.State state = MovePoses.state(player);
        double time = MovePoses.time(state, partial);
        Playing.Now now = state == null ? null : state.playing.at(time);
        if (now == null || now.weight() <= 0 || player.isUsingItem() || player.isScoping()) {
            return false;
        }
        Run run = now.run();
        boolean main = hand == InteractionHand.MAIN_HAND;
        boolean armed = main || run.plan().track(run.node(), Graph.Side.OFF.track()) != null;
        if (!armed && !stack.isEmpty()) {
            // A torch or a shield stays as it is.
            return false;
        }
        Clip clip = Clips.get(run.part().clip());
        OwnHold[] drawn = clip == null ? null : Drawing.own(clip, now.tick(), run.ask().mirrored());
        if (drawn == null && !armed) {
            return false;
        }
        HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        OwnHold shown = drawn != null ? drawn[main ? 0 : 1] : usual(run, now.tick(), main, side);
        if (now.kind() == Playing.Kind.RUNS) {
            float off =
                    (float)
                            Math.toRadians(
                                    Mth.wrapDegrees(
                                            MovePoses.stand(state, partial).yaw()
                                                    - player.getViewYRot(partial)));
            shown = shown.around(-ASIDE * (float) Math.tanh(off / ASIDE));
        }
        MovePoses.Mending<OwnHold> mending = main ? state.own.main : state.own.other;
        shown = mending.at(now, time, shown, OwnHold::mended);
        float how = (float) now.weight();
        boolean slim = Bodies.slim(player);
        boolean left = arm == HumanoidArm.LEFT;
        ItemDisplayContext context =
                left
                        ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        ItemGrip item = stack.isEmpty() ? null : ItemGrip.of(player, stack, context, left);
        OwnView.Held before = before(player, partial, stack, main, left);
        float hidden = 0;
        OwnHold base;
        if (before != null) {
            base =
                    new OwnHold(
                            before.arm().fist(),
                            before.arm().forearm(),
                            MovePoses.weapon(before.blade(), before.flat()));
        } else if (item != null) {
            // The game shows no arm there. It comes to its weapon from below.
            Vector3f grip = new Vector3f(side * 0.56F, -0.52F, -0.72F).add(item.grip());
            base = resting(grip, side, MovePoses.weapon(item.blade(), item.face()));
            hidden = RISES * (1 - how);
        } else {
            base =
                    resting(
                            new Vector3f(side * 0.4F, -1.2F, -0.6F),
                            side,
                            new Quaternionf().rotationX((float) Math.toRadians(-90)));
        }
        OwnHold held = base.mix(shown, how);
        if (!player.isInvisible()) {
            poseStack.pushPose();
            Vector3f back = new Vector3f(held.forearm()).mul(-hidden);
            poseStack.translate(back.x, back.y, back.z);
            FirstPerson.arm(player, held.arm(side, slim), arm, poseStack, buffers, light);
            poseStack.popPose();
        }
        if (item != null && armed && !MovePoses.isLoose(player, main)) {
            // From the size that the game shows it in to the one that fits the arm.
            float usual = before != null ? FirstPerson.length(player, stack, left) : item.length();
            float length = Mth.lerp(how, usual, FirstPerson.length(player, stack, left));
            float scale = length / item.length();
            FirstPerson.item(
                    player,
                    stack,
                    context,
                    item,
                    held.fist(),
                    held.blade(),
                    held.flat(),
                    scale,
                    left,
                    poseStack,
                    buffers,
                    light,
                    at -> {
                        if (now.kind() == Playing.Kind.RUNS) {
                            trail(
                                    player, stack, item, at, run, clip, main, side, scale, time,
                                    buffers);
                        }
                    });
        }
        return true;
    }

    private static void trail(
            AbstractClientPlayer player,
            ItemStack stack,
            ItemGrip item,
            PoseStack drawn,
            Run run,
            @Nullable Clip clip,
            boolean main,
            int side,
            float scale,
            double time,
            MultiBufferSource buffers) {
        BladeModel.Edge edge = item.edge().orElse(null);
        if (edge == null || ClientSettings.get().trail() <= 0) {
            return;
        }
        DrawnEdge path =
                new DrawnEdge(
                        Vec3.ZERO,
                        time,
                        new Matrix4f(drawn.last().pose()),
                        then -> held(run, clip, then, main, side, item, scale),
                        item,
                        edge);
        String track = (main ? Graph.Side.MAIN : Graph.Side.OFF).track();
        MovePoses.trail(
                new MoveTrails.Moving(
                        player, stack, main, run, track, edge.family(), time, true, path),
                buffers);
    }

    /** Where the drawing alone has a weapon at a moment of the run. */
    private static Matrix4f held(
            Run run,
            @Nullable Clip clip,
            double time,
            boolean main,
            int side,
            ItemGrip item,
            float scale) {
        double tick = run.part().from() + run.tick(time);
        OwnHold[] drawn = clip == null ? null : Drawing.own(clip, tick, run.ask().mirrored());
        OwnHold at = drawn != null ? drawn[main ? 0 : 1] : usual(run, tick, main, side);
        return new Matrix4f()
                .translation(at.fist())
                .rotate(item.turn(at.blade(), at.flat()))
                .scale(scale)
                .translate(-item.grip().x, -item.grip().y, -item.grip().z);
    }

    private static OwnHold resting(Vector3f fist, int side, Quaternionf weapon) {
        return OwnHold.of(fist, new Vector3f(side * 0.6F, -1.1F, -0.1F), weapon);
    }

    /** What the drawn animations of today have this hand do, or null. */
    @Nullable
    private static OwnView.Held before(
            AbstractClientPlayer player,
            float partial,
            ItemStack stack,
            boolean main,
            boolean left) {
        PlayerPoses.Shown shown = PlayerPoses.of(player, partial);
        PlayerPoses.Body body = shown == null ? null : shown.body();
        if (body == null || player.getMainHandItem().isEmpty()) {
            return null;
        }
        int side = Bodies.side(player);
        ItemStack weapon = player.getMainHandItem();
        float length = FirstPerson.length(player, weapon, side < 0);
        OwnView view = OwnView.of(body.pose(), side, length, body.holding(), Bodies.slim(player));
        return main ? view.main() : body.holding() == Holding.ONE ? null : view.other();
    }

    private static OwnHold usual(Run run, double tick, boolean main, int side) {
        Graph.Side hand = main ? Graph.Side.MAIN : Graph.Side.OFF;
        Track track = run.plan().track(run.node(), hand.track());
        boolean mirrored = run.ask().mirrored();
        if (track == null) {
            return resting(new Vector3f(side * 0.4F, -0.7F, -0.6F), side, new Quaternionf());
        }
        Track.Pose at = track.at(tick);
        Vector3f fist = Drawing.seen(new Vector3d(at.place()).sub(0, EYES, 0), mirrored);
        return OwnHold.usual(fist, Drawing.seen(at, mirrored), side);
    }
}
