package io.github.virtuouz.slop.bosses.client.sky;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.client.beam.ClientBeams;
import io.github.virtuouz.slop.bosses.client.beam.SkyLight;
import io.github.virtuouz.slop.bosses.sky.SkyPattern;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * Draws one break: the pane with its cracks and hole, what glimmers behind it, and what falls out
 * of it. Plain textured triangles with the game's own shaders.
 */
final class SkyRenderer {
    private static final ResourceLocation END_SKY =
            ResourceLocation.withDefaultNamespace("textures/environment/end_sky.png");
    private static final int CELLS = 32;
    private static final int SPLINTERS = 130;
    private static final int GLOW_SQUARES = 48;
    private static final Vector3f LIGHT = new Vector3f(0.4F, 0.8F, -0.45F).normalize();

    private final Matrix4f view;
    private final SkyView sky;
    private final SkyView.Frame frame;
    private final float now;
    private final float partialTick;
    private final float fallen;
    @Nullable private final SkyLight beam;
    private final float opacity;
    private final boolean soft;
    // In the sky, drawn before the world, so that the depth buffer is free to use.
    private final boolean behindWorld;
    // With a shader pack: plain colors only, which every pack draws.
    private final boolean plain;

    SkyRenderer(
            Matrix4f view,
            SkyView sky,
            SkyView.Frame frame,
            float now,
            float partialTick,
            boolean soft,
            boolean behindWorld,
            boolean plain) {
        this.view = view;
        this.sky = sky;
        this.frame = frame;
        this.now = now;
        this.partialTick = partialTick;
        fallen = sky.falling(partialTick);
        beam = sky.inSky() ? ClientBeams.through(sky.pane, partialTick).orElse(null) : null;
        this.soft = soft;
        this.behindWorld = behindWorld;
        this.plain = plain;
        opacity = sky.opacity(now);
    }

    void draw(float fade) {
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, opacity * fade);

        // The pane itself. In the air the world hides it, and it hides what is behind it.
        if (behindWorld) {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
        } else {
            RenderSystem.enableDepthTest();
        }
        // The light has no depth of its own, or the pane in the same place would flicker.
        boolean writes = !behindWorld && !sky.inSky();
        RenderSystem.depthMask(false);
        glow();
        RenderSystem.depthMask(writes);
        pane();
        twinkle();
        if (behindWorld && sky.anyOpen()) {
            layer();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            leak();
        }

        RenderSystem.enableDepthTest();
        if (behindWorld) {
            RenderSystem.depthMask(true);
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        } else {
            RenderSystem.depthMask(false);
        }
        shards();
        splinters();
        if (behindWorld) {
            // As the world expects it.
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }

        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static BufferBuilder textured() {
        return Tesselator.getInstance()
                .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    private static BufferBuilder colored() {
        return Tesselator.getInstance()
                .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    private static void drawTextured(BufferBuilder buffer, int texture) {
        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, texture);
            BufferUploader.drawWithShader(mesh);
        }
    }

