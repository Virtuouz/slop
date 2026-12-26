package io.github.virtuouz.slop.armor.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.armor.impl.trim.OresMessage;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Sparks jump from a mined ore to others of its kind, which then glow through the stone. */
final class OreSparks {
    private static final int LASTS = 100;
    private static final int FADES = 30;
    // How long a spark is on its way for each block, and how long it is seen.
    private static final double PER_BLOCK = 0.6;
    private static final int SPARK = 7;
    private static final float WIDTH = 3;
    private static final float RED = 1;
    private static final float GREEN = 0.80F;
    private static final float BLUE = 0.42F;

    private static ClientLevel level;
    private static Vec3 from;
    private static List<BlockPos> ores = List.of();
    private static int age;

    private OreSparks() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                OresMessage.TYPE,
                (message, context) -> {
                    level = context.client().level;
                    from = message.from().getCenter();
                    ores = message.ores();
                    age = 0;
                });
        ClientTickEvents.END_CLIENT_TICK.register(OreSparks::tick);
        WorldRenderEvents.LAST.register(context -> {
            if (!ores.isEmpty() && context.world() == level) {
                render(context);
            }
        });
    }

    private static void tick(Minecraft game) {
        if (ores.isEmpty() || game.isPaused()) {
            return;
        }
        if (++age > LASTS || game.level != level) {
            ores = List.of();
            level = null;
        }
    }

    private static void render(WorldRenderContext context) {
        float time = age + context.tickCounter().getGameTimeDeltaPartialTick(true);
        Vec3 eye = context.camera().getPosition();
        BufferBuilder lines =
                Tesselator.getInstance()
                        .begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
        PoseStack pose = new PoseStack();
        for (BlockPos ore : ores) {
            // Mined in the meantime.
            if (level.getBlockState(ore).isAir()) {
                continue;
            }
            Vec3 middle = ore.getCenter();
            double since = time - from.distanceTo(middle) * PER_BLOCK;
            if (since < 0) {
                continue;
            }
            if (since < SPARK) {
                spark(pose, lines, ore, eye, 1 - (float) since / SPARK);
            }
            float left = Math.clamp((LASTS - time) / FADES, 0, 1);
            float flash = Math.max(0, 1 - (float) since / 10);
            float bright = left * (0.6F + 0.12F * (float) Math.sin(time * 0.25) + 0.28F * flash);
            LevelRenderer.renderLineBox(
                    pose,
                    lines,
                    new AABB(ore).inflate(0.12 * flash + 0.004).move(eye.reverse()),
                    RED,
                    GREEN,
                    BLUE,
                    bright);
        }
        MeshData mesh = lines.build();
        if (mesh == null) {
            return;
        }
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity();
        view.mul(context.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.lineWidth(WIDTH);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.lineWidth(1);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    /** A jagged line that changes its way a few times while it lasts. */
    private static void spark(
            PoseStack pose, BufferBuilder lines, BlockPos ore, Vec3 eye, float bright) {
        RandomSource random = RandomSource.create(ore.asLong() * 31 + age / 2);
        Vec3 way = ore.getCenter().subtract(from);
        int pieces = Math.max(2, (int) Math.ceil(way.length() / 0.7));
        Vec3 last = from;
        for (int i = 1; i <= pieces; i++) {
            Vec3 next = from.add(way.scale((double) i / pieces));
            if (i < pieces) {
                next = next.offsetRandom(random, 0.45F);
            }
            Vec3 along = next.subtract(last).normalize();
            for (Vec3 end : List.of(last, next)) {
                Vec3 at = end.subtract(eye);
                lines.addVertex(pose.last(), (float) at.x, (float) at.y, (float) at.z)
                        .setColor(RED, 0.92F, 0.75F, bright)
                        .setNormal(pose.last(), (float) along.x, (float) along.y, (float) along.z);
            }
            last = next;
        }
    }
}
