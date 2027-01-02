package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.OwnArm;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

/** Camera-relative throughout. Only the film stand can turn this on. */
public final class RopeTrial {
    private record Hands(Vec3 left, Vec3 right, Vec3 aim, LivingEntity actor) {}

    private static final List<Hands> hands = new ArrayList<>();
    private static boolean enabled;
    private static long launch;
    private static long captureNanos;

    private RopeTrial() {}

    static boolean run(Minecraft game, String line) {
        if (line.startsWith("trial ")) {
            enabled = line.equals("trial rope");
            hands.clear();
            captureNanos = 0;
            launch = Long.MAX_VALUE;
            return enabled;
        }
        if (!enabled || !line.equals("rope shoot")) return false;
        launch = game.level.getGameTime();
        return true;
    }

    /** Read both fists before another player borrows the model. */
    public static void capture(LivingEntity actor, Object model, PoseStack pose) {
        if ((!enabled && !DartView.is(actor.getMainHandItem()))
                || !(model instanceof PlayerModel<?> player)
                || actor.isInvisible()) return;
        long start = System.nanoTime();
        hands.add(
                new Hands(
                        fist(pose, player.leftArm, 1),
                        fist(pose, player.rightArm, -1),
                        actor.getLookAngle(),
                        actor));
        captureNanos += System.nanoTime() - start;
    }

    private static Vec3 fist(PoseStack pose, ModelPart arm, int side) {
        pose.pushPose();
        arm.translateAndRotate(pose);
        var local = Bending.of(arm).move(new Vector3f(side, 9, 0)).div(16);
        var point = pose.last().pose().transformPosition(local);
        pose.popPose();
        return new Vec3(point);
    }

    private record Line(Vec3[] points, Vec3 tip, Vec3 elbow) {}

    private static final List<Line> lines = new ArrayList<>();
    private static final java.util.Map<LivingEntity, Join> joins = new java.util.WeakHashMap<>();

    private static final class Join {
        Line last, source, previous;
        Vec3 launch;
        boolean flying, pinned;
        double start, stamp, interval, span;
        Vec3[] speed;

        // Carry the outgoing velocity into each transition. The incoming route retains
        // its own motion. Reach the server exactly by the third outbound tick.
        Line stitch(
                Line next, boolean live, boolean pin, double now, DartFrame frame, float flight) {
            if (now == stamp && last != null) return last;
            if (live != flying || pin != pinned) {
                source = last;
                start = now;
                launch = null;
                if (live && !pin && frame.age() <= 1) {
                    start -= frame.age() == 1 ? flight : 0;
                    launch = frame.from();
                }
                span = pin || !live ? 4 : 3;
                flying = live;
                pinned = pin;
                speed = new Vec3[25];
                for (int i = 6; i <= 24; i++) {
                    var d =
                            previous == null || interval <= 0
                                    ? Vec3.ZERO
                                    : point(last, i)
                                            .subtract(point(previous, i))
                                            .scale(1 / interval);
                    speed[i] = d.scale(Math.min(1, 1.8 / Math.max(.001, d.length())));
                }
            }
            double t = Math.clamp((now - start) / span, 0, 1);
            if (source != null && t < 1) {
                double w = t * t * (3 - 2 * t);
                Vec3 tip = next.tip();
                for (int i = 6; i <= 24; i++) {
                    Vec3 value =
                            point(source, i)
                                    .lerp(point(next, i), w)
                                    .add(speed[i].scale(span * t * (1 - t) * (1 - t)));
                    if (launch != null && frame.age() > 0) {
                        // Blend the launch offset, not the distance already travelled.
                        // Ease to rest at full extension without crossing the packet endpoint.
                        var delta = frame.to().subtract(frame.from());
                        double r = (i - 5) / 18.;
                        var travel = next.tip().subtract(launch).scale(r);
                        value =
                                value.add(travel.scale(1 - w))
                                        .subtract(delta.scale(r * span * t * (1 - t) * (1 - t)));
                    }
                    if (i == 24) tip = value;
                    else next.points()[i] = value;
                }
                next = new Line(next.points(), tip, next.elbow());
            }
            interval = now - stamp;
            stamp = now;
            previous = last;
            return last = next;
        }