    private static void drawColored(BufferBuilder buffer) {
        MeshData mesh = buffer.build();
        if (mesh != null) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferUploader.drawWithShader(mesh);
        }
    }

    private void vertex(BufferBuilder buffer, Vector3f at, float u, float v, int argb) {
        buffer.addVertex(view, at.x, at.y, at.z).setUv((u + 1) / 2, (v + 1) / 2).setColor(argb);
    }

    private void pane() {
        if (sky.isBlank()) {
            return;
        }
        if (plain) {
            paneInColors();
            return;
        }
        pane(sky.textures.pane.getId(), -1);
    }

    /** The light of a beam that falls through the hole shows in its edge and in the cracks. */
    private void leak() {
        if (beam == null || beam.strength() <= 0.01F) {
            return;
        }
        float strength = beam.strength();
        // It swells and ebbs a little, slower than a breath.
        strength *= soft ? 0.6F : 0.88F + 0.12F * Mth.sin(fallen * 0.13F);
        int color = SkyTextures.mix(0xB050FF, 0xFFE2F6, strength);
        RenderSystem.blendFunc(770, 1);
        pane(sky.leak(now, soft), argb(255 * strength, color));
        RenderSystem.defaultBlendFunc();
    }

    private void pane(int texture, int color) {
        BufferBuilder buffer = textured();
        Vector3f at = new Vector3f();
        for (int y = 0; y < CELLS; y++) {
            float v0 = y * 2F / CELLS - 1;
            float v1 = v0 + 2F / CELLS;
            for (int x = 0; x < CELLS; x++) {
                float u0 = x * 2F / CELLS - 1;
                float u1 = u0 + 2F / CELLS;
                vertex(buffer, frame.at(u0, v0, at), u0, v0, color);
                vertex(buffer, frame.at(u0, v1, at), u0, v1, color);
                vertex(buffer, frame.at(u1, v1, at), u1, v1, color);
                vertex(buffer, frame.at(u1, v0, at), u1, v0, color);
            }
        }
        drawTextured(buffer, texture);
    }

    /** The same pixels as the texture has, a quad for each stretch of one color. */
    private void paneInColors() {
        BufferBuilder buffer = colored();
        int n = sky.pattern.size();
        float pixel = 2F / n;
        Vector3f at = new Vector3f();
        for (int y = 0; y < n; y++) {
            float v = y * pixel - 1;
            for (int x = 0; x < n; ) {
                int abgr = sky.textures.shown[y * n + x];
                int from = x;
                // No longer than a cell of the mesh, or it would cut under the round of the sky.
                int end = Math.min(n, (from / (n / CELLS) + 1) * (n / CELLS));
                while (x < end && sky.textures.shown[y * n + x] == abgr) {
                    x++;
                }
                if (abgr >>> 24 == 0) {
                    continue;
                }
                int color = abgr & 0xff00ff00 | (abgr & 255) << 16 | abgr >> 16 & 255;
                float u0 = from * pixel - 1;
                float u1 = x * pixel - 1;
                for (int corner = 0; corner < 4; corner++) {
                    frame.at(corner < 2 ? u0 : u1, corner == 0 || corner == 3 ? v : v + pixel, at);
                    buffer.addVertex(view, at.x, at.y, at.z).setColor(color);
                }
            }
        }
        drawColored(buffer);
    }

    /** One soft swell of light where a blow lands. Left out for those who turned flashes off. */
    private void glow() {
        if (soft) {
            return;
        }
        float strength = 0;
        for (float blow : new float[] {sky.times.crack(), sky.times.broken()}) {
            float age = (now - blow) / 20;
            if (age >= 0 && age < 1.6F) {
                strength = Math.max(strength, Math.min(age / 0.2F, 1 - age / 1.6F));
            }
        }
        if (strength <= 0) {
            return;
        }
        BufferBuilder buffer = colored();
        float size = 2F / GLOW_SQUARES;
        for (int y = 0; y < GLOW_SQUARES; y++) {
            for (int x = 0; x < GLOW_SQUARES; x++) {
                float u = x * size - 1;
                float v = y * size - 1;
                float near = 1 - (float) Math.hypot(u + size / 2, v + size / 2) / 0.9F;
                // In steps, not a smooth fade.
                int step = (int) Math.ceil(near * near * 7);
                if (near > 0) {
                    square(buffer, u, v, size, argb(10 * step * strength, 0xbfdcff));
                }
            }
        }
        drawColored(buffer);
    }

    private void twinkle() {
        if (!sky.anyOpen()) {
            return;
        }
        BufferBuilder buffer = colored();
        int n = sky.pattern.size();
        float seconds = now / 20;
        float pixel = 2F / n;
        for (SkyTextures.Star star : sky.textures.stars) {
            // Only well inside the hole.
            if (!sky.isOpen(sky.pattern.pieceAt(star.x() - 2, star.y()))
                    || !sky.isOpen(sky.pattern.pieceAt(star.x() + 2, star.y()))
                    || !sky.isOpen(sky.pattern.pieceAt(star.x(), star.y() - 2))
                    || !sky.isOpen(sky.pattern.pieceAt(star.x(), star.y() + 2))) {
                continue;
            }
            float light = 0.72F + 0.28F * Mth.sin(seconds * star.speed() + star.phase());
            float u = star.x() * pixel - 1;
            float v = star.y() * pixel - 1;
            square(buffer, u, v, pixel, argb((int) (255 * light), star.rgb()));
            int arm = argb((int) (120 * light), star.rgb());
            square(buffer, u - pixel, v, pixel, arm);
            square(buffer, u + pixel, v, pixel, arm);
            square(buffer, u, v - pixel, pixel, arm);
            square(buffer, u, v + pixel, pixel, arm);
        }
        drawColored(buffer);
    }

    /**
     * How far what lies on a pane in the air is moved off it, toward whoever looks: two faces in
     * the same place would flicker. In the sky the depth buffer is emptied in between.
     */
    private float lift() {
        if (sky.inSky()) {
            return 0;
        }
        return Math.copySign(0.012F * frame.unit, -frame.middle.dot(frame.toward));
    }

    private void square(BufferBuilder buffer, float u, float v, float size, int color) {
        Vector3f at = new Vector3f();
        for (int corner = 0; corner < 4; corner++) {
            frame.at(
                    corner == 0 || corner == 1 ? u : u + size,
                    corner == 0 || corner == 3 ? v : v + size,
                    at);
            at.fma(lift(), frame.toward);
            buffer.addVertex(view, at.x, at.y, at.z).setColor(color);
        }
    }

    /**
     * The layer of a mod's own behind the hole. The depth buffer is emptied to the nearest and only
     * the hole set back to the farthest, so that the layer shows through it and nowhere else.
     */
    private void layer() {
        SkyLayers.Layer layer = sky.pane.layer().map(SkyLayers::get).orElse(null);
        if (layer == null || !sky.inSky()) {
            return;
        }
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.clearDepth(0);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.clearDepth(1);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RenderSystem.colorMask(false, false, false, false);
        GL11.glDepthRange(1, 1);
        BufferBuilder buffer = colored();
        float pixel = 2F / sky.pattern.size();
        for (int id = 0; id < sky.pattern.pieces().size(); id++) {
            if (sky.isOpen(id)) {
                for (SkyPattern.Run run : sky.pattern.pieces().get(id).fill()) {
                    Vector3f at = new Vector3f();
                    float v = run.row() * pixel - 1;
                    float u0 = run.from() * pixel - 1;
                    float u1 = run.to() * pixel - 1;
                    for (int corner = 0; corner < 4; corner++) {
                        frame.at(
                                corner < 2 ? u0 : u1,
                                corner == 0 || corner == 3 ? v : v + pixel,
                                at);
                        buffer.addVertex(view, at.x, at.y, at.z).setColor(-1);
                    }
                }
            }
        }
        drawColored(buffer);
        GL11.glDepthRange(0, 1);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);

        Matrix4f matrix =
                new Matrix4f(view)
                        .mul(
                                new Matrix4f(
                                        frame.right.x * frame.unit,
                                        frame.right.y * frame.unit,
                                        frame.right.z * frame.unit,
                                        0,
                                        frame.up.x * frame.unit,
                                        frame.up.y * frame.unit,
                                        frame.up.z * frame.unit,
                                        0,
                                        frame.toward.x * frame.unit,
                                        frame.toward.y * frame.unit,
                                        frame.toward.z * frame.unit,
                                        0,
                                        frame.middle.x,
                                        frame.middle.y,
                                        frame.middle.z,
                                        1));
        layer.render(
                new SkyLayers.Frame(
                        matrix, (now - sky.times.broken()) / 20, partialTick, sky.pane));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
    }

    /** A piece that is on its way. */
    private final class Shard {
        final SkyPattern.Piece piece;
        final float alpha;
        final Vector3f rest = new Vector3f();
        final Vector3f moved = new Vector3f();
        final Quaternionf turn = new Quaternionf();
        final Vector3f normal = new Vector3f();
        // Which side it shows, and how much light it catches: more or less as it turns.
        final boolean front;
        final float lit;

        Shard(int id, SkyView.Falling falling) {
            piece = sky.pattern.pieces().get(id);
            Random random = new Random(sky.pane.seed() * 31 + id);
            float seconds = falling.age() / 20;
            frame.at(piece.u(), piece.v(), rest);
            move(random, piece.u(), piece.v(), seconds, sky.inSky() ? 1 : 2.4F, rest, moved);
            moved.fma(lift(), frame.toward);
            Vector3f axis =
                    new Vector3f(
                                    random.nextFloat() - 0.5F,
                                    (random.nextFloat() - 0.5F) * 0.5F,
                                    random.nextFloat() - 0.5F)
                            .normalize();
            float speed =
                    (sky.inSky() ? 0.35F : 1.6F) + random.nextFloat() * (sky.inSky() ? 0.75F : 2);
            // It starts to turn gently.
            float turned = seconds - 0.4F * (1 - (float) Math.exp(-seconds / 0.4F));
            turn.rotationAxis(speed * turned, axis);
            turn.transform(frame.toward, normal);
            float life = sky.inSky() ? 8 : 2.2F;
            alpha = falling.alpha() * Mth.clamp((life - seconds) / (life * 0.3F), 0, 1);
            front = normal.dot(moved) < 0;
            float light = Math.abs(normal.dot(LIGHT)) - Math.abs(frame.toward.dot(LIGHT));
            lit = Mth.clamp(1 + 0.45F * light, 0.55F, 1.5F);
        }

        Vector3f place(float u, float v, Vector3f into) {
            frame.at(u, v, into).sub(rest);
            turn.transform(into);
            return into.add(moved);
        }
    }

    /** Where something that left the pane at {@code u, v} is after some seconds. */
    private void move(
            Random random,
            float u,
            float v,
            float seconds,
            float hurry,
            Vector3f from,
            Vector3f into) {
        float unit = frame.unit;
        // Toward the player a little, outward, and then down.
        float near = (0.02F + 0.04F * random.nextFloat()) * hurry;
        float out = (0.02F + 0.05F * random.nextFloat()) * hurry;
        float fall = sky.inSky() ? 0.03F + 0.016F * random.nextFloat() : 6 / unit;
        into.set(from)
                .fma(unit * u * out * seconds * 3, frame.right)
                .fma(-unit * v * out * seconds, frame.up);
        into.y -= unit * fall * seconds * seconds / 2;
        if (sky.inSky()) {
            // In the sky only the direction matters: it never comes close enough to fill the view.
            into.normalize(from.length() * (1 - Math.min(0.22F, near * seconds)));
        } else {
            into.fma(unit * Math.min(0.45F, near * seconds), frame.toward);
        }
    }

    private void shards() {
        List<Shard> shards = new ArrayList<>();
        for (int id = 0; id < sky.pattern.pieces().size(); id++) {
            SkyView.Falling falling = sky.piece(id, fallen);
            if (falling.age() >= 0) {
                Shard shard = new Shard(id, falling);
                if (shard.alpha > 0) {
                    shards.add(shard);
                }
            }
        }
        if (shards.isEmpty()) {
            return;
        }
        shards.sort(Comparator.comparingDouble((Shard s) -> s.moved.lengthSquared()).reversed());
        boolean end =
                sky.level.effects().skyType() == DimensionSpecialEffects.SkyType.END && sky.inSky();
        SkyColor color = skyColor();
        // All fronts, all backs, then all edges: three draws, however many pieces there are.
        for (boolean front : new boolean[] {true, false}) {
            BufferBuilder body = plain ? colored() : textured();
            for (Shard shard : shards) {
                if (shard.front == front) {
                    body(body, shard, end, color);
                }
            }
            if (plain) {
                drawColored(body);
            } else if (!front) {
                drawTextured(body, sky.textures.night.getId());
            } else if (end) {
                drawTextured(
                        body,
                        Minecraft.getInstance().getTextureManager().getTexture(END_SKY).getId());
            } else {
                drawTextured(body, sky.textures.glass.getId());
            }
        }
        BufferBuilder shine = colored();
        for (Shard shard : shards) {
            // The thickness of the glass, a darker copy of the broken edge behind it, then the
            // edge itself, bright.
            float thick = frame.unit * 0.01F * (shard.front ? -1 : 1);
            edges(shine, shard, thick, argb(235 * shard.alpha, shade(0x3f7f9f, shard.lit)));
            edges(
                    shine,
                    shard,
                    -thick * 0.1F,
                    argb(240 * shard.alpha, shade(shard.front ? 0xe8fbff : 0xa98cf0, shard.lit)));
        }
        drawColored(shine);
    }

    private void body(BufferBuilder body, Shard shard, boolean end, SkyColor color) {
        float n = sky.pattern.size();
        float lit = shard.lit;
        boolean front = shard.front;
        Vector3f at = new Vector3f();
        Vector3f direction = new Vector3f();
        for (SkyPattern.Run run : shard.piece.fill()) {
            float v = run.row() / n * 2 - 1;
            float u0 = run.from() / n * 2 - 1;
            float u1 = run.to() / n * 2 - 1;
            for (int corner = 0; corner < 4; corner++) {
                float u = corner < 2 ? u0 : u1;
                float down = corner == 0 || corner == 3 ? v : v + 2 / n;
                shard.place(u, down, at);
                if (plain) {
                    int flat =
                            front
                                    ? color.at(frame.at(u, down, direction))
                                    : SkyTextures.PLAIN_NIGHT;
                    body.addVertex(view, at.x, at.y, at.z)
                            .setColor(argb(255 * shard.alpha, shade(flat, lit)));
                } else if (front && end) {
                    // The End's sky is this picture, tiled and darkened; a little brighter here.
                    body.addVertex(view, at.x, at.y, at.z)
                            .setUv((u + 1) * 4, (down + 1) * 4)
                            .setColor(argb(255 * shard.alpha, shade(0x6e5f86, lit)));
                } else if (front) {
                    int blue = color.at(frame.at(u, down, direction));
                    vertex(body, at, u, down, argb(255 * shard.alpha, shade(blue, lit)));
                } else {
                    vertex(body, at, u, down, argb(255 * shard.alpha, shade(0xffffff, lit)));
                }
            }
        }
    }

    private void edges(BufferBuilder buffer, Shard shard, float depth, int color) {
        float n = sky.pattern.size();
        Vector3f at = new Vector3f();
        for (SkyPattern.Run run : shard.piece.edge()) {
            float v = run.row() / n * 2 - 1;
            float u0 = run.from() / n * 2 - 1;
            float u1 = run.to() / n * 2 - 1;
            for (int corner = 0; corner < 4; corner++) {
                shard.place(corner < 2 ? u0 : u1, corner == 0 || corner == 3 ? v : v + 2 / n, at);
                at.fma(depth, shard.normal);
                buffer.addVertex(view, at.x, at.y, at.z).setColor(color);
            }
        }
    }

    /** The small splinters that burst from the middle. */
    private void splinters() {
        float broken = sky.times.broken();
        if (Float.isNaN(broken) || !Float.isNaN(sky.times.close()) && now >= sky.times.close()) {
            return;
        }
        burst(sky.pane.seed() ^ 0x511L, fallen - broken, 0, 0.4F, 14, 170);
        // A column through the hole tears more off its edge, for as long as it stands.
        if (beam != null
                && beam.phase().compareTo(BeamPhase.COLUMN) >= 0
                && beam.phase() != BeamPhase.FIRE) {
            float since =
                    beam.phase() == BeamPhase.COLUMN
                            ? beam.seconds() * 20
                            : beam.seconds() * 20 + 180;
            burst(sky.pane.seed() ^ 0xbeaL, since, 0.3F, 0.2F, 50, 130);
        }
    }

    /**
     * @param age ticks since the blow
     * @param inner how far from the middle they come from, at the least
     * @param wide and how much farther
     * @param first the ticks in which most of them burst out
     * @param rest and in which the others follow
     */
    private void burst(long seed, float age, float inner, float wide, float first, float rest) {
        Random random = new Random(seed);
        BufferBuilder buffer = colored();
        Vector3f from = new Vector3f();
        Vector3f at = new Vector3f();
        Vector3f corner = new Vector3f();
        Quaternionf turn = new Quaternionf();
        for (int i = 0; i < SPLINTERS; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            float radius = inner + random.nextFloat() * wide;
            float u = Mth.cos(angle) * radius;
            float v = Mth.sin(angle) * radius;
            float size = 0.008F + 0.028F * random.nextFloat() * random.nextFloat();
            // Most burst out with the blow; a few keep dropping from the edge for a while.
            float delay =
                    i < SPLINTERS * 3 / 4
                            ? random.nextFloat() * first
                            : 30 + random.nextFloat() * rest;
            long motion = random.nextLong();
            float seconds = (age - delay) / 20;
            float life = 2.5F + random.nextFloat() * 3;
            if (seconds < 0 || seconds > life) {
                continue;
            }
            frame.at(u, v, from);
            move(new Random(motion), u, v, seconds, sky.inSky() ? 2.6F : 3, from, at);
            float alpha = Math.min(1, (life - seconds) * 1.5F);
            turn.rotationXYZ(angle + seconds * 2.2F, seconds * 1.7F, angle * 3);
            float glint = 0.55F + 0.45F * Math.abs(Mth.sin(angle + seconds * 1.3F));
            int color = argb(230 * alpha, SkyTextures.mix(0x4a3b80, 0xf0fcff, glint));
            float step = size * frame.unit * 0.6F;
            // A stair of pixels, one wider with each row.
            for (int row = 0; row < 3; row++) {
                for (int c = 0; c < 4; c++) {
                    corner.set(
                            (c < 2 ? -1 : row) * step,
                            (1 - row - (c == 1 || c == 2 ? 1 : 0)) * step,
                            0);
                    turn.transform(corner).add(at);
                    buffer.addVertex(view, corner.x, corner.y, corner.z).setColor(color);
                }
            }
        }
        drawColored(buffer);
    }

    /** The colour of the sky in a direction, as the game blends it with the fog. */
    private SkyColor skyColor() {
        Minecraft game = Minecraft.getInstance();
        float[] fog = RenderSystem.getShaderFogColor();
        Vector3f haze = new Vector3f(fog[0], fog[1], fog[2]);
        ClientLevel level = sky.level;
        if (level.effects().skyType() != DimensionSpecialEffects.SkyType.NORMAL) {
            return new SkyColor(haze, haze, 1, sky.inSky());
        }
        // Dear to ask for: once a frame.
        Vec3 blue = level.getSkyColor(game.gameRenderer.getMainCamera().getPosition(), partialTick);
        return new SkyColor(
                blue.toVector3f(),
                haze,
                game.options.getEffectiveRenderDistance() * 16,
                sky.inSky());
    }

    private record SkyColor(Vector3f above, Vector3f haze, float far, boolean inSky) {
        int at(Vector3f direction) {
            float height = inSky ? direction.y / direction.length() : 0.5F;
            float share = Mth.clamp(16 / Math.max(0.03F, height) / far, 0, 1);
            // Never so dark that a piece of night sky is lost against it.
            return rgb(
                    new Vector3f(
                            Math.max(Mth.lerp(share, above.x, haze.x) * 0.92F, 0.09F),
                            Math.max(Mth.lerp(share, above.y, haze.y) * 0.92F, 0.12F),
                            Math.max(Mth.lerp(share, above.z, haze.z) * 0.94F, 0.2F)));
        }
    }

    private static int rgb(Vector3f color) {
        return (int) (Mth.clamp(color.x, 0, 1) * 255) << 16
                | (int) (Mth.clamp(color.y, 0, 1) * 255) << 8
                | (int) (Mth.clamp(color.z, 0, 1) * 255);
    }

    private static int shade(int rgb, float by) {
        int r = Math.min(255, (int) ((rgb >> 16 & 255) * by));
        int g = Math.min(255, (int) ((rgb >> 8 & 255) * by));
        int b = Math.min(255, (int) ((rgb & 255) * by));
        return r << 16 | g << 8 | b;
    }

    private static int argb(float alpha, int rgb) {
        return Mth.clamp((int) alpha, 0, 255) << 24 | rgb;
    }
}
