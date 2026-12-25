package io.github.virtuouz.slop.bosses.client.hole;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.hole.BlackHole;
import io.github.virtuouz.slop.bosses.hole.HoleLook;
import io.github.virtuouz.slop.bosses.hole.HolePhase;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;

/**
 * Draws the black holes after the rest of the world: plain textured quads and colored ones, with
 * the game's own shaders. What is in front still hides them.
 */
final class HoleRenderer {
    // Grid cells between the corners of the mesh the picture is stretched on.
    private static final int MESH = 6;

    private final HolePainter painter = new HolePainter();
    private final HolePainter.View view = new HolePainter.View();
    private final Map<Integer, Sheet> sheets = new HashMap<>();
    private int made;

    private record Sheet(ResourceLocation id, DynamicTexture texture, int width, int height) {}

    void render(WorldRenderContext context) {
        List<BlackHole> holes = new ArrayList<>();
        for (Entity entity : context.world().entitiesForRendering()) {
            if (entity instanceof BlackHole hole) {
                holes.add(hole);
            }
        }
        sheets.entrySet()
                .removeIf(entry -> {
                    boolean gone = holes.stream().noneMatch(hole -> hole.getId() == entry.getKey());
                    if (gone) {
                        release(entry.getValue());
                    }
                    return gone;
                });
        if (holes.isEmpty()) {
            return;
        }
        Vec3 camera = context.camera().getPosition();
        holes.sort(Comparator.comparingDouble((BlackHole hole) -> -hole.distanceToSqr(camera)));

        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        stack.mul(context.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        try {
            holes.forEach(hole -> draw(context, hole, camera));
        } finally {
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    void forget() {
        sheets.values().forEach(HoleRenderer::release);
        sheets.clear();
    }

    private static void release(Sheet sheet) {
        Minecraft.getInstance().getTextureManager().release(sheet.id);
    }

    private void draw(WorldRenderContext context, BlackHole hole, Vec3 camera) {
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
        Vec3 eye = camera.subtract(hole.getPosition(partial));
        HolePhase phase = hole.phase(partial);
        HoleLook own = hole.look();
        HoleLook look = own.rocked(hole.seconds(partial));
        double seconds = own.turningSeconds(hole.seconds(partial));
        var window = Minecraft.getInstance().getMainRenderTarget();
        Matrix4f projection = context.projectionMatrix();
        double cell =
                cell(look, eye.length(), projection, window.height)
                        * 2
                        / (projection.m11() * (double) window.height);

        Runnable picture =
                picture(hole, look, phase, seconds, eye, window.width, window.height, context);

        BufferBuilder dust =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Vec3 right = new Vec3(context.camera().getLeftVector()).scale(-1);
        Vec3 up = new Vec3(context.camera().getUpVector());
        HoleDust.draw(dust, look, phase, seconds, eye, right, up, cell);
        MeshData mesh = dust.build();
        if (mesh != null) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferUploader.drawWithShader(mesh);
        }
        if (picture != null) {
            // Once more, for the depth alone. Shader packs add their sky, clouds and fog by it
            // afterwards, and would lay them over the sphere.
            RenderSystem.colorMask(false, false, false, false);
            RenderSystem.depthMask(true);
            picture.run();
            RenderSystem.depthMask(false);
            RenderSystem.colorMask(true, true, true, true);
        }
    }

    // Paints and draws the picture, and gives back how to draw it again.
    @Nullable
    private Runnable picture(
            BlackHole hole,
            HoleLook look,
            HolePhase phase,
            double seconds,
            Vec3 eye,
            int width,
            int height,
            WorldRenderContext context) {
        double distance = eye.length();
        double extent = HolePainter.extent(look);
        Matrix4f matrix = new Matrix4f(context.projectionMatrix()).mul(context.positionMatrix());

        // The part of the screen it can be on. All of it from close by.
        float left = -1;
        float right = 1;
        float bottom = -1;
        float top = 1;
        if (distance > extent * 1.2) {
            // The corners of a square facing the eye that just holds it.
            Vec3 toward = eye.scale(-1 / distance);
            Vec3 side =
                    toward.cross(Math.abs(toward.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0))
                            .normalize();
            Vec3 other = side.cross(toward);
            double half = extent * distance / Math.sqrt(distance * distance - extent * extent);
            float minX = Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            boolean behind = false;
            Vector4f corner = new Vector4f();
            for (int i = 0; i < 4; i++) {
                Vec3 at =
                        side.scale((i & 1) == 0 ? -half : half)
                                .add(other.scale((i & 2) == 0 ? -half : half))
                                .subtract(eye);
                corner.set((float) at.x, (float) at.y, (float) at.z, 1);
                matrix.transform(corner);
                if (corner.w < 0.05F) {
                    behind = true;
                } else {
                    minX = Math.min(minX, corner.x / corner.w);
                    maxX = Math.max(maxX, corner.x / corner.w);
                    minY = Math.min(minY, corner.y / corner.w);
                    maxY = Math.max(maxY, corner.y / corner.w);
                }
            }
            if (!behind) {
                left = Math.max(-1, minX);
                right = Math.min(1, maxX);
                bottom = Math.max(-1, minY);
                top = Math.min(1, maxY);
            }
        }
        if (left >= right || bottom >= top) {
            return null;
        }

        int cell = cell(look, distance, context.projectionMatrix(), height);
        int x0 = (int) ((left + 1) / 2 * width) / cell;
        int x1 = (int) Math.ceil((right + 1) / 2 * width / cell);
        int y0 = (int) ((1 - top) / 2 * height) / cell;
        int y1 = (int) Math.ceil((1 - bottom) / 2 * height / cell);
        view.width = x1 - x0;
        view.height = y1 - y0;
        if (view.width <= 0 || view.height <= 0) {
            return null;
        }
        float stepX = 2F * cell / width;
        float stepY = -2F * cell / height;
        float fromX = -1 + x0 * stepX;
        float fromY = 1 + y0 * stepY;

        Matrix4f back = matrix.invert(new Matrix4f());
        Vec3 base = direction(back, fromX, fromY);
        Vec3 across = direction(back, fromX + stepX, fromY).subtract(base);
        Vec3 down = direction(back, fromX, fromY + stepY).subtract(base);
        view.eyeX = eye.x;
        view.eyeY = eye.y;
        view.eyeZ = eye.z;
        view.baseX = base.x;
        view.baseY = base.y;
        view.baseZ = base.z;
        view.rightX = across.x;
        view.rightY = across.y;
        view.rightZ = across.z;
        view.downX = down.x;
        view.downY = down.y;
        view.downZ = down.z;
        boolean hideFlashes = Minecraft.getInstance().options.hideLightningFlash().get();
        painter.paint(view, look, phase, seconds, hideFlashes ? 0.3 : 1);

        Sheet sheet = sheet(hole.getId(), view.width, view.height);
        NativeImage image = sheet.texture.getPixels();
        for (int y = 0; y < view.height; y++) {
            for (int x = 0; x < view.width; x++) {
                image.setPixelRGBA(x, y, painter.pixels[y * view.width + x]);
            }
        }
        sheet.texture.bind();
        image.upload(0, 0, 0, 0, 0, view.width, view.height, false, false);

        Runnable mesh = () -> mesh(back, fromX, fromY, stepX, stepY, sheet);
        mesh.run();
        return mesh;
    }

    private void mesh(
            Matrix4f back, float fromX, float fromY, float stepX, float stepY, Sheet sheet) {
        BufferBuilder buffer =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int y = 0; y < view.height; y += MESH) {
            int below = Math.min(view.height, y + MESH);
            for (int x = 0; x < view.width; x += MESH) {
                int next = Math.min(view.width, x + MESH);
                corner(buffer, back, fromX, fromY, stepX, stepY, sheet, x, y);
                corner(buffer, back, fromX, fromY, stepX, stepY, sheet, x, below);
                corner(buffer, back, fromX, fromY, stepX, stepY, sheet, next, below);
                corner(buffer, back, fromX, fromY, stepX, stepY, sheet, next, y);
            }
        }
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, sheet.id);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    // The picture is made of coarse pixels of the screen, larger the larger the hole is on it.
    private static int cell(HoleLook look, double distance, Matrix4f projection, int height) {
        double onScreen = look.radius() / distance * projection.m11() * height / 2;
        return Math.clamp(
                Math.round(onScreen / 36),
                Math.max(2, Math.round(height / 240F)),
                Math.max(2, Math.round(height / 144F)));
    }

    // A corner of the mesh, as far off as what is painted there, so that the world can be in front.
    private void corner(
            BufferBuilder buffer,
            Matrix4f back,
            float fromX,
            float fromY,
            float stepX,
            float stepY,
            Sheet sheet,
            int x,
            int y) {
        float ndcX = fromX + x * stepX;
        float ndcY = fromY + y * stepY;
        Vec3 near = point(back, ndcX, ndcY, -1);
        Vec3 ray = point(back, ndcX, ndcY, 1).subtract(near);
        double length = ray.length();
        double depth =
                painter.depth[
                        Math.min(y, view.height - 1) * view.width + Math.min(x, view.width - 1)];
        // Never past what the game draws at all.
        Vec3 at = near.add(ray.scale(Math.min(depth, length * 0.95) / length));
        buffer.addVertex((float) at.x, (float) at.y, (float) at.z)
                .setUv(x / (float) sheet.width, y / (float) sheet.height);
    }

    private static Vec3 direction(Matrix4f back, float x, float y) {
        return point(back, x, y, 1).subtract(point(back, x, y, -1));
    }

    private static Vec3 point(Matrix4f back, float x, float y, float z) {
        Vector4f point = back.transform(new Vector4f(x, y, z, 1));
        return new Vec3(point.x / point.w, point.y / point.w, point.z / point.w);
    }

    private Sheet sheet(int entity, int width, int height) {
        Sheet sheet = sheets.get(entity);
        if (sheet != null && sheet.width >= width && sheet.height >= height) {
            return sheet;
        }
        // With room to spare, so that walking towards it doesn't make a new one every frame.
        int wide = Math.max((width + 127) / 64 * 64, sheet == null ? 0 : sheet.width);
        int high = Math.max((height + 127) / 64 * 64, sheet == null ? 0 : sheet.height);
        if (sheet != null) {
            release(sheet);
        }
        DynamicTexture texture = new DynamicTexture(wide, high, true);
        ResourceLocation id = SlopBosses.id("black_hole/" + made++);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        sheet = new Sheet(id, texture, wide, high);
        sheets.put(entity, sheet);
        return sheet;
    }
}
