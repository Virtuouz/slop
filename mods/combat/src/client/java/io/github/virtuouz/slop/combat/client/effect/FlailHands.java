package io.github.virtuouz.slop.combat.client.effect;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.weapon.Cables;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draw just once, from the rendered hand. The ordinary item keeps its complete slot and ground
 * model.
 */
public final class FlailHands {
    public static final ResourceLocation ITEM = ResourceLocation.parse("slop_weapons:flail");
    private static final String METAL = "slop_weapons:weapon_models/flail/metal/";

    private record Piece(ResourceLocation skin, List<ModelPart.Cube> cubes) {
        void draw(PoseStack pose, MultiBufferSource buffers, int light) {
            var out = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
            for (var cube : cubes)
                cube.compile(pose.last(), out, light, OverlayTexture.NO_OVERLAY, -1);
        }
    }

    private static Piece part(String name, String bone) {
        var path = ResourceLocation.parse(METAL + name + ".geo.json");
        try (var stream = Minecraft.getInstance().getResourceManager().openAsReader(path)) {
            var geo =
                    JsonParser.parseReader(stream)
                            .getAsJsonObject()
                            .getAsJsonArray("minecraft:geometry")
                            .get(0)
                            .getAsJsonObject();
            var info = geo.getAsJsonObject("description");
            var cubes = new ArrayList<ModelPart.Cube>();
            for (var group : geo.getAsJsonArray("bones")) {
                if (!group.getAsJsonObject().get("name").getAsString().equals(bone)) continue;
                for (var block : group.getAsJsonObject().getAsJsonArray("cubes")) {
                    var box = block.getAsJsonObject();
                    var p = box.getAsJsonArray("origin");
                    var s = box.getAsJsonArray("size");
                    var uv = box.getAsJsonArray("uv");
                    cubes.add(
                            new ModelPart.Cube(
                                    uv.get(0).getAsInt(),
                                    uv.get(1).getAsInt(),
                                    -p.get(0).getAsFloat() - s.get(0).getAsFloat(),
                                    p.get(1).getAsFloat(),
                                    p.get(2).getAsFloat(),
                                    s.get(0).getAsFloat(),
                                    s.get(1).getAsFloat(),
                                    s.get(2).getAsFloat(),
                                    0,
                                    0,
                                    0,
                                    false,
                                    info.get("texture_width").getAsInt(),
                                    info.get("texture_height").getAsInt(),
                                    EnumSet.allOf(Direction.class)));
                }
            }
            return new Piece(ResourceLocation.parse(METAL + name + ".png"), cubes);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(path.toString(), e);
        }
    }

    private static final class Parts {
        static final Piece STAFF = part("switch_staff", "f11_form");
        static final Piece LINK = part("switch_staff", "f11_link_0");
        static final Piece HEAD = part("bell_weight", "f11_weight");
    }

    private static Quaternionf turn(Vector3f from, Vector3f to) {
        return new Quaternionf().rotationTo(from.normalize(), new Vector3f(to).normalize());
    }

    public static boolean draw(
            LivingEntity holder,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        if (!ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return false;
        var game = Minecraft.getInstance();
        var model = game.getItemRenderer().getModel(stack, holder.level(), holder, holder.getId());
        pose.pushPose();
        model.getTransforms().getTransform(context).apply(left, pose);
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
        // Keep the model origin on the fist. First person retains its camera clearance.
        var matrix = pose.last().pose();
        // Lift the hanging weight in camera space without changing the swing radius.
        if (context.firstPerson()) matrix.translateLocal(0, .17f, 0);
        float scale = matrix.transformDirection(new Vector3f(0, 1, 0)).length();
        float size = context.firstPerson() ? .58f : 1;
        pose.scale(size / scale, size / scale, size / scale);
        var down =
                matrix.invert(new org.joml.Matrix4f())
                        .transformDirection(new Vector3f(0, -1, 0))
                        .normalize();
        Vector3f chain = new Vector3f(down).mul(.78f);
        var seen = ClientRuns.of(holder.getId());
        float partial = game.getTimer().getGameTimeDeltaPartialTick(false);
        if (seen != null && seen.move().getPath().startsWith("flail/")) {
            double now = seen.now(partial);
            var eye = seen.at("chain_start", Vec3.ZERO, now);
            var end = seen.at("chain_end", Vec3.ZERO, now);
            if (eye != null && end != null) {
                if (holder instanceof Player player) {
                    for (var cable : Cables.view(player))
                        if (cable.slot() == 0 && player.level().getGameTime() - cable.tick() <= 4)
                            end = cable.before().lerp(cable.point(), partial);
                }
                var delta = end.subtract(eye).toVector3f();
                if (context.firstPerson())
                    delta.rotate(
                            new Quaternionf(game.gameRenderer.getMainCamera().rotation())
                                    .conjugate());
                var local = matrix.invert(new org.joml.Matrix4f()).transformDirection(delta);
                if (local.lengthSquared() > .001f) {
                    // Let the last sample fall under gravity on the way back to waiting.
                    // A linked action inherits the live vector at its first sample.
                    double since = now - seen.run().start();
                    double load =
                            seen.run().node().equals("main0") || seen.run().node().equals("special")
                                    ? Math.clamp(since / 4, 0, 1)
                                    : 1;
                    float mix =
                            (float)
                                    Math.min(
                                            load,
                                            Math.clamp((seen.run().end() + 5 - now) / 5, 0, 1));
                    chain.lerp(local.normalize((float) end.distanceTo(eye)), mix);
                }
            }
        }
        pose.pushPose();
        // The collar is 14 texels above the grip. The haft runs .85 block to the eye.
        pose.scale(.52f, 16 * .85f / 14f, .52f);
        pose.translate(-1. / 16, 13.5 / 16, 0);
        Parts.STAFF.draw(pose, buffers, light);
        pose.popPose();
        pose.translate(0, .85, 0);
        float length = chain.length();
        if (length < .20f) chain.set(down).mul(.20f);
        length = chain.length();
        pose.mulPose(turn(new Vector3f(1, 0, 0), chain));
        int count = Math.clamp(Math.round((length - .09f) * 9), 1, 28);
        float pitch = (length - .09f) / count;
        for (int i = 0; i < count; i++) {
            pose.pushPose();
            pose.translate((i + .5) * pitch, 0, 0);
            if ((i & 1) != 0) pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(16 * pitch / 3.15f, .41f, .41f);
            pose.translate(-4.25 / 16, -.5 / 16, 0);
            Parts.LINK.draw(pose, buffers, light);
            pose.popPose();
        }
        pose.translate(length, 0, 0);
        pose.mulPose(turn(new Vector3f(2, 4, 0), new Vector3f(-1, 0, 0)));
        pose.scale(.54f, .54f, .54f);
        pose.translate(6. / 16, -6. / 16, 0);
        Parts.HEAD.draw(pose, buffers, light);
        pose.popPose();
        return true;
    }
}
