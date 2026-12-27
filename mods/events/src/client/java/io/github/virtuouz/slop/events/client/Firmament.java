package io.github.virtuouz.slop.events.client;

import static io.github.virtuouz.slop.events.client.EventSkies.*;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.core.client.sky.SceneSkies.Frame;
import io.github.virtuouz.slop.events.client.EventSkies.Moon;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

final class Firmament {
    private static final ResourceLocation SCAR = texture("scar");
    private static final ResourceLocation CUT = texture("cut");
    private static final ResourceLocation DROP = texture("drop");
    private static final ResourceLocation RAIN = texture("rain");
    private static final ResourceLocation NEAR = texture("near");
    private static final ResourceLocation ECHO = texture("echo");
    private static final ResourceLocation RING = texture("ring");
    private static final ResourceLocation MIST = texture("mist");
    private static final ResourceLocation STARS = texture("stars");

    private static ResourceLocation texture(String name) {
        return id("textures/sky/" + name + ".png");
    }

    private final Matrix4f view;
    private final Frame frame;
    private final float time;
    private final float power;
    private final float dawn;

    Firmament(WorldRenderContext context, Frame frame) {
        view = new Matrix4f(context.positionMatrix()).scale(32);
        this.frame = frame;
        time = frame.time();
        power = frame.stage();
        dawn = frame.dawn();
    }

    void paint(Moon moon) {
        if (frame.opacity() <= 0) return;
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        try {
            int mid = blend(moon.high, 0x6b293c, dawn);
            int top = 0x0b081c;
            band(null, -1.57F, 0, frame.fog(), frame.fog(), 1, 0, 1);
            band(null, 0, .48F, frame.fog(), mid, 1, 0, 1);
            band(null, .48F, 1.571F, mid, top, 1, 0, 1);
            float drift = time / 24000;
            band(
                    STARS,
                    .01F,
                    1.32F,
                    0xffad89,
                    0xfdf6ff,
                    (moon == Moon.SLEEPER ? .65F : 1) - .08F * power,
                    drift,
                    1);
            boolean clouds = Minecraft.getInstance().options.getCloudsType() != CloudStatus.OFF;
            if (clouds) band(MIST, .02F, .95F, moon.horizon, 0xa94768, .84F, -drift * 2, 3);
            disc(moon);
            if (clouds) {
                band(MIST, -.13F, .28F, 0x3f142a, 0x49132c, .79F, drift * 3 + .52F, 4);
                band(MIST, -.28F, .22F, moon.horizon, 0xff9273, .65F, -drift * 5 + .27F, 5);
            }
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private void disc(Moon moon) {
        float rise = Math.min(1, power);
        float height = .14F + .165F * rise + .04F * power;
        float size = .122F + .027F * power;
        if (moon == Moon.SLEEPER) {
            height = .13F + .12F * rise;
            size = .215F + .068F * power;
        }
        Matrix4f face =
                new Matrix4f(view).rotateY(.04F - .025F * power).rotateZ(height - .27F * dawn);
        size *= 1 - .45F * dawn;
        float side = size * 1.7F;
        switch (moon) {
            case WOUND -> {
                panel(face, SCAR, side, side, 0, 1);
                float tear = Math.max(0, (power + .35F) / 3.35F) * (1 - dawn);
                panel(
                        face,
                        RAIN,
                        size * (.17F + .43F * tear),
                        size * tear * 1.3F,
                        -size * (.72F + tear * 1.3F),
                        Math.min(1, 3 * tear));
                if (tear > .15F) {
                    // Separate trails disappear into the cloud bank at different depths.
                    for (int i = 0; i < 6; i++) {
                        float fall = (time / 160 + i * .381966F) % 1;
                        float distance = .88F + tear * fall * 1.75F;
                        var stream =
                                new Matrix4f(face)
                                        .translate(0, 0, size * tear * (i - 2.5F) * .089F);
                        panel(
                                stream,
                                DROP,
                                .032F * size,
                                .21F * size,
                                -size * distance,
                                tear * Mth.sin(fall * Mth.PI));
                    }
                }
                panel(face, CUT, size * (.04F + .41F * tear), size * (.65F + .36F * tear), 0, 1);
            }
            case SLEEPER -> panel(face.rotateX(.18F - .105F * power), NEAR, side, side, 0, 1);
            case RING -> {
                float pulse = frame.soft() ? 0 : beat(time);
                float radius = side * (1 + .035F * pulse);
                for (int wave = 0; wave < 3; wave++) {
                    float strength = smooth(power - wave) * (1 - dawn);
                    float extent = side * (1.14F + .15F * wave + .05F * pulse);
                    var echo = new Matrix4f(face).rotateX(wave * 1.8F - time * Mth.TWO_PI / 3000);
                    panel(echo, ECHO, extent, extent, 0, strength);
                }
                panel(face.rotateX(time * Mth.TWO_PI / 2400), RING, radius, radius, 0, 1);
            }
        }
    }

    private void panel(
            Matrix4f plane,
            ResourceLocation texture,
            float width,
            float height,
            float y,
            float alpha) {
        if (alpha <= 0) return;
        var buffer = start(texture, alpha);
        buffer.addVertex(plane, 1, y + height, -width).setUv(0, 0).setColor(-1);
        buffer.addVertex(plane, 1, y - height, -width).setUv(0, 1).setColor(-1);
        buffer.addVertex(plane, 1, y - height, width).setUv(1, 1).setColor(-1);
        buffer.addVertex(plane, 1, y + height, width).setUv(1, 0).setColor(-1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    private static final int SEGMENTS = 64;

    private void band(
            ResourceLocation texture,
            float bottom,
            float top,
            int low,
            int high,
            float alpha,
            float offset,
            int repeats) {
        var buffer = start(texture, alpha);
        for (int i = 0; i < SEGMENTS; i++) {
            corner(buffer, i, bottom, low, texture != null, offset, repeats, 1);
            corner(buffer, i, top, high, texture != null, offset, repeats, 0);
            corner(buffer, i + 1, top, high, texture != null, offset, repeats, 0);
            corner(buffer, i + 1, bottom, low, texture != null, offset, repeats, 1);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    private void corner(
            BufferBuilder buffer,
            int i,
            float elevation,
            int color,
            boolean textured,
            float offset,
            int repeats,
            int v) {
        float u = i / (float) SEGMENTS;
        float r = Mth.cos(elevation);
        buffer.addVertex(
                view, r * Mth.cos(u * Mth.TWO_PI), Mth.sin(elevation), r * Mth.sin(u * Mth.TWO_PI));
        if (textured) buffer.setUv(u * repeats + offset, v);
        buffer.setColor(0xff000000 | color);
    }

    private BufferBuilder start(ResourceLocation texture, float alpha) {
        RenderSystem.setShaderColor(1, 1, 1, alpha * frame.opacity());
        if (texture == null) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            return Tesselator.getInstance()
                    .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        }
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        return Tesselator.getInstance()
                .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }
}
