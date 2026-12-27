package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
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
 * One hand's last tenth of a second. Keep the samples in world space, or eye space for the owner.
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
        double life = (own ? 1.95 : 2.60) + .12 * edge.form();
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
        String texture =
                switch (edge.family()) {
                    case "bone", "arcane" -> edge.family();
                    default -> "metal";
                };
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(
                        SlopCombat.MOD_ID, "textures/trail/" + texture + ".png");
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(id, false));
        float opacity = (float) (amount * (own ? .69 : 1) * (.84 + .04 * edge.form()));
        Cut previous = null;
        for (Cut point : path) {
            if (previous != null) strip(out, eye, now, life, hit, opacity, previous, point);
            previous = point;
        }
        if (now < hit + 3.3 && previous != null && now > previous.time + .0001) {
            strip(
                    out,
                    eye,
                    now,
                    life,
                    hit,
                    opacity,
                    previous,
                    cut(now, eye, new Matrix4f(actual), item, edge));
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

    private static void strip(
            VertexConsumer out,
            Vec3 eye,
            double now,
            double life,
            double hit,
            float opacity,
            Cut a,
            Cut b) {
        double speed = a.tip.distanceTo(b.tip) / (b.time - a.time);
        float bright = opacity * (float) Math.clamp((speed - .055) * 3.6, 0, 1);
        if (bright < .01F || speed > 15) return;
        pair(out, eye, now, life, hit, bright, a, false);
        pair(out, eye, now, life, hit, bright, b, true);
    }

    private static void pair(
            VertexConsumer out,
            Vec3 eye,
            double now,
            double life,
            double hit,
            float opacity,
            Cut cut,
            boolean reverse) {
        float age = (float) Math.clamp((now - cut.time) / life, 0, 1);
        float alpha =
                opacity
                        * (1 - age * age)
                        * (float) Math.clamp((3.1 - Math.abs(cut.time - hit)) * 1.4, 0, 1);
        Vec3 tip = cut.tip.subtract(eye);
        Vec3 inner = cut.inside.subtract(eye).lerp(tip, age * age * .42);
        vertex(out, reverse ? tip : inner, age, reverse ? 0 : 1, alpha);
        vertex(out, reverse ? inner : tip, age, reverse ? 1 : 0, alpha);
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
