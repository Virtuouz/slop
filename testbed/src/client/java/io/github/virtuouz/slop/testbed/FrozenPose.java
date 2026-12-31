package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteOrder;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Keep the renderer's solved vertices, including the armour layers and both item sockets. */
final class FrozenPose implements AutoCloseable {
    private static ShaderInstance composite;
    private static TextureTarget mask;
    private final Map<RenderType, VertexBuffer> parts = new LinkedHashMap<>();

    private final Vector3f low = new Vector3f(Float.POSITIVE_INFINITY);
    private final Vector3f high = new Vector3f(Float.NEGATIVE_INFINITY);

    static void register() {
        CoreShaderRegistrationCallback.EVENT.register(context ->
                context.register(
                        ResourceLocation.parse("slop_testbed:echo"),
                        DefaultVertexFormat.POSITION,
                        shader -> composite = shader));
        ClientLifecycleEvents.CLIENT_STOPPING.register(game -> {
            if (mask != null) mask.destroyBuffers();
        });
    }

    private static final class Batch {
        final ByteBufferBuilder bytes = new ByteBufferBuilder(8192);
        final BufferBuilder vertices;

        Batch(RenderType type) {
            vertices = new BufferBuilder(bytes, type.mode(), type.format());
        }
    }

    static FrozenPose capture(LivingEntity actor, float partial) {
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(actor);
        var stack = new PoseStack();
        var offset = renderer.getRenderOffset(actor, partial);
        stack.translate(offset.x, offset.y, offset.z);
        Map<RenderType, Batch> batches = new LinkedHashMap<>();
        FrozenPose result = new FrozenPose();
        try {
            renderer.render(
                    actor,
                    actor.getViewYRot(partial),
                    partial,
                    stack,
                    type -> batches.computeIfAbsent(type, Batch::new).vertices,
                    LightTexture.FULL_BRIGHT);
            batches.forEach((type, batch) -> {
                // Keep textured geometry. Leave labels, glint and combat trails behind.
                if (type.format() != DefaultVertexFormat.NEW_ENTITY) return;
                var mesh = batch.vertices.build();
                if (mesh == null) return;
                // NEW_ENTITY starts with three position floats in model space.
                var bytes = mesh.vertexBuffer().order(ByteOrder.nativeOrder());
                Vector3f point = new Vector3f();
                for (int i = 0; i < bytes.limit(); i += type.format().getVertexSize()) {
                    point.set(bytes.getFloat(i), bytes.getFloat(i + 4), bytes.getFloat(i + 8));
                    result.low.min(point);
                    result.high.max(point);
                }
                VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                result.parts.put(type, buffer);
                buffer.bind();
                buffer.upload(mesh);
            });
            return result;
        } catch (RuntimeException failure) {
            result.close();
            throw failure;
        } finally {
            VertexBuffer.unbind();
            batches.values().forEach(batch -> batch.bytes.close());
        }
    }

    void draw(Matrix4f model, int color, int rim, float width, float alpha, boolean additive) {
        if (parts.isEmpty() || composite == null) return;
        var scene = Minecraft.getInstance().getMainRenderTarget();
        if (mask == null) {
            mask = new TextureTarget(scene.width, scene.height, true, Minecraft.ON_OSX);
        } else if (mask.width != scene.width || mask.height != scene.height) {
            mask.resize(scene.width, scene.height, Minecraft.ON_OSX);
        }
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(model);
        float pixels = width * scene.height / 720;
        if (!clip(view, scene.width, scene.height, pixels)) return;
        try {
            paint(view, color, rim, pixels, alpha, additive);
        } finally {
            RenderSystem.disableScissor();
        }
    }

    // Bound the clear, depth copy and composite together. Keep the full viewport at the eye plane.
    private boolean clip(Matrix4f view, int w, int h, float pixels) {
        Matrix4f clip = new Matrix4f(RenderSystem.getProjectionMatrix()).mul(view);
        Vector4f corner = new Vector4f();
        float left = w, bottom = h, right = 0, top = 0;
        for (int i = 0; i < 8; i++) {
            corner.set(
                            (i & 1) == 0 ? low.x : high.x,
                            (i & 2) == 0 ? low.y : high.y,
                            (i & 4) == 0 ? low.z : high.z,
                            1)
                    .mul(clip);
            if (corner.w <= 0) return true;
            float x = (1 + corner.x / corner.w) * w / 2;
            float y = (1 + corner.y / corner.w) * h / 2;
            left = Math.min(left, x);
            bottom = Math.min(bottom, y);
            right = Math.max(right, x);
            top = Math.max(top, y);
        }
        if (right <= 0 || top <= 0 || left >= w || bottom >= h) return false;
        float pad = 2 + Math.abs(pixels);
        int x = (int) Math.max(0, left - pad);
        int y = (int) Math.max(0, bottom - pad);
        RenderSystem.enableScissor(
                x, y, (int) Math.min(w, right + pad) - x, (int) Math.min(h, top + pad) - y);
        return true;
    }

    private void paint(
            Matrix4f view, int color, int rim, float pixels, float alpha, boolean additive) {
        var scene = Minecraft.getInstance().getMainRenderTarget();
        // Resolve cutouts and overlapping limbs once, without writing into the world's depth.
        mask.clear(Minecraft.ON_OSX);
        mask.copyDepthFrom(scene);
        try {
            parts.forEach((type, buffer) -> {
                type.setupRenderState();
                try {
                    mask.bindWrite(false);
                    buffer.bind();
                    buffer.drawWithShader(
                            view, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
                } finally {
                    type.clearRenderState();
                }
            });
        } finally {
            VertexBuffer.unbind();
            scene.bindWrite(false);
        }
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        try {
            if (additive) RenderSystem.blendFunc(770, 1);
            else RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(() -> composite);
            RenderSystem.setShaderTexture(0, mask.getColorTextureId());
            tint("Fill", color, alpha);
            tint("Rim", rim, pixels);
            var quad =
                    Tesselator.getInstance()
                            .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            quad.addVertex(-1, -1, 0);
            quad.addVertex(1, -1, 0);
            quad.addVertex(1, 1, 0);
            quad.addVertex(-1, 1, 0);
            BufferUploader.drawWithShader(quad.buildOrThrow());
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
        }
    }

    private static void tint(String name, int rgb, float w) {
        composite
                .safeGetUniform(name)
                .set((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, w);
    }

    @Override
    public void close() {
        parts.values().forEach(VertexBuffer::close);
        parts.clear();
    }
}
