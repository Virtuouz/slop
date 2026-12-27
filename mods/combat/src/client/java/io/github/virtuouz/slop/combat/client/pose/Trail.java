package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Style;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.ArrayDeque;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * One hand's recent edge positions. Keep the samples in world space, or eye space for the owner.
 */
final class Trail {
    private static final double STEP = 1.0 / 12;

    private record Cut(double time, Vec3 inside, Vec3 tip) {}

    private final ArrayDeque<Cut> path = new ArrayDeque<>();
    private long start = -1;
    private boolean eyes;
    private double last;
    private Vec3 origin = Vec3.ZERO;
    private Matrix4f root = new Matrix4f();

    void draw(
            Style style,
            long swing,
            double now,
            double hit,
            boolean own,
            ItemGrip item,
            Matrix4f actual,
            MultiBufferSource buffers,
            DoubleFunction<Matrix4f> local) {
        double amount = ClientSettings.get().trail();
        BladeModel.Edge edge = item.edge().orElse(null);
        if (amount <= 0 || edge == null) return;
        double life = style.ticks() * (own ? .92 : 1);
        double width = style.width() * (own ? .88 : 1);
        Vec3 eye =
                own
                        ? Vec3.ZERO
                        : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (start != swing
                || eyes != own
                || now < last
                || now - last > life
                || eye.distanceToSqr(origin) > 64) {
            path.clear();
            start = swing;
            eyes = own;
        }
        while (!path.isEmpty() && path.getFirst().time < now - life) path.removeFirst();
        if (now < hit + 3.3) {
            // Remove the pose of the weapon from its actual matrix. This leaves the player's
            // placement, including the renderer's own scale, view bobbing and body turns.
            Matrix4f placement = new Matrix4f(actual).mul(local.apply(now).invert());
            double from =
                    path.isEmpty()
                            ? Math.max(swing, Math.max(hit - 3, now - life))
                            : path.getLast().time + STEP;
            Vec3 move = origin.subtract(eye);
            if (path.isEmpty()) {
                root.set(placement);
            } else {
                root.translateLocal((float) move.x, (float) move.y, (float) move.z);
            }
            for (double t = from; t < now - .0001; t += STEP) {
                float part =
                        path.isEmpty() || now <= last
                                ? 1
                                : (float) Math.clamp((t - last) / (now - last), 0, 1);
                Matrix4f sample = new Matrix4f(root).lerp(placement, part).mul(local.apply(t));
                path.addLast(cut(t, eye, sample, item, edge));
            }
            root = placement;
            origin = eye;
            last = now;
        }
        if (path.isEmpty()) return;
        ResourceLocation id = style.texture(edge.family());
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(id, false));
        float opacity = (float) (amount * (own ? .67 : 1) * style.opacity());
        Ribbon ribbon = new Ribbon(out, eye, now, life, hit, opacity, width, own);
        Cut previous = null;
        for (Cut point : path) {
            if (previous != null) ribbon.strip(previous, point);
            previous = point;
        }
        if (now < hit + 3.3 && previous != null && now > previous.time + .0001) {
            ribbon.strip(previous, cut(now, eye, new Matrix4f(actual), item, edge));
        }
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
                        false);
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
            boolean own) {
        void strip(Cut a, Cut b) {
            Vec3 step = b.tip.subtract(a.tip);
            double speed = step.length() / (b.time - a.time);
            float bright = opacity * (float) Math.clamp((speed - .055) * 3.6, 0, 1);
            if (bright < .01F || speed > 15) return;
            pair(bright, a, false, Vec3.ZERO);
            pair(bright, b, true, Vec3.ZERO);
            // Seen edge on, the sheet disappears. Keep a thread of its first row on the tip.
            double radius = own ? .0016 + .0025 * width : .003 + .007 * width;
            Vec3 rim = step.cross(a.tip.subtract(eye)).normalize().scale(radius);
            pair(bright, a, false, rim);
            pair(bright, b, true, rim);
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

        private void pair(float bright, Cut cut, boolean reverse, Vec3 rim) {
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
            float v = thread ? .06F : 1;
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
