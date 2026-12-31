package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class CostumeCloth {
    private static final ResourceLocation MANTLE =
            ResourceLocation.fromNamespaceAndPath("slop_testbed", "textures/props/mantle.png");
    private static final Map<AbstractClientPlayer, Suit> SUITS = new WeakHashMap<>();

    private record Suit(String name, List<Cloth> strips) {}

    private static Suit load(String name) {
        if (name.equals("study")) {
            var both = new ArrayList<>(load("runner").strips);
            both.addAll(load("knight").strips);
            return new Suit(name, both);
        }
        var id = ResourceLocation.fromNamespaceAndPath("slop_testbed", "cloth/" + name + ".json");
        try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(id)) {
            return new Suit(
                    name,
                    Arrays.stream(new Gson().fromJson(reader, Cloth.Cut[].class))
                            .map(Cloth::new)
                            .toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static boolean draw(
            AbstractClientPlayer actor,
            PlayerModel<?> model,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        String name = "";
        double time = actor.tickCount + (double) partial;
        if (actor instanceof ClothStudy study) {
            name = "study";
            time = study.time;
        } else {
            var data = actor.getMainHandItem().get(DataComponents.CUSTOM_DATA);
            if (data != null && data.contains("film_prop"))
                name = data.copyTag().getString("costume");
        }
        if (!name.equals("runner") && !name.equals("knight") && !name.equals("study")) {
            SUITS.remove(actor);
            return false;
        }
        if (actor.isInvisible()) return true;
        Suit suit = SUITS.get(actor);
        if (suit == null || !suit.name.equals(name)) {
            suit = load(name);
            SUITS.put(actor, suit);
        }

        float yaw = Mth.rotLerp(partial, actor.yBodyRotO, actor.yBodyRot);
        var root =
                new Quaternionf()
                        .rotationY((float) Math.toRadians(180 - yaw))
                        .rotateZ((float) Math.PI);
        Vec3 feet = actor.getPosition(partial).scale(16 / (.9375 * actor.getScale()));
        boolean mantle =
                name.equals("runner")
                        && Minecraft.getInstance()
                                .getResourceManager()
                                .getResource(MANTLE)
                                .isPresent();
        for (Cloth strip : suit.strips) {
            ModelPart part =
                    switch (strip.cut.joint()) {
                        case "head" -> model.head;
                        case "chest" -> model.body;
                        default -> throw new IllegalArgumentException(strip.cut.joint());
                    };
            var pivot = new Cloth.Joint(feet, root).world(new Vec3(part.x, part.y - 24, part.z));
            var rotation = new Quaternionf(root).rotateZYX(part.zRot, part.yRot, part.xRot);
            strip.sample(time, new Cloth.Joint(pivot, rotation));
            pose.pushPose();
            part.translateAndRotate(pose);
            pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
            if (mantle)
                mantle(
                        strip,
                        pose,
                        buffers.getBuffer(RenderType.entityCutoutNoCull(MANTLE)),
                        light);
            else ribbon(strip, pose, buffers.getBuffer(RenderType.debugQuads()));
            pose.popPose();
        }
        return true;
    }

    // The outward ten by sixteen rectangle of the stand-in cape.
    private static void mantle(Cloth strip, PoseStack pose, VertexConsumer out, int light) {
        for (int i = 0; i < strip.cut.links(); i++) {
            Vec3 a = strip.point(i);
            Vec3 b = strip.point(i + 1);
            Vec3 normal = new Vec3(1, 0, 0).cross(b.subtract(a)).normalize();
            for (int corner = 0; corner < 4; corner++) {
                boolean right = corner == 1 || corner == 2;
                Vec3 p = corner < 2 ? a : b;
                float row = (i + corner / 2) * 16f / strip.cut.links();
                out.addVertex(
                                pose.last(),
                                (float) (p.x + (right ? .5 : -.5) * strip.cut.width()),
                                (float) p.y,
                                (float) p.z)
                        .setColor(-1)
                        .setUv((right ? 11 : 1) / 64f, (1 + row) / 32f)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(pose.last(), 0, (float) normal.y, (float) normal.z);
            }
        }
    }

    private static void ribbon(Cloth strip, PoseStack pose, VertexConsumer out) {
        var cut = strip.cut;
        int face = 0xff000000 | Integer.parseInt(cut.face(), 16);
        int trim = 0xff000000 | Integer.parseInt(cut.trim(), 16);
        Vec3 a = strip.point(0);
        double w = cut.width() / 2;
        Vec3 inner = a;
        for (int i = 1; i <= cut.links(); i++) {
            Vec3 b = strip.point(i);
            double v = cut.width() / 2 * (1 - cut.taper() * i / cut.links());
            double border = cut.width() > 6 ? .16 : .28;
            band(pose, out, a, b, w, v, -1, border - 1, trim);
            band(pose, out, a, b, w, v, border - 1, 1 - border, i == cut.links() ? trim : face);
            band(pose, out, a, b, w, v, 1 - border, 1, trim);
            if (cut.width() <= 6) {
                Vec3 normal = new Vec3(1, 0, 0).cross(b.subtract(a)).normalize();
                Vec3 next = b.add(normal.scale(normal.z < 0 ? -v * .65 : v * .65));
                band(pose, out, inner, next, w, v, -1, 1, face);
                edge(pose, out, a, b, inner, next, w, v, trim);
                edge(pose, out, a, b, inner, next, -w, -v, trim);
                if (i == cut.links()) band(pose, out, b, next, v, v, -1, 1, trim);
                inner = next;
            }
            a = b;
            w = v;
        }
    }

    private static void edge(
            PoseStack pose,
            VertexConsumer out,
            Vec3 a,
            Vec3 b,
            Vec3 inner,
            Vec3 next,
            double w,
            double v,
            int color) {
        vertex(pose, out, a, w, color);
        vertex(pose, out, b, v, color);
        vertex(pose, out, next, v, color);
        vertex(pose, out, inner, w, color);
    }

    private static void band(
            PoseStack pose,
            VertexConsumer out,
            Vec3 a,
            Vec3 b,
            double w,
            double v,
            double from,
            double to,
            int color) {
        vertex(pose, out, a, from * w, color);
        vertex(pose, out, a, to * w, color);
        vertex(pose, out, b, to * v, color);
        vertex(pose, out, b, from * v, color);
    }

    private static void vertex(
            PoseStack pose, VertexConsumer out, Vec3 p, double offset, int color) {
        out.addVertex(pose.last(), (float) (p.x + offset), (float) p.y, (float) p.z)
                .setColor(color);
    }

    private CostumeCloth() {}
}
