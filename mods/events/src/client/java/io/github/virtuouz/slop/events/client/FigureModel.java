package io.github.virtuouz.slop.events.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Vector3f;

/**
 * A model from {@code assets/slop_events/figure}. The files count as the art scripts do: 16 to a
 * block, feet at 0, the front at -z and the figure's right at +x. The game's own models are upside
 * down, which this turns around in one place.
 */
final class FigureModel {
    final ModelPart root;
    private final Map<String, ModelPart> bones = new LinkedHashMap<>();
    private final Map<String, String> parents = new HashMap<>();
    final ResourceLocation texture;
    final ResourceLocation glow;

    private FigureModel(ResourceManager files, String name) {
        texture = id("textures/figure/" + name + ".png");
        glow = id("textures/figure/" + name + "_glow.png");
        JsonObject json;
        try (var reader = files.openAsReader(id("figure/" + name + ".json"))) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        var size = json.getAsJsonArray("texture");
        int width = size.get(0).getAsInt();
        int height = size.get(1).getAsInt();
        var children = new HashMap<String, Map<String, ModelPart>>();
        var pivots = new HashMap<String, Vector3f>();
        ModelPart top = null;
        for (var entry : json.getAsJsonArray("bones")) {
            var bone = entry.getAsJsonObject();
            var key = bone.get("name").getAsString();
            var pivot = vector(bone.getAsJsonArray("pivot"));
            pivots.put(key, pivot);
            var own = new HashMap<String, ModelPart>();
            children.put(key, own);
            var plain = new ArrayList<ModelPart.Cube>();
            int turned = 0;
            for (var item : bone.getAsJsonArray("boxes")) {
                var box = item.getAsJsonObject();
                if (!box.has("rotation")) {
                    plain.add(cube(box, pivot, width, height));
                    continue;
                }
                var about = vector(box.getAsJsonArray("pivot"));
                var part = new ModelPart(List.of(cube(box, about, width, height)), Map.of());
                pose(part, about, pivot, box);
                own.put("box" + turned++, part);
            }
            var part = new ModelPart(plain, own);
            bones.put(key, part);
            if (bone.has("parent")) {
                var parent = bone.get("parent").getAsString();
                parents.put(key, parent);
                pose(part, pivot, pivots.get(parent), bone);
                children.get(parent).put(key, part);
            } else {
                pose(part, pivot, new Vector3f(0, 24, 0), bone);
                top = part;
            }
        }
        root = top;
    }

    static FigureModel load(ResourceManager files, String name) {
        return new FigureModel(files, name);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_events", path);
    }

    private static Vector3f vector(JsonArray json) {
        return new Vector3f(
                json.get(0).getAsFloat(), json.get(1).getAsFloat(), json.get(2).getAsFloat());
    }

    private static void pose(ModelPart part, Vector3f pivot, Vector3f from, JsonObject json) {
        var turn =
                json.has("rotation")
                        ? vector(json.getAsJsonArray("rotation")).mul((float) Math.PI / 180)
                        : new Vector3f();
        part.setInitialPose(
                PartPose.offsetAndRotation(
                        from.x - pivot.x,
                        from.y - pivot.y,
                        pivot.z - from.z,
                        -turn.x,
                        -turn.y,
                        turn.z));
        part.resetPose();
    }

    private static ModelPart.Cube cube(JsonObject box, Vector3f pivot, int width, int height) {
        var from = vector(box.getAsJsonArray("from"));
        var size = vector(box.getAsJsonArray("size"));
        var uv = box.getAsJsonArray("uv");
        return new ModelPart.Cube(
                uv.get(0).getAsInt(),
                uv.get(1).getAsInt(),
                pivot.x - from.x - size.x,
                pivot.y - from.y - size.y,
                from.z - pivot.z,
                size.x,
                size.y,
                size.z,
                0,
                0,
                0,
                false,
                width,
                height,
                EnumSet.allOf(Direction.class));
    }

    boolean has(String bone) {
        return bones.containsKey(bone);
    }

    void reset() {
        bones.values().forEach(ModelPart::resetPose);
    }

    /**
     * Adds to the pose of rest, in the files' own directions: degrees, and sixteenths of a block.
     */
    void add(String bone, float[] by) {
        var part = bones.get(bone);
        if (part == null) return;
        float turn = (float) Math.PI / 180;
        part.xRot -= by[0] * turn;
        part.yRot -= by[1] * turn;
        part.zRot += by[2] * turn;
        part.x -= by[3];
        part.y -= by[4];
        part.z += by[5];
    }

    /** Goes to where this bone turns, with everything it hangs on. */
    void moveTo(PoseStack stack, String bone) {
        var parent = parents.get(bone);
        if (parent != null) moveTo(stack, parent);
        bones.get(bone).translateAndRotate(stack);
    }
}
