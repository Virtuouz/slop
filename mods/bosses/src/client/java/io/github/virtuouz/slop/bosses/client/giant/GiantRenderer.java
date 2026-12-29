package io.github.virtuouz.slop.bosses.client.giant;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.ClientSettings;
import io.github.virtuouz.slop.bosses.giant.GiantBody;
import io.github.virtuouz.slop.bosses.giant.GiantLens;
import io.github.virtuouz.slop.bosses.giant.GiantMotion;
import io.github.virtuouz.slop.bosses.giant.GiantMoves;
import io.github.virtuouz.slop.bosses.giant.GiantStance;
import java.io.IOException;
import java.util.Collection;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * Draws the giant with the game's own shader for creatures, but not as a creature: those end where
 * the server stops telling of them, and she has to be seen from everywhere. See {@link GiantLens}
 * for how she is seen beyond the last chunk.
 *
 * <p>If that can't be done, as under another mod's renderer, she is drawn in a plain way: drawn
 * nearer in the same place of the picture, so that nothing is cut off, though what stands between
 * may then lie behind her.
 */
final class GiantRenderer {
    private static final ResourceLocation SKIN =
            SlopBosses.id("textures/entity/celophane_giant.png");
    private static final ResourceLocation DISC =
            SlopBosses.id("textures/entity/celophane_disc.png");
    private static final ResourceLocation STARS =
            SlopBosses.id("textures/entity/celophane_disc_stars.png");
    private static final float NO_FOG = 1_000_000;
    // Fog that ends nearer than this blinds, and hides her as everything else.
    private static final float BLINDING = 24;
    // The disc: half its width, and how far it lies under the ground.
    private static final float WIDE = 250;
    private static final float DEEP = 58;
    // The game's shader brightens by 0.4 to 1. She glows by herself, so only a little of that.
    private static final Vector3f LIGHT = new Vector3f(0.4F, 0.62F, -0.68F).mul(0.12F);
    private static final Vector3f OTHER = new Vector3f(-0.7F, 0.1F, -0.7F).mul(0.05F);
    private static final float BRIGHT = 2.15F;

    @Nullable private static GiantMesh mesh;
    @Nullable private static VertexBuffer plate;
    private static boolean lensBroken;
    private static boolean plainBroken;

    private GiantRenderer() {}

    static void load(ResourceManager resources) {
        if (mesh != null) {
            mesh.close();
            mesh = null;
        }
        lensBroken = false;
        plainBroken = false;
        try {
            mesh = GiantMesh.read(resources);
        } catch (IOException | RuntimeException e) {
            SlopBosses.LOGGER.error("The giant's model can't be read, so she isn't drawn", e);
        }
    }

    static void render(WorldRenderContext context, Collection<ClientGiant> giants) {
        if (mesh == null || RenderSystem.getShaderFogEnd() < BLINDING) {
            return;
        }
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Vec3 camera = context.camera().getPosition();
        for (ClientGiant giant : giants) {
            render(giant, partialTick, camera);
        }
    }

    private static void render(ClientGiant giant, float partialTick, Vec3 camera) {
        GiantMotion motion = giant.motion;
        float ahead = giant.ahead(partialTick);
        GiantStance stance = GiantMoves.at(motion, ahead);
        if (stance.gone() >= 1) {
            return;
        }
        float clock = motion.clock() + ahead;
        Matrix4f[] pose =
                mesh.bones().pose(new GiantBody(stance), GiantMoves.at(motion, ahead - 6), clock);
        Vector3f to = giant.middle.subtract(camera).toVector3f();
        for (Matrix4f bone : pose) {
            bone.translateLocal(to.x, to.y, to.z);
        }
        float hurt = motion.hurtAge() < 0 ? 1 : Math.clamp((motion.hurtAge() + ahead) / 12, 0, 1);
        GiantLens lens =
                lensBroken || ClientSettings.get().simpleGiant()
                        ? null
                        : GiantLens.of(RenderSystem.getProjectionMatrix());
        if (lens != null) {
            try {
                whole(lens, pose, stance, to, clock, hurt);
                return;
            } catch (RuntimeException e) {
                lensBroken = true;
                SlopBosses.LOGGER.error("The giant can't be drawn whole, and is drawn simply", e);
            }
        }
        if (!plainBroken) {
            try {
                plain(pose, stance, to, clock, hurt);
            } catch (RuntimeException e) {
                plainBroken = true;
                SlopBosses.LOGGER.error("The giant can't be drawn", e);
            }
        }
    }

    // Both ways

