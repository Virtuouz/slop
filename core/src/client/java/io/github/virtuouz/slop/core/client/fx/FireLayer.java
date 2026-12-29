package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.impl.fx.FireField;
import io.github.virtuouz.slop.core.impl.fx.FirePlan;
import io.github.virtuouz.slop.core.impl.fx.HeatPicture;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Paint in camera space. The corners are projected back into the world at the depth of the fire.
 */
final class FireLayer implements FxLayer {
    private static int requests, first;
    private final FirePlan plan;
    private final FireField field;
    private HeatPicture image;
    private FlamePictures.Picture texture;
    private final Vector3f side = new Vector3f(), up = new Vector3f(), look = new Vector3f();
    private Vec3 eye = Vec3.ZERO;
    private boolean visible;
    private int level = -1;
    private int ticks;
    private int requested;
    private int last = -100;
    private int sample = -1;

    FireLayer(FirePlan plan) {
        this.plan = plan;
        field = new FireField(plan, 17);
    }

    static void nextPicture() {
        first = requests <= FlamePictures.A_PICTURE ? 0 : (first + 1) % requests;
        requests = 0;
    }

    @Override
    public void tick(FxDraw d) {
        ticks++;
        // Release the texture when dropped by the range or effect budget.
        if (ticks - requested > 3) {
            close();
            level = -1;
        } else if (level != d.level) {
            close();
            level = d.level;
            image = new HeatPicture(level);
            texture = FlamePictures.lend(image.size, image.size);
            visible = false;
            last = -100;
        }
        field.tick(d.at.at(), d.to == null ? d.at.at() : d.to.at(), d.level, d.in.get("end") == 0);
    }

    @Override
    public void close() {
        if (texture != null) FlamePictures.giveBack(texture);
        texture = null;
        image = null;
    }

    @Override
    public void draw(FxDraw d) {
        requested = ticks;
        if (texture == null) return;
        float alpha = Math.clamp(d.alpha * plan.alpha().at(d.in), 0, 1);
        if (alpha <= 0) return;
        // No more than three samples a tick, even on a fast display.
        int samples = level == 0 ? 3 : 1;
        int phase = Math.min(samples - 1, (int) (d.partialTick * samples));
        int now = ticks * 3 + phase;
        if (level == 0 ? sample != now : ticks - last >= level) {
            float partial = (phase + .5F) / samples;
            long began = System.nanoTime();
            Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            if (!image.project(
                    field,
                    partial,
                    d.eye,
                    camera.getLeftVector(),
                    camera.getUpVector(),
                    camera.getLookVector(),
                    d.width,
                    d.height)) {
                visible = false;
                return;
            }
            if (requests++ >= first && FlamePictures.mayPaint()) {
                sample = now;
                last = ticks;
                side.set(camera.getLeftVector());
                up.set(camera.getUpVector());
                look.set(camera.getLookVector());
                eye = d.eye;
                image.paintVisible(field, partial, d.in, side, up);
                visible = true;
                FxStats.heatNanos += System.nanoTime() - began;
                texture.paint(image.cover, image.light);
                FxStats.paintNanos += System.nanoTime() - began;
            }
        }
        if (!visible) return;
        for (int pass = 0; pass < 2; pass++) {
            boolean light = pass == 1;
            VertexConsumer out = light ? d.light(texture.id) : d.cover(texture.id);
            int c = light ? (int) (255 * alpha * d.added) : 255;
            int a = light ? 255 : (int) (255 * alpha);
            for (int k = 0; k < image.tiles; k++) {
                if (!image.occupied[k]) continue;
                vertex(d, out, k, 0, c, a, light);
                vertex(d, out, k, 2, c, a, light);
                vertex(d, out, k, 3, c, a, light);
                vertex(d, out, k, 1, c, a, light);
            }
        }
    }

    private void vertex(
            FxDraw d, VertexConsumer out, int k, int corner, int c, int a, boolean light) {
        int i = corner & 1, j = corner >> 1;
        float x = (k % image.stride + i) * HeatPicture.TILE,
                y = (k / image.stride + j) * HeatPicture.TILE;
        float u = (image.tileX[k] + i) * HeatPicture.TILE * image.pixel;
        float v = (image.tileY[k] + j) * HeatPicture.TILE * image.pixel;
        float z = image.depth[k * 4 + corner];
        d.vertices++;
        out.addVertex(
                        (float) (eye.x - d.eye.x) + z * look.x + side.x * u + up.x * v,
                        (float) (eye.y - d.eye.y) + z * look.y + side.y * u + up.y * v,
                        (float) (eye.z - d.eye.z) + z * look.z + side.z * u + up.z * v)
                .setColor(c, c, c, a)
                .setUv((light ? .5F : 0) + x / (2 * image.size), y / image.size)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }
}
