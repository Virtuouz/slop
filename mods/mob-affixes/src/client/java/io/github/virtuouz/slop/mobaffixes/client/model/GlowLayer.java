package io.github.virtuouz.slop.mobaffixes.client.model;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.client.ClientSettings;
import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.GlowPixels;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.cache.texture.AutoGlowingTexture;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * The glowing parts from the _glowmask texture, as bright as the server says. It draws the model
 * again, so for anything but a boss's own model only near by.
 */
final class GlowLayer extends AutoGlowingGeoLayer<BossAnimations> {
    private static final int FULL_LIGHT = 0xF000F0;
    // GeckoLib's glow type, but for the sorting.
    private static final Function<ResourceLocation, RenderType> UNSORTED =
            Util.memoize(texture ->
                    RenderType.create(
                            "slop_mob_affixes_glow",
                            DefaultVertexFormat.NEW_ENTITY,
                            VertexFormat.Mode.QUADS,
                            1536,
                            false,
                            false,
                            RenderType.CompositeState.builder()
                                    .setShaderState(
                                            RenderStateShard
                                                    .RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                                    .setTextureState(
                                            new RenderStateShard.TextureStateShard(
                                                    texture, false, false))
                                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                                    .setOverlayState(RenderStateShard.OVERLAY)
                                    .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                                    .createCompositeState(true)));
    // Dark, but the parts must not turn into black holes.
    private static final float DARKEST = 0.15F;

    private final BossRenderer renderer;
    private final LookSpec look;
    private final ResourceLocation mask;
    // Worked out for each model the first time. A resource reload makes all this again.
    private final Map<BakedGeoModel, Optional<Map<GeoCube, GeoQuad[]>>> faces =
            new IdentityHashMap<>();

    GlowLayer(BossRenderer renderer, LookSpec look) {
        super(renderer);
        this.renderer = renderer;
        this.look = look;
        this.mask = look.texture().withPath(path -> path.replace(".png", "_glowmask.png"));
    }

    @Override
    public void render(
            PoseStack pose,
            BossAnimations boss,
            BakedGeoModel model,
            RenderType baseType,
            MultiBufferSource buffers,
            VertexConsumer base,
            float partialTick,
            int light,
            int overlay) {
        Mob mob = renderer.getCurrentEntity();
        // An ambush would give itself away if the eyes of what is hidden still shone.
        if (mob.isInvisible() || !look.boss() && tooFar(mob)) {
            return;
        }
        RenderType type = getRenderType(boss, buffers);
        if (type == null) {
            return;
        }
        BossPoses.Pose said = VisibleBosses.pose(mob);
        float glow = said == null ? 1 : said.glow();
        // The blast spends the last heat, but the pulse warning must still shine.
        // On death let the last coal fade behind the grate.
        if (look.creeperBoss()
                && (mob.isDeadOrDying() || said != null && said.move().equals("pulse"))) {
            GeoBone core = model.getBone("core").orElse(null);
            if (core != null) {
                float heat = core.getScaleX();
                glow =
                        mob.isDeadOrDying()
                                ? Math.min(1, heat)
                                : Math.clamp((heat - 0.6F) * 1.8F, 0, 1);
            }
        }
        float bright = DARKEST + (1 - DARKEST) * glow;
        int color = renderer.getRenderColor(boss, partialTick, light).argbInt();
        // GeckoLib's own type sorts its faces every frame. They lie on the surface and write their
        // depth, so sorting changes next to nothing.
        if (type == AutoGlowingTexture.getRenderType(look.texture())) {
            type = UNSORTED.apply(AutoGlowingTexture.getEmissiveResource(look.texture()));
        }
        renderer.onlyFaces(faces.computeIfAbsent(model, this::find).orElse(null));
        renderer.reRender(
                model,
                pose,
                buffers,
                boss,
                type,
                buffers.getBuffer(type),
                partialTick,
                FULL_LIGHT,
                // On a giant the fire keeps its color while the body flashes: the low half of the
                // overlay is the white.
                look.size() < 2 ? overlay : overlay & 0xFFFF0000,
                FastColor.ARGB32.color(
                        FastColor.ARGB32.alpha(color),
                        (int) (FastColor.ARGB32.red(color) * bright),
                        (int) (FastColor.ARGB32.green(color) * bright),
                        (int) (FastColor.ARGB32.blue(color) * bright)));
        renderer.onlyFaces(null);
    }

    /** The faces of each box that have any glow, or nothing if the picture can't be read. */
    private Optional<Map<GeoCube, GeoQuad[]>> find(BakedGeoModel model) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(mask);
                NativeImage image = NativeImage.read(in)) {
            GlowPixels pixels =
                    new GlowPixels(
                            image.getWidth(),
                            image.getHeight(),
                            (x, y) -> (image.getPixelRGBA(x, y) >>> 24) != 0);
            Map<GeoCube, GeoQuad[]> found = new IdentityHashMap<>();
            model.topLevelBones().forEach(bone -> find(bone, pixels, found));
            return Optional.of(found);
        } catch (IOException e) {
            SlopMobAffixes.LOGGER.error("Could not read {}", mask, e);
            return Optional.empty();
        }
    }

    private static void find(GeoBone bone, GlowPixels pixels, Map<GeoCube, GeoQuad[]> found) {
        for (GeoCube cube : bone.getCubes()) {
            GeoQuad[] lit =
                    Arrays.stream(cube.quads())
                            .filter(quad -> quad != null && isLit(quad, pixels))
                            .toArray(GeoQuad[]::new);
            if (lit.length > 0) {
                found.put(cube, lit);
            }
        }
        bone.getChildBones().forEach(child -> find(child, pixels, found));
    }

    private static boolean isLit(GeoQuad quad, GlowPixels pixels) {
        float left = 1;
        float top = 1;
        float right = 0;
        float bottom = 0;
        for (GeoVertex vertex : quad.vertices()) {
            left = Math.min(left, vertex.texU());
            top = Math.min(top, vertex.texV());
            right = Math.max(right, vertex.texU());
            bottom = Math.max(bottom, vertex.texV());
        }
        return pixels.any(left, top, right, bottom);
    }

    private static boolean tooFar(Mob mob) {
        // Bigger mobs are seen from further.
        double range = ClientSettings.get().glowDistance() * Math.max(1, mob.getScale());
        return Minecraft.getInstance()
                        .gameRenderer
                        .getMainCamera()
                        .getPosition()
                        .distanceToSqr(mob.position())
                > range * range;
    }
}
