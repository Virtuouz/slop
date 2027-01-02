package io.github.virtuouz.slop.combat.client.anchor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.client.pose.GloveEnd;
import io.github.virtuouz.slop.combat.client.pose.ItemGrip;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.weapon.anchor.AnchorPath;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The player layer owns the whole assembly, even in guard and on a cancelled throw. */
public final class AnchorLinks {
    private AnchorLinks() {}

    private static final WeakHashMap<Player, AnchorPath> paths = new WeakHashMap<>();

    public static boolean owns(ItemStack stack) {
        return BuiltInRegistries.ITEM
                .getKey(stack.getItem())
                .toString()
                .equals("slop_weapons:anchor_chain");
    }

    private static Vec3 palm(PoseStack pose, ModelPart arm, int sign) {
        pose.pushPose();
        arm.translateAndRotate(pose);
        Vector3f at = Bending.of(arm).move(new Vector3f(sign, 9, 0)).div(16);
        pose.last().pose().transformPosition(at);
        pose.popPose();
        return new Vec3(at.x, at.y, at.z);
    }

    /**
     * A held charge repeats its final tick before the next stride arrives. Spend that interval
     * finishing the plant instead of rewinding the boot.
     */
    public static double stride(Run run, double tick) {
        if (run.charge() == null || !run.plan().id().getPath().startsWith("anchor_chain/"))
            return tick;
        double end = run.part().from() + run.part().ticks();
        if (run.tick(run.start()) > 0) tick += 1;
        return tick <= end - 3 ? tick : Math.min(end, end - 3 + (tick - end + 3) * .75);
    }

    // The speed-limited head must start cutting the corner before a fast
    // passage. Look ahead along the same track and meet the authored impact.
    private static double pursuit(Run run, double phase) {
        double lead =
                switch (run.node()) {
                    case "main" -> .85;
                    case "brace_main" -> .32;
                    case "follow_1", "brace_follow_1" -> 3.8;
                    case "release" -> 3.25;
                    default -> run.node().startsWith("comet") && phase > 8 ? 2.4 : 0;
                };
        if (lead == 0 || run.part().blows().isEmpty()) return phase;
        double contact = run.part().blows().getFirst().contact().orElse(phase);
        return phase + Math.min(lead, Math.max(0, contact - phase));
    }

    public static void draw(
            Player player,
            PlayerModel<?> model,
            ItemStack stack,
            PoseStack parent,
            MultiBufferSource buffers,
            int light) {
        var mc = Minecraft.getInstance();
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        Vec3 a = palm(parent, model.rightArm, -1), b = palm(parent, model.leftArm, 1);
        Vec3 hand = a.lerp(b, .5).add(eye);
        Vec3 body = player.getPosition(partial);
        var path = paths.computeIfAbsent(player, k -> new AnchorPath());
        Vec3 target =
                body.add(
                        new Vec3(-1.45, .12, -1.87)
                                .yRot(-player.getViewYRot(partial) * .017453292f));
        String owner = "guard";
        boolean swing = false;
        double delay = MovePoses.pictureDelay(player);
        var seen = ClientRuns.of(player.getId());
        if (seen != null && seen.run().plan().id().getPath().startsWith("anchor_chain/")) {
            var run = seen.run();
            var cast = run.part().thrown().orElse(null);
            double time = seen.now(partial) - delay;
            if (cast != null && !run.held()) {
                double phase = run.tick(time);
                double sample = run.time(pursuit(run, phase));
                Vec3 tip = seen.at(run, cast.track(), new Vec3(0, 0, 2.34), time, sample);
                if (tip != null && run.charge() != null) {
                    // Gather slack on the last running step so the low
                    // pass can reach full extension at the speed limit.
                    Vec3 trail = tip.subtract(body).multiply(1, 0, 1);
                    if (trail.length() > 2.65)
                        tip = tip.subtract(trail.normalize().scale(trail.length() - 2.65));
                }
                if (tip != null) {
                    target = tip;
                    owner = run.charge() != null ? "drag" : run.node();
                    swing = run.charge() == null && (phase > 3 || run.part().from() > 0);
                }
            }
        }
        Vec3 head =
                path.sample(
                        player.tickCount + (double) partial - delay,
                        player.tickCount + (double) partial,
                        owner,
                        body,
                        target,
                        swing);
        Vec3 along = head.subtract(hand).normalize();
        if (along.lengthSqr() < .5) return;
        var context = ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        var item = ItemGrip.of(player, stack, context, false);
        Vec3 origin = head.subtract(eye).subtract(along.scale(item.length() * .9375));
        PoseStack iron = new PoseStack();
        iron.translate(origin.x, origin.y, origin.z);
        iron.mulPose(item.turn(along.toVector3f(), path.normal(along).toVector3f()));
        iron.scale(.9375f, .9375f, .9375f);
        iron.translate(-item.grip().x, -item.grip().y, -item.grip().z);
        // Reel the fixed links into the crossbar when the shank swings close to the body.
        var end = hand.subtract(eye).toVector3f();
        var direction = along.toVector3f();
        MultiBufferSource clipped = layer -> new GloveEnd(buffers.getBuffer(layer), end, direction);
        mc.gameRenderer.itemInHandRenderer.renderItem(
                player, stack, context, false, iron, clipped, light);

        var out = buffers.getBuffer(RenderType.debugQuads());
        var pose = new PoseStack().last();
        Vec3 axis = b.subtract(a).normalize();
        Vec3 face =
                axis.cross(Math.abs(axis.y) < .97 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0))
                        .normalize();
        beam(
                out,
                pose,
                hand.subtract(eye),
                axis.scale(a.distanceTo(b) * .5 + .09),
                face.scale(2),
                axis.cross(face).scale(2));
        double length = head.distanceTo(hand) - 2.02;
        if (length > .02) {
            Vec3 gap = along.scale(length);
            int n = Math.clamp((int) Math.round(length / .225), 1, 60);
            var tangent = gap.normalize();
            var side =
                    tangent.cross(Math.abs(tangent.y) < .97 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0))
                            .normalize();
            var up = tangent.cross(side);
            for (int i = 0; i < n; i++) {
                Vec3 center = hand.subtract(eye).add(gap.scale((i + .5) / n));
                Vec3 width = (i % 2 == 0 ? side : up), depth = (i % 2 == 0 ? up : side);
                double half = length / (2 * n) + .026;
                for (int sign : new int[] {-1, 1}) {
                    beam(
                            out,
                            pose,
                            center.add(width.scale(sign * .069)),
                            tangent.scale(half),
                            width,
                            depth);
                    beam(
                            out,
                            pose,
                            center.add(tangent.scale(sign * half)),
                            width.scale(.087),
                            tangent,
                            depth);
                }
            }
        }
    }

    private static void beam(
            VertexConsumer out, PoseStack.Pose pose, Vec3 center, Vec3 along, Vec3 u, Vec3 v) {
        Vec3 a = center.subtract(along), b = center.add(along);
        Vec3 x = u.scale(.023), y = v.scale(.023);
        Vec3[] corners = {x.add(y), y.subtract(x), x.add(y).scale(-1), x.subtract(y)};
        for (int i = 0; i < 4; i++) {
            var m = corners[i];
            var n = corners[(i + 1) % 4];
            double light = m.add(n).y;
            int color = light > .02 ? 0xff544f65 : light < -.02 ? 0xff191926 : 0xff393647;
            vertex(out, pose, a.add(m), color);
            vertex(out, pose, b.add(m), color);
            vertex(out, pose, b.add(n), color);
            vertex(out, pose, a.add(n), color);
        }
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, Vec3 p, int color) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color);
    }
}
