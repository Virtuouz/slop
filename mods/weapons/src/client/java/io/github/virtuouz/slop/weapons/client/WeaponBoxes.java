package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.weapons.impl.look.BoxMesh;
import io.github.virtuouz.slop.weapons.impl.look.MaterialColors;
import io.github.virtuouz.slop.weapons.impl.look.WeaponGeometry;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

record WeaponBoxes(WeaponGeometry.Whole whole, List<Layer> layers) {
    private record Paint(ResourceLocation id, List<Integer> ramp, int fleck, List<Integer> light) {}

    private static final Map<Paint, ResourceLocation> TEXTURES = new HashMap<>();

    static void clear() {
        TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        TEXTURES.clear();
    }

    private record Layer(ResourceLocation texture, List<BoxMesh.Quad> quads) {}

    static WeaponBoxes of(WeaponGeometry.Whole whole, MaterialColors blade, MaterialColors handle) {
        return new WeaponBoxes(
                whole,
                List.of(layer(whole, whole.handle(), handle), layer(whole, whole.head(), blade)));
    }

    private static Layer layer(
            WeaponGeometry.Whole whole, WeaponGeometry.Part part, MaterialColors colors) {
        var key =
                new Paint(
                        part.id(),
                        Arrays.stream(colors.ramp()).boxed().toList(),
                        colors.fleck(),
                        Arrays.stream(colors.light()).boxed().toList());
        var texture =
                TEXTURES.computeIfAbsent(
                        key,
                        k -> {
                            int w = part.image().width();
                            int[] pixels = part.paint(colors);
                            NativeImage image = new NativeImage(w, pixels.length / w, false);
                            for (int i = 0; i < pixels.length; i++) {
                                int c = pixels[i];
                                image.setPixelRGBA(
                                        i % w,
                                        i / w,
                                        c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255);
                            }
                            return Minecraft.getInstance()
                                    .getTextureManager()
                                    .register("slop_weapon", new DynamicTexture(image));
                        });
        return new Layer(texture, BoxMesh.of(whole, part));
    }

    void draw(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay,
            io.github.virtuouz.slop.core.client.look.HeldCurve curve) {
        boolean held =
                context.firstPerson()
                        || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                        || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (context == ItemDisplayContext.GROUND) pose.mulPose(Axis.XP.rotationDegrees(90));
        // Map +Y to the grip diagonal and +X to the back, keeping a right-handed basis.
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        float scale = held ? whole.unit() : 1 / whole.span();
        pose.scale(scale, scale, scale);
        var at = held ? whole.grip() : whole.center();
        pose.translate(-at.x, -at.y, -at.z);
        for (Layer layer : layers) {
            if (layer == layers.getLast() && whole.head().facts().separateHead(context)) continue;
            var out =
                    ItemRenderer.getFoilBufferDirect(
                            buffers, RenderType.entityCutout(layer.texture), true, stack.hasFoil());
            var faces = layer.quads;
            if (held && curve != null) {
                var seams = curve.seams();
                faces =
                        faces.stream()
                                .flatMap(face ->
                                        io.github.virtuouz.slop.weapons.impl.look.Sections.map(
                                                face, seams, curve::map)
                                                .stream())
                                .toList();
            }
            for (var quad : faces) {
                var n = quad.normal();
                for (var vertex : quad.vertices()) {
                    var p = vertex.point();
                    out.addVertex(pose.last(), p.x, p.y, p.z)
                            .setColor(-1)
                            .setUv(vertex.u(), vertex.v())
                            .setOverlay(overlay)
                            .setLight(quad.glow() ? LightTexture.FULL_BRIGHT : light)
                            .setNormal(pose.last(), n.x, n.y, n.z);
                }
            }
        }
    }
}
