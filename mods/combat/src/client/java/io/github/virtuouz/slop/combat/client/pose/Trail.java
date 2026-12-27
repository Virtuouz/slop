package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Profile;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Style;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.DoubleFunction;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * One hand's recent edge positions. Keep the samples in world space, or eye space for the owner.
 */
final class Trail {
    private static final double STEP = 1.0 / 12;

    private static final int[] visible = new int[16];
    private static final double[] ranges = new double[16];
    private static int count;

    // Keep distant streaks of the same texture together, without flushing entity buffers per hand.
    private record Pending(
            Trail trail,
            ResourceLocation texture,
            Style style,
            Vec3 eye,
            double now,
            double life,
            double hit) {}

    private static final ArrayList<Pending> distant = new ArrayList<>();

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (context.consumers() != null && !distant.isEmpty()) {
                distant.sort(Comparator.comparing(Pending::texture));
                for (var p : distant)
                    p.trail.paint(
                            p.style,
                            p.texture,
                            p.eye,
                            p.now,
                            p.life,
                            p.hit,
                            false,
                            false,
                            context.consumers());
            }
            distant.clear();
        });
        WorldRenderEvents.START.register(context -> {
            distant.clear();
            count = 0;
            if (ClientSettings.get().trail() <= 0) return;
            var eye = context.camera().getPosition();
            var look = context.camera().getLookVector();
            for (Player player : context.world().players()) {
                Vec3 offset = player.getBoundingBox().getCenter().subtract(eye);
                double distance = offset.lengthSqr();
                if (distance > 32 * 32
                        || offset.x * look.x + offset.y * look.y + offset.z * look.z < 0) continue;
                int at = count;
                while (at > 0 && ranges[at - 1] > distance) {
                    if (at < visible.length) {
                        visible[at] = visible[at - 1];
                        ranges[at] = ranges[at - 1];
                    }
                    at--;
                }
                if (at == visible.length) continue;
                visible[at] = player.getId();
                ranges[at] = distance;
                count = Math.min(count + 1, visible.length);
            }
        });
    }

    static double range(Player player) {
        for (int i = 0; i < count; i++) if (visible[i] == player.getId()) return ranges[i];
        return -1;
    }

    private record Cut(double time, Vec3 inside, Vec3 tip) {
        Cut mix(Cut other, double part) {
            return new Cut(
                    time + (other.time - time) * part,
                    inside.lerp(other.inside, part),
                    tip.lerp(other.tip, part));
        }
    }

    private final ArrayList<Cut> path = new ArrayList<>();
    private long start = -1;
    private boolean eyes;

    void draw(
            Style style,
            long swing,
            double now,
            double hit,
            boolean own,
            boolean near,
            ItemGrip item,
            Matrix4f actual,
            MultiBufferSource buffers,
            DoubleFunction<Matrix4f> local) {
        BladeModel.Edge edge = item.edge().orElse(null);
        if (edge == null) return;
        double life = style.ticks() * (own ? .92 : 1);
        Vec3 eye =
                own
                        ? Vec3.ZERO
                        : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (start != swing
                || eyes != own
                || !path.isEmpty()
                        && (now < path.getLast().time || now - path.getLast().time > life))
            path.clear();
        start = swing;
        eyes = own;
        while (!path.isEmpty() && path.getFirst().time < now - life) path.removeFirst();
        // Most frames supply the edge directly. Only fill a long gap close to the camera.
        if (now < hit + 3.3) {
            Cut end = cut(now, eye, new Matrix4f(actual), item, edge);
            if (!path.isEmpty() && end.tip.distanceToSqr(path.getLast().tip) > 25) path.clear();
            if (!path.isEmpty() && near && now - path.getLast().time > .49) {
                Matrix4f placement = new Matrix4f(actual).mul(local.apply(now).invert());
                double last = path.getLast().time;
                int steps = (int) Math.ceil((now - last) * 3);
                for (int i = 1; i < steps; i++) {
                    double t = last + (now - last) * i / steps;
                    path.add(cut(t, eye, new Matrix4f(placement).mul(local.apply(t)), item, edge));
                }
            }
            if (!path.isEmpty() && now - path.getLast().time < .001) path.removeLast();
            path.add(end);
        }
        if (path.size() < 2) return;
        var texture = style.texture(edge.family());
        if (!near) {
            distant.add(new Pending(this, texture, style, eye, now, life, hit));
            return;
        }
        paint(style, texture, eye, now, life, hit, own, true, buffers);
    }

    private void paint(
            Style style,
            ResourceLocation texture,
            Vec3 eye,
            double now,
            double life,
            double hit,
            boolean own,
            boolean near,
            MultiBufferSource buffers) {
        if (path.size() < 2) return;
        var out = buffers.getBuffer(RenderType.entityTranslucentEmissive(texture, false));
        float opacity = (float) (ClientSettings.get().trail() * (own ? .72 : 1) * style.opacity());
        Ribbon ribbon =
                new Ribbon(
                        out,
                        eye,
                        now,
                        life,
                        hit,
                        opacity,
                        style.width() * (own ? .88 : 1),
                        own,
                        style.profile(),
                        near);
        // Quadratic arcs share tangent and position at the midpoint of consecutive samples.
        Cut from = path.getFirst();
        Cut control = rounded(1, near);
        for (int i = 1; i < path.size() - 1; i++) {
            Cut next = rounded(i + 1, near);
            Cut to = control.mix(next, .5);
            Cut previous = from;
            int steps = near ? Math.clamp((int) Math.ceil((to.time - from.time) * 14), 2, 8) : 2;
            for (int j = 1; j <= steps; j++) {
                double t = (double) j / steps;
                Cut point = j == steps ? to : from.mix(control, t).mix(control.mix(to, t), t);
                ribbon.strip(previous, point);
                previous = point;
            }
            from = to;
            control = next;
        }
        ribbon.strip(from, path.getLast());
    }

    // Smooth the abrupt change of wrist speed over half a tick. Never displace the live edge.
    private Cut rounded(int i, boolean near) {
        Cut at = path.get(i);
        if (!near || i == path.size() - 1) return at;
        // Average on both sides with a continuous weight. A fixed number of neighbours
        // would change the radius with frame rate. Leave straight sections alone.
        Cut result = at;
        double total = .20;
        for (int a = i - 1, b = i + 1; a >= 0 && b < path.size(); a--, b++) {
            Cut left = path.get(a), right = path.get(b);
            double radius = Math.max(at.time - left.time, right.time - at.time) / .78;
            if (radius >= 1) break;
            double weight = (1 - radius * radius) * (1 - radius * radius);
            Cut chord = left.mix(right, (at.time - left.time) / (right.time - left.time));
            total += weight;
            result = result.mix(chord, weight / total);
        }
        return result;
    }

    static void boss(
            ResourceLocation id,
            double now,
            double hit,
            DoubleFunction<BossTrails.Edge> edge,
            MultiBufferSource buffers) {
        Style style = TrailFiles.styles().boss(id);
        double amount = ClientSettings.get().trail();
        double from = Math.max(0, Math.max(hit - 3, now - style.ticks()));
        double to = Math.min(now, hit + 3.3);
        if (amount <= 0 || to <= from) return;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        VertexConsumer out =
                buffers.getBuffer(
                        RenderType.entityTranslucentEmissive(style.texture("metal"), false));
        Ribbon ribbon =
                new Ribbon(
                        out,
                        eye,
                        now,
                        style.ticks(),
                        hit,
                        (float) (amount * style.opacity()),
                        style.width(),
                        false,
                        style.profile(),
                        true);
        Cut previous = null;
        for (double t = from; ; t = Math.min(t + STEP, to)) {
            BossTrails.Edge at = edge.apply(t);
            Cut point = new Cut(t, at.inside(), at.tip());
            if (previous != null) ribbon.strip(previous, point);
            if (t >= to) break;
            previous = point;
        }
    }

    private static Cut cut(
            double time, Vec3 eye, Matrix4f matrix, ItemGrip item, BladeModel.Edge edge) {
        matrix.mul(item.display());
        return new Cut(
                time,
                point(eye, matrix, edge.x(), edge.y()),
                point(eye, matrix, edge.tipX(), edge.tipY()));
    }

    private static Vec3 point(Vec3 eye, Matrix4f matrix, float x, float y) {
        Vector3f p = matrix.transformPosition(new Vector3f(x, y, 0));
        return eye.add(p.x, p.y, p.z);
    }

    private record Ribbon(
            VertexConsumer out,
            Vec3 eye,
            double now,
            double life,
            double hit,
            float opacity,
            double width,
            boolean own,
            Profile profile,
            boolean near) {
        void strip(Cut a, Cut b) {
            Vec3 step = b.tip.subtract(a.tip);
            double speed = step.length() / (b.time - a.time);
            float bright = opacity * (float) Math.clamp((speed - .055) * 3.6, 0, 1);
            if (bright < .01F || speed > 15) return;
            int stripes =
                    !near ? 1 : profile == Profile.CROWN ? 3 : profile == Profile.SPLIT ? 2 : 1;
            for (int stripe = 0; stripe < stripes; stripe++) {
                pair(bright, a, false, Vec3.ZERO, stripe);
                pair(bright, b, true, Vec3.ZERO, stripe);
            }
            // Seen edge on, the sheet disappears. Keep a thread of its first row on the tip.
            if (!near || profile == Profile.THREAD) return;
            double radius = own ? .0016 + .0025 * width : .003 + .007 * width;
            Vec3 rim = step.cross(a.tip.subtract(eye)).normalize().scale(radius);
            pair(bright, a, false, rim, 0);
            pair(bright, b, true, rim, 0);
        }

        // Fade an entire cross-section as it approaches the sight line in eye space.
        private static float clearAim(Vec3 a, Vec3 b) {
            Vec3 line = b.subtract(a);
            double square = line.x * line.x + line.y * line.y;
            double t =
                    square < 1e-9 ? 0 : Math.clamp(-(a.x * line.x + a.y * line.y) / square, 0, 1);
            Vec3 p = a.lerp(b, t);
            double radius = Math.hypot(p.x, p.y) / Math.max(.01, Math.abs(p.z));
            return (float) Math.clamp((radius - .018) / .052, 0, 1);
        }

        private void line(
                Vec3 tip,
                Vec3 full,
                double from,
                double to,
                float age,
                float alpha,
                boolean reverse) {
            vertex(out, tip.lerp(full, reverse ? from : to), age, 0, alpha);
            vertex(out, tip.lerp(full, reverse ? to : from), age, .05F, alpha);
        }

        private void pair(float bright, Cut cut, boolean reverse, Vec3 rim, int stripe) {
            float age = (float) Math.clamp((now - cut.time) / life, 0, 1);
            float alpha =
                    bright
                            * (1 - age * age)
                            * (float) Math.clamp((3.1 - Math.abs(cut.time - hit)) * 1.4, 0, 1);
            Vec3 tip = cut.tip.subtract(eye);
            boolean thread = rim != Vec3.ZERO;
            Vec3 inner =
                    thread
                            ? tip.subtract(rim)
                            : tip.lerp(cut.inside.subtract(eye), width * (1 - age * age * .42));
            if (thread) tip = tip.add(rim);
            if (own) alpha *= clearAim(inner, tip);
            float v =
                    thread || profile == Profile.THREAD
                            ? .06F
                            : profile == Profile.EDGE
                                    ? .18F
                                    : profile == Profile.BAND && width < .4 ? .54F : 1;
            if (near && !thread && (profile == Profile.SPLIT || profile == Profile.CROWN)) {
                Vec3 full = inner;
                inner = tip.lerp(full, profile == Profile.SPLIT ? .56 : .62);
                if (stripe == 1) {
                    line(tip, full, .74, .85, age, age < .86F ? alpha : 0, reverse);
                    return;
                }
                if (stripe == 2) {
                    line(tip, full, .94, 1, age, age < .64F ? alpha : 0, reverse);
                    return;
                }
            }
            vertex(out, reverse ? tip : inner, age, reverse ? 0 : v, alpha);
            vertex(out, reverse ? inner : tip, age, reverse ? v : 0, alpha);
        }
    }

    private static void vertex(VertexConsumer out, Vec3 v, float u, float t, float alpha) {
        out.addVertex((float) v.x, (float) v.y, (float) v.z)
                .setColor(1F, 1F, 1F, alpha)
                .setUv(u, t)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }
}