    private static void with(float light, float hurt, Runnable draw) {
        float start = RenderSystem.getShaderFogStart();
        float end = RenderSystem.getShaderFogEnd();
        var renderer = Minecraft.getInstance().gameRenderer;
        // The lights the game had can't be asked for. It sets them before whatever needs them.
        try {
            RenderSystem.setShaderFogStart(NO_FOG);
            RenderSystem.setShaderFogEnd(NO_FOG + 1);
            RenderSystem.setShader(GameRenderer::getRendertypeEntityCutoutNoCullShader);
            renderer.lightTexture().turnOnLightLayer();
            renderer.overlayTexture().setupOverlayColor();
            RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            float b = BRIGHT * light;
            // Only a hint of red: she fills the view, and many players hit her at once.
            RenderSystem.setShaderColor(
                    b * Mth.lerp(hurt, 1.08F, 1),
                    b * Mth.lerp(hurt, 0.84F, 1),
                    b * Mth.lerp(hurt, 0.9F, 1),
                    1);
            draw.run();
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.enableCull();
            renderer.overlayTexture().teardownOverlayColor();
            renderer.lightTexture().turnOffLightLayer();
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
            Minecraft game = Minecraft.getInstance();
            if (game.level != null) {
                if (game.level.effects().constantAmbientLight()) {
                    Lighting.setupNetherLevel();
                } else {
                    Lighting.setupLevel();
                }
            }
        }
    }

    /** The disc and the stars over it: both turn, against each other, and unfold as she rises. */
    private static Matrix4f disc(GiantStance stance, Vector3f middle, float clock, boolean stars) {
        float out = Math.clamp(1 + stance.rise() / 440, 0.02F, 1);
        out *= 1 - stance.gone() * stance.gone();
        out = out * out * (3 - 2 * out);
        return new Matrix4f()
                .translation(middle.x, middle.y - DEEP + (stars ? 3 : 0), middle.z)
                .rotateY(clock / (stars ? 2600 : -1900))
                .scale(Math.max(out, 0.01F));
    }

    // With the depth of the ground

