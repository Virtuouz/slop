package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;

/** Soft volumes and sharp cuts share the world's depth buffer but never seal it. */
final class CourtRenderer {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private final Vec3 eye;
    private final BufferBuilder mesh =
            Tesselator.getInstance()
                    .begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

    private CourtRenderer(Vec3 eye) {
        this.eye = eye;
    }

    static void draw(Vec3 eye, List<CourtLight> lights, double time) {
        var visible =
                lights.stream()
                        .filter(l -> l.phase(time) >= 0 && l.phase(time) < 1)
                        .sorted(
                                Comparator.comparingDouble(
                                        l -> -eye.distanceToSqr(Scene.point(l.at()))))
                        .toList();
        if (visible.isEmpty()) return;
        var painter = new CourtRenderer(eye);
        for (var light : visible) {
            if (light.kind().equals("field")) painter.field(light, time);
        }
        for (var light : visible) {
            double u = light.phase(time);
            if (light.kind().equals("cage")) painter.cage(light, u);
            if (light.kind().equals("chord"))
                painter.cut(
                        Scene.point(light.at()),
                        Scene.point(light.to()),
                        light.width(),
                        envelope(u),
                        0x6acfff);
        }
        var data = painter.mesh.build();
        if (data == null) return;
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferUploader.drawWithShader(data);
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
        }
    }

    private static double envelope(double u) {
        return Math.clamp(Math.min(8 * u, 4 * (1 - u)), 0, 1);
    }

    private void vertex(Vec3 p, int rgb, double opacity) {
        mesh.addVertex((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z))
                .setColor(rgb | (int) (255 * Math.clamp(opacity, 0, 1)) << 24);
    }

    private void strip(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double inner, double outer) {
        vertex(a, rgb, inner);
        vertex(b, rgb, inner);
        vertex(c, rgb, outer);
        vertex(c, rgb, outer);
        vertex(d, rgb, outer);
        vertex(a, rgb, inner);
    }

    private static Vec3 radial(double angle) {
        return new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    private void mist(Vec3 p, double size, int rgb, double alpha) {
        Vec3 normal = eye.subtract(p).normalize();
        Vec3 right =
                normal.cross(Math.abs(normal.y) > .99 ? new Vec3(1, 0, 0) : UP)
                        .normalize()
                        .scale(size);
        Vec3 top = right.cross(normal);
        Vec3 prev = p.add(right);
        for (int i = 1; i <= 12; i++) {
            double angle = i * Math.PI / 6;
            Vec3 now = p.add(right.scale(Math.cos(angle))).add(top.scale(Math.sin(angle)));
            vertex(p, rgb, alpha);
            vertex(prev, rgb, 0);
            vertex(now, rgb, 0);
            prev = now;
        }
    }

    private void cage(CourtLight light, double u) {
        Vec3 center = Scene.point(light.at());
        double r = light.radius();
        var random = new Random(light.seed());
        // Spherical distribution keeps the smoke deep even from a grazing angle.
        for (int i = 0; i < 105; i++) {
            Vec3 direction = direction(random);
            double distance = Math.cbrt(random.nextDouble()) * (.61 + .25 * u);
            Vec3 p = center.add(direction.scale(r * distance)).add(0, .18 * r * u, 0);
            mist(
                    p,
                    r * (.22 + .44 * random.nextDouble()),
                    i % 4 == 0 ? 0x090128 : i % 3 == 0 ? 0x5022ff : 0x2705c8,
                    .33 * envelope((u + .045) * 1.12));
        }
        for (int i = 0; i < 9; i++) {
            Vec3 foot = center.add(direction(random).scale(r * random.nextDouble() * .58));
            Vec3 half = direction(random).scale(r * (.66 + .75 * random.nextDouble()));
            double age = (u - .13 - i * .048) / .47;
            double opacity = envelope(age);
            if (opacity > 0)
                cut(
                        foot.subtract(half),
                        foot.add(half),
                        (.032 + .06 * (1 - age)) * r / 1.6,
                        opacity,
                        0xb288ff);
        }
    }

    private static Vec3 direction(Random random) {
        double y = random.nextDouble() * 2 - 1;
        return radial(random.nextDouble() * 2 * Math.PI).scale(Math.sqrt(1 - y * y)).add(0, y, 0);
    }

    private void cut(Vec3 a, Vec3 b, double width, double opacity, int glow) {
        Vec3 mid = a.lerp(b, .5);
        Vec3 side = b.subtract(a).cross(eye.subtract(mid)).normalize().scale(width * opacity);
        for (int layer = 3; layer >= 1; layer--) {
            Vec3 delta = side.scale(layer == 1 ? .5 : layer == 2 ? 1 : 2.7);
            int color = layer == 1 ? 0xfffaff : glow;
            double alpha = opacity / (layer * layer);
            strip(mid.subtract(delta), mid.add(delta), a, a, color, alpha, .2 * alpha);
            strip(mid.subtract(delta), mid.add(delta), b, b, color, alpha, .2 * alpha);
        }
    }

    private void field(CourtLight light, double time) {
        Vec3 center = Scene.point(light.at()).add(0, .018, 0);
        double radius = light.radius();
        double power = envelope(light.phase(time));
        double pulse = light.pulse(time);
        for (int i = 0; i < 192; i++) {
            Vec3 a = radial(i * Math.PI / 96);
            Vec3 b = radial((i + 1) * Math.PI / 96);
            Vec3 p = center.add(a.scale(radius));
            Vec3 q = center.add(b.scale(radius));
            strip(center, center, p, q, 0x102560, .33 * power, .55 * power);
            // The reflected band rolls inward as the rim flares.
            double peak = radius * (.92 - .84 * pulse);
            Vec3 x = center.add(a.scale(peak));
            Vec3 y = center.add(b.scale(peak));
            double shine = power * (.055 + .21 * pulse);
            strip(x, y, center, center, 0x85baff, shine, 0);
            strip(x, y, q, p, 0x85baff, shine, 0);
            strip(p, q, q.add(0, 1.8, 0), p.add(0, 1.8, 0), 0x282bff, power, 0);
            strip(p, q, q.add(0, .48, 0), p.add(0, .48, 0), 0xecffff, power, 0);
            strip(p, q, q.subtract(b.scale(1.6)), p.subtract(a.scale(1.6)), 0x99dfff, power, 0);
            strip(
                    p,
                    q,
                    q.subtract(b.scale(.35)),
                    p.subtract(a.scale(.35)),
                    0xffffff,
                    power,
                    .5 * power);
        }
        var random = new Random(light.seed());
        for (int i = 0; i < light.spokes(); i++) {
            Vec3 ray = radial(Math.toRadians(light.yaw()) + i * 2 * Math.PI / light.spokes());
            Vec3 side = ray.cross(UP);
            Vec3 end = center.add(ray.scale(radius));
            for (int sign : new int[] {-1, 1}) {
                Vec3 offset = side.scale(sign * .76);
                strip(center, end, end.add(offset), center.add(offset), 0x529cff, .68 * power, 0);
            }
            strip(
                    center.add(side.scale(.085)),
                    end.add(side.scale(.085)),
                    end.subtract(side.scale(.085)),
                    center.subtract(side.scale(.085)),
                    0x98dcff,
                    .71 * power,
                    .71 * power);
            for (double s = .1; s < radius; s += .52) {
                Vec3 p = center.add(ray.scale(s));
                Vec3 q =
                        center.add(
                                ray.scale(Math.min(radius, s + .28 + .21 * random.nextDouble())));
                Vec3 w = side.scale(.1 + .15 * random.nextDouble());
                strip(
                        p.add(w),
                        q.add(w),
                        q.subtract(w),
                        p.subtract(w),
                        0xc7faff,
                        power * .69,
                        power * .5);
                mist(p, .54, 0x87caff, .56 * power);
            }
        }
    }
}