        private Vec3 point(Line line, int index) {
            return index == 24 ? line.tip() : line.points()[index];
        }
    }

    static void track(
            LivingEntity p,
            Vec3[] a,
            float yaw,
            float partial,
            DartFrame f,
            Vec3 root,
            float flight) {
        var points = new Vec3[24];
        for (int i = 0; i < 24; i++) points[i] = root.add(a[19 + i].yRot(yaw));
        var tip = root.add(a[18].yRot(yaw));
        boolean hook = f.blow() == DartFrame.HOOK;
        boolean flying =
                hook
                        || f.blow() != 0
                                && f.clip() != DartMotion.SHORT
                                && f.age() > 0
                                && f.age() <= 8;
        if (flying) {
            double u = flight;
            if (!hook && f.age() == 3) u += u * u * (1 - u) * (1 + .55 * (1 - u));
            if (!hook && f.age() == 4) u -= u * (1 - u) * (1 - u) * (1 + .55 * u);
            tip = f.tip(u);
            var delta = tip.subtract(points[5]);
            var ring = tip.subtract(delta.normalize().scale(Math.min(.42, delta.length())));
            double sag = hook || f.age() <= 3 ? 0 : Math.min(.24, delta.length() * .09);
            for (int i = 6; i < 24; i++) {
                var v = RopeFlight.point(points[5], ring, sag, (i - 5) / 18.);
                points[i] = v;
            }
        }
        var line = new Line(points, tip, root.add(a[12].yRot(yaw)));
        line =
                joins.computeIfAbsent(p, k -> new Join())
                        .stitch(line, flying, hook, p.tickCount + (double) partial, f, flight);
        // Keep the moving line outside the chest and head when changing poses.
        Vec3 hip = root.add(a[0].yRot(yaw)), neck = root.add(a[1].yRot(yaw));
        for (int i = 1; i < 23; i++) {
            if (i == 5) continue;
            Vec3 v = points[i];
            for (int j = 0; j <= 4; j++) {
                var center = j == 4 ? neck.add(0, .23, 0) : hip.lerp(neck, j / 3.);
                double radius = j == 4 ? .30 : .22;
                var d = v.subtract(center);
                if (d.lengthSqr() < radius * radius) v = center.add(d.normalize().scale(radius));
            }
            if (v.y < root.y + .025) {
                var pos = net.minecraft.core.BlockPos.containing(v.x, v.y - .03, v.z);
                var shape = p.level().getBlockState(pos).getCollisionShape(p.level(), pos);
                if (!shape.isEmpty())
                    v =
                            new Vec3(
                                    v.x,
                                    Math.max(
                                            v.y,
                                            pos.getY()
                                                    + shape.max(net.minecraft.core.Direction.Axis.Y)
                                                    + .025),
                                    v.z);
            }
            points[i] = v;
        }
        if (Film.busy() || DuelClient.MOTION)
            Trace.dart(p, root, a, yaw, partial, f, points, line.tip());
        lines.add(line);
    }