    private static void whole(
            GiantLens lens,
            Matrix4f[] pose,
            GiantStance stance,
            Vector3f middle,
            float clock,
            float hurt) {
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix());
        with(
                stance.light(),
                hurt,
                () -> {
                    VertexBuffer pieces = stance.gone() > 0 ? pieces(pose, stance) : null;
                    try {
                        for (int slice = 0; slice < 2; slice++) {
                            boolean far = slice == 0;
                            GL11.glDepthRange(far ? lens.depth() : 0, far ? 1 : lens.depth());
                            Matrix4f projection = lens.slice(far);
                            // Thin parts would otherwise show both their sides at once from afar.
                            RenderSystem.enableCull();
                            RenderSystem.setShaderTexture(0, SKIN);
                            if (pieces != null) {
                                RenderSystem.setShaderLights(LIGHT, OTHER);
                                draw(pieces, view, projection);
                            } else {
                                bones(lens, pose, view, projection, far);
                            }
                            lights(new Matrix4f());
                            RenderSystem.disableCull();
                            for (int stars = 0; stars < 2; stars++) {
                                RenderSystem.setShaderTexture(0, stars == 1 ? STARS : DISC);
                                Matrix4f at = disc(stance, middle, clock, stars == 1);
                                draw(plate(), new Matrix4f(view).mul(at), projection);
                            }
                        }
                    } finally {
                        GL11.glDepthRange(0, 1);
                        VertexBuffer.unbind();
                        if (pieces != null) {
                            pieces.close();
                        }
                    }
                });
    }

    private static void bones(
            GiantLens lens, Matrix4f[] pose, Matrix4f view, Matrix4f projection, boolean far) {
        Vector3f at = new Vector3f();
        for (int i = 0; i < pose.length; i++) {
            if (mesh.faces(i).length == 0) {
                continue;
            }
            // How far before the eye it lies, and how much it takes up there.
            float away = -view.transformPosition(pose[i].getTranslation(at)).z;
            float size = mesh.radius(i) * 1.8F;
            if (away + size < 0
                    || (far ? away + size < lens.split() : away - size > lens.split())) {
                continue;
            }
            lights(pose[i]);
            draw(mesh.buffer(i), new Matrix4f(view).mul(pose[i]), projection);
        }
    }

    /** The light comes from one place, though a bone is drawn as it lies in the model. */
    private static void lights(Matrix4f bone) {
        Matrix3f back = bone.normal(new Matrix3f()).transpose();
        Vector3f one = back.transform(LIGHT, new Vector3f());
        Vector3f two = back.transform(OTHER, new Vector3f());
        if (one.lengthSquared() > 0) {
            one.normalize(LIGHT.length());
            two.normalize(OTHER.length());
        }
        RenderSystem.setShaderLights(one, two);
    }

    private static void draw(VertexBuffer buffer, Matrix4f view, Matrix4f projection) {
        ShaderInstance shader = RenderSystem.getShader();
        buffer.bind();
        buffer.drawWithShader(view, projection, shader);
    }

    private static VertexBuffer plate() {
        if (plate == null) {
            BufferBuilder to = builder();
            corners(to, new Matrix4f(), null);
            plate = GiantMesh.upload(to.buildOrThrow());
        }
        return plate;
    }

    private static BufferBuilder builder() {
        return Tesselator.getInstance()
                .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
    }

    private static void corners(BufferBuilder to, Matrix4f at, @Nullable Squeeze squeeze) {
        Vector3f p = new Vector3f();
        // In pieces, or the plain way would bend it.
        int cuts = squeeze == null ? 1 : 24;
        for (int i = 0; i < cuts; i++) {
            for (int k = 0; k < cuts; k++) {
                for (int c = 0; c < 4; c++) {
                    float u = (float) (i + (c == 1 || c == 2 ? 1 : 0)) / cuts;
                    float v = (float) (k + (c >= 2 ? 1 : 0)) / cuts;
                    at.transformPosition((u * 2 - 1) * WIDE, 0, (v * 2 - 1) * WIDE, p);
                    if (squeeze != null) {
                        squeeze.apply(p);
                    }
                    GiantMesh.vertex(to, p.x, p.y, p.z, u, v, 0, 1, 0);
                }
            }
        }
    }

    // Her death: every face of her becomes a star that drifts away

    @Nullable
    private static VertexBuffer pieces(Matrix4f[] pose, GiantStance stance) {
        MeshData data = faces(pose, stance.gone(), null);
        return data == null ? null : GiantMesh.upload(data);
    }

    @Nullable
    private static MeshData faces(Matrix4f[] pose, float gone, @Nullable Squeeze squeeze) {
        BufferBuilder to = builder();
        Vector3f p = new Vector3f();
        Vector3f middle = new Vector3f();
        Vector3f normal = new Vector3f();
        for (int i = 0; i < pose.length; i++) {
            float[] own = mesh.faces(i);
            Matrix3f turn = pose[i].normal(new Matrix3f());
            for (int at = 0; at < own.length; at += GiantMesh.FACE) {
                turn.transform(own[at], own[at + 1], own[at + 2], normal);
                if (normal.lengthSquared() > 0) {
                    normal.normalize();
                }
                float left = 1;
                float flown = 0;
                if (gone > 0) {
                    float chance = Mth.frac(Math.abs(Mth.sin(i * 12.9898F + at * 0.78233F)) * 437);
                    flown = Math.clamp((gone * 1.35F - chance) / 0.35F, 0, 1);
                    left = 1 - flown;
                    if (left <= 0) {
                        continue;
                    }
                    middle.set(0);
                    for (int k = at + 3; k < at + GiantMesh.FACE; k += 5) {
                        middle.add(own[k] / 4, own[k + 1] / 4, own[k + 2] / 4);
                    }
                }
                for (int k = at + 3; k < at + GiantMesh.FACE; k += 5) {
                    p.set(own[k], own[k + 1], own[k + 2]);
                    if (flown > 0) {
                        p.sub(middle).mul(left).add(middle);
                    }
                    pose[i].transformPosition(p);
                    if (flown > 0) {
                        float up = flown * flown;
                        p.add(normal.x * 26 * flown, normal.y * 14 * flown, normal.z * 26 * flown)
                                .add(0, 46 * up, 0);
                    }
                    if (squeeze != null) {
                        squeeze.apply(p);
                    }
                    GiantMesh.vertex(
                            to,
                            p.x,
                            p.y,
                            p.z,
                            own[k + 3],
                            own[k + 4],
                            normal.x,
                            normal.y,
                            normal.z);
                }
            }
        }
        return to.build();
    }

    // The plain way

    /** Brings what is too far nearer, to where the game still draws. */
    private record Squeeze(float near, float far) {
        void apply(Vector3f p) {
            float away = p.length();
            if (away > near) {
                p.mul((far - (far - near) * near / away) / away);
            }
        }
    }

    private static void plain(
            Matrix4f[] pose, GiantStance stance, Vector3f middle, float clock, float hurt) {
        float farthest = Minecraft.getInstance().gameRenderer.getRenderDistance();
        Squeeze squeeze = new Squeeze(farthest * 0.6F, farthest * 0.95F);
        with(
                stance.light(),
                hurt,
                () -> {
                    RenderSystem.setShaderLights(LIGHT, OTHER);
                    RenderSystem.setShaderTexture(0, SKIN);
                    RenderSystem.enableCull();
                    show(faces(pose, stance.gone(), squeeze));
                    RenderSystem.disableCull();
                    for (int stars = 0; stars < 2; stars++) {
                        RenderSystem.setShaderTexture(0, stars == 1 ? STARS : DISC);
                        BufferBuilder to = builder();
                        corners(to, disc(stance, middle, clock, stars == 1), squeeze);
                        show(to.build());
                    }
                });
    }

    private static void show(@Nullable MeshData data) {
        if (data != null) {
            BufferUploader.drawWithShader(data);
        }
    }
}