    private static void line(VertexConsumer out, Line line, Vec3 camera) {
        var points = line.points();
        double paid = 0;
        for (int i = 1; i < 24; i++) {
            span(out, points[i - 1].subtract(camera), points[i].subtract(camera), 0);
            paid += points[i - 1].distanceTo(points[i]);
        }
        // Reel the reserve onto the left forearm.
        var axis = points[0].subtract(line.elbow()).normalize();
        var u =
                axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0))
                        .normalize();
        var v = axis.cross(u);
        double reserve = Math.max(0, 12 - paid);
        var prev = points[0].subtract(camera);
        int steps = (int) Math.ceil(reserve / .065);
        double total = paid;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps, angle = t * reserve / .15;
            var next =
                    points[0]
                            .lerp(line.elbow(), t * .85)
                            .add(u.scale(.15 * Math.cos(angle)))
                            .add(v.scale(.15 * Math.sin(angle)))
                            .subtract(camera);
            total += prev.distanceTo(next);
            span(out, prev, next, 0);
            prev = next;
        }
        if (Film.busy() && Math.abs(total - 12) > .6)
            LoggerFactory.getLogger("rope").info("length outside budget {}", total);
        spike(out, points[23].subtract(camera), line.tip().subtract(camera));
    }

    private static int cutActor, cutBlow;
    private static double cutStart;

    private static void own(WorldRenderContext context) {
        var game = Minecraft.getInstance();
        var f = DartView.of(game.player);
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
        boolean hook = f != null && f.blow() == DartFrame.HOOK;
        if (f != null && f.clip() == DartMotion.SHORT && f.blow() > 0) {
            double clock = game.player.tickCount + (double) partial;
            if (cutBlow != f.blow()
                    || cutActor != game.player.getId()
                    || clock < cutStart
                    || clock - cutStart > 10) {
                cutBlow = f.blow();
                cutActor = game.player.getId();
                cutStart = Math.floor(clock) - Math.max(0, f.age() - 1);
            }
            var cut = DartCut.at(f.blow(), DartMotion.SHORT.start(f.blow()) + clock - cutStart);
            var right = hand(context, 1, cut.grip().toVector3f());
            var tip = new Vec3(context.camera().rotation().transform(cut.tip().toVector3f()));
            var out = context.consumers().getBuffer(RenderType.debugQuads());
            var tail = tip.lerp(right, .42);
            span(out, right, tail, .03);
            spike(out, tail, tip);
            return;
        }
        cutBlow = 0;
        double pulse = 0;
        if (f != null && f.blow() != 0) {
            double t = f.age() - 1 + partial;
            if (f.clip() == DartMotion.IN && t > 8) t -= 12;
            pulse = hook ? Math.min(1, t / 2) : Math.exp(-Math.pow((t - 3) / 1.65, 2));
        }
        var right = arm(context, 1, pulse);
        var left = hook ? arm(context, -1, pulse) : null;
        var out = context.consumers().getBuffer(RenderType.debugQuads());
        var camera = context.camera();
        var loop =
                right.add(new Vec3(camera.rotation().transform(new Vector3f(-.18f, .035f, -.07f))));
        var end =
                right.add(new Vec3(camera.rotation().transform(new Vector3f(-.20f, -.23f, -.01f))));
        span(out, right, loop, .012);
        span(out, loop, end, .01);
        if (left != null) span(out, left, right, .25);
        if (hook
                || f != null
                        && f.blow() != 0
                        && f.clip() != DartMotion.SHORT
                        && f.age() > 0
                        && f.age() <= 8) {
            var tip = f.tip(partial).subtract(camera.getPosition());
            if (tip.dot(game.player.getLookAngle()) > .8) {
                var tail = tip.subtract(tip.subtract(right).normalize().scale(.38));
                span(out, right, tail, !hook && f.age() > 3 ? .16 : 0);
                spike(out, tail, tip);
            }
        }
    }

    static void draw(WorldRenderContext context) {
        if (!enabled && !DartTrial.ENABLED) return;
        var game = Minecraft.getInstance();
        if (!enabled
                && lines.isEmpty()
                && hands.isEmpty()
                && (game.player == null || !DartView.is(game.player.getMainHandItem()))) return;
        if (context.consumers() != null && game.player != null) {
            if (game.options.getCameraType().isFirstPerson()
                    && !enabled
                    && DartView.is(game.player.getMainHandItem())) own(context);
            if (enabled && game.options.getCameraType().isFirstPerson()) {
                hands.add(
                        new Hands(
                                arm(context, -1, 0),
                                arm(context, 1, 0),
                                game.player.getLookAngle(),
                                game.player));
            }
            long start = System.nanoTime();
            double age =
                    context.world().getGameTime()
                            - launch
                            + context.tickCounter().getGameTimeDeltaPartialTick(false);
            var flight = RopeFlight.at(age);
            var out = context.consumers().getBuffer(RenderType.debugQuads());
            for (var line : lines) line(out, line, context.camera().getPosition());
            for (var pair : hands) draw(out, pair, flight);
            long elapsed = captureNanos + System.nanoTime() - start;
            if (enabled && age >= 0 && age < 24)
                LoggerFactory.getLogger("rope").info("ropes={} ns={}", hands.size(), elapsed);
        }
        lines.clear();
        hands.clear();
        captureNanos = 0;
    }

    // With vanilla hands hidden, draw the two test grips in the same projection as the line.
    private static Vec3 arm(WorldRenderContext context, int side, double pulse) {
        var grip =
                new Vector3f(
                        (float) (.46 - .12 * pulse) * side,
                        (float) (-.37 + .11 * pulse),
                        (float) (-.7 - .13 * pulse));
        return hand(context, side, grip);
    }

    private static Vec3 hand(WorldRenderContext context, int side, Vector3f grip) {
        var player = Minecraft.getInstance().player;
        var arm =
                OwnArm.of(
                        new Vector3f(.58f * side, -.52f, 0),
                        grip,
                        new Vector3f(0, 1, 0),
                        side,
                        player.getSkin().model() == PlayerSkin.Model.SLIM);
        var pose = new PoseStack();
        pose.mulPose(context.camera().rotation());
        var out =
                context.consumers()
                        .getBuffer(RenderType.entityCutoutNoCull(player.getSkin().texture()));
        for (var quad : arm.quads()) {
            for (int i = 0; i < 4; i++) {
                var n = quad.normal();
                out.addVertex(pose.last(), quad.corners()[i])
                        .setColor(-1)
                        .setUv(quad.uv()[2 * i] / 64, quad.uv()[2 * i + 1] / 64)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightTexture.FULL_BRIGHT)
                        .setNormal(pose.last(), n.x, n.y, n.z);
            }
        }
        return new Vec3(context.camera().rotation().transform(grip));
    }

    private static void draw(VertexConsumer out, Hands pair, RopeFlight flight) {
        // Cant the resting dart above the knuckles, then straighten it on release.
        double lift = Math.max(0, 1 - flight.reach() / 2);
        var aim = pair.aim().add(0, .65 * lift, 0).normalize();
        var tip = pair.right().add(aim.scale(flight.reach()));
        head(out, pair, tip, aim, flight.sag());
    }

    private static void head(VertexConsumer out, Hands pair, Vec3 tip, Vec3 aim, double sag) {
        var tail = tip.subtract(aim.scale(Math.min(.36, tip.distanceTo(pair.right()))));
        span(out, pair.left(), pair.right(), .14);
        span(out, pair.right(), tail, sag);
        spike(out, tail, tip);
    }

    private static void spike(VertexConsumer out, Vec3 tail, Vec3 tip) {
        var aim = tip.subtract(tail).normalize();
        var axis =
                aim.cross(Math.abs(aim.y) > .99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0))
                        .normalize()
                        .scale(.082);
        var centre = tail.add(aim.scale(.105));
        for (int i = 0; i < 4; i++) {
            var next = aim.cross(axis);
            // Separate facets keep the rear of the dart visible along the shot axis.
            var a = centre.add(axis);
            var b = centre.add(next);
            quad(out, tail, b, a, tail, i % 2 == 0 ? 0xffe5ffff : 0xff43c7fa);
            quad(out, tip, a, b, tip, i % 2 == 0 ? 0xffb6efff : 0xff5695b7);
            axis = next;
        }
    }

    private static void span(VertexConsumer out, Vec3 a, Vec3 b, double sag) {
        int count = sag == 0 ? 1 : 16;
        Vec3 prev = a;
        Vec3 width = b.subtract(a).cross(a).normalize().scale(.014);
        for (int i = 1; i <= count; i++) {
            var p = RopeFlight.point(a, b, sag, (double) i / count);
            var next = p.subtract(prev).cross(prev).normalize().scale(.014);
            quad(
                    out,
                    prev.subtract(width),
                    prev.add(width),
                    p.add(next),
                    p.subtract(next),
                    i % 2 == 0 ? 0xffff9936 : 0xffffd384);
            prev = p;
            width = next;
        }
    }

    private static void quad(VertexConsumer out, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
        vertex(out, a, color);
        vertex(out, b, color);
        vertex(out, c, color);
        vertex(out, d, color);
    }

    private static void vertex(VertexConsumer out, Vec3 p, int color) {
        out.addVertex((float) p.x, (float) p.y, (float) p.z).setColor(color);
    }
}
