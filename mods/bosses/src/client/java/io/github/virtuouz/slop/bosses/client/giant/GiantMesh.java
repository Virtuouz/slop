package io.github.virtuouz.slop.bosses.client.giant;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Her model, made by {@code art/scripts/celophane_giant.mjs}. Each bone lies on the graphics card
 * by itself and is only turned from there, so that her size costs nothing.
 */
final class GiantMesh implements AutoCloseable {
    static final ResourceLocation FILE = SlopBosses.id("mesh/celophane_giant.json");

    /** Of a face: which way it looks, and four corners of place and texture. */
    static final int FACE = 3 + 4 * 5;

    private final GiantBones bones;
    // Per bone: its faces, one after the other.
    private final float[][] faces;
    private final float[] radius;
    private final VertexBuffer[] buffers;

    private GiantMesh(GiantBones bones, float[][] faces) {
        this.bones = bones;
        this.faces = faces;
        radius = new float[faces.length];
        buffers = new VertexBuffer[faces.length];
        for (int i = 0; i < faces.length; i++) {
            for (int at = 0; at < faces[i].length; at += FACE) {
                for (int k = at + 3; k < at + FACE; k += 5) {
                    float x = faces[i][k];
                    float y = faces[i][k + 1];
                    float z = faces[i][k + 2];
                    radius[i] = Math.max(radius[i], (float) Math.sqrt(x * x + y * y + z * z));
                }
            }
        }
    }

    static GiantMesh read(ResourceManager resources) throws IOException {
        JsonObject json;
        try (Reader reader = resources.getResourceOrThrow(FILE).openAsReader()) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        }
        float[] size = floats(json.getAsJsonArray("texture"));
        List<GiantBones.Bone> bones = new ArrayList<>();
        Map<String, Integer> numbers = new HashMap<>();
        List<float[]> faces = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            String name = bone.get("name").getAsString();
            float[][] poses = null;
            if (bone.has("poses")) {
                JsonArray all = bone.getAsJsonArray("poses");
                poses = new float[all.size()][];
                for (int i = 0; i < poses.length; i++) {
                    poses[i] = floats(all.get(i).getAsJsonArray());
                }
            }
            numbers.put(name, bones.size());
            bones.add(
                    new GiantBones.Bone(
                            name,
                            numbers.getOrDefault(bone.get("parent").getAsString(), -1),
                            floats(bone.getAsJsonArray("pivot")),
                            bone.has("rest") ? floats(bone.getAsJsonArray("rest")) : null,
                            poses));
            JsonArray list = bone.getAsJsonArray("faces");
            float[] own = new float[list.size() * FACE];
            for (int i = 0; i < list.size(); i++) {
                float[] face = floats(list.get(i).getAsJsonArray());
                if (face.length != FACE) {
                    throw new IOException("A face of " + face.length + " numbers in " + name);
                }
                for (int k = 6; k < FACE; k += 5) {
                    face[k] /= size[0];
                    face[k + 1] /= size[1];
                }
                turnOut(face);
                System.arraycopy(face, 0, own, i * FACE, FACE);
            }
            faces.add(own);
        }
        return new GiantMesh(new GiantBones(bones), faces.toArray(new float[0][]));
    }

    /** The corners in the order in which the graphics card takes this side for the outer one. */
    private static void turnOut(float[] face) {
        float[] a = new float[3];
        float[] b = new float[3];
        for (int i = 0; i < 3; i++) {
            a[i] = face[8 + i] - face[3 + i];
            b[i] = face[13 + i] - face[3 + i];
        }
        float out =
                (a[1] * b[2] - a[2] * b[1]) * face[0]
                        + (a[2] * b[0] - a[0] * b[2]) * face[1]
                        + (a[0] * b[1] - a[1] * b[0]) * face[2];
        if (out < 0) {
            for (int i = 0; i < 5; i++) {
                float corner = face[8 + i];
                face[8 + i] = face[18 + i];
                face[18 + i] = corner;
            }
        }
    }

    private static float[] floats(JsonArray array) {
        float[] values = new float[array.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = array.get(i).getAsFloat();
        }
        return values;
    }

    GiantBones bones() {
        return bones;
    }

    float[] faces(int bone) {
        return faces[bone];
    }

    /** How far a bone's faces go from its turning point. */
    float radius(int bone) {
        return radius[bone];
    }

    /** What lies on the graphics card of a bone, put there when it is first asked for. */
    VertexBuffer buffer(int bone) {
        if (buffers[bone] == null) {
            float[] own = faces[bone];
            int size = Math.max(1, own.length / FACE) * 4;
            try (ByteBufferBuilder bytes =
                    new ByteBufferBuilder(size * DefaultVertexFormat.NEW_ENTITY.getVertexSize())) {
                BufferBuilder to =
                        new BufferBuilder(
                                bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
                for (int at = 0; at < own.length; at += FACE) {
                    for (int k = at + 3; k < at + FACE; k += 5) {
                        vertex(
                                to,
                                own[k],
                                own[k + 1],
                                own[k + 2],
                                own[k + 3],
                                own[k + 4],
                                own[at],
                                own[at + 1],
                                own[at + 2]);
                    }
                }
                buffers[bone] = upload(to.buildOrThrow());
            }
        }
        return buffers[bone];
    }

    static VertexBuffer upload(MeshData data) {
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(data);
        VertexBuffer.unbind();
        return buffer;
    }

    static void vertex(
            BufferBuilder to,
            float x,
            float y,
            float z,
            float u,
            float v,
            float nx,
            float ny,
            float nz) {
        to.addVertex(x, y, z)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(nx, ny, nz);
    }

    @Override
    public void close() {
        for (int i = 0; i < buffers.length; i++) {
            if (buffers[i] != null) {
                buffers[i].close();
                buffers[i] = null;
            }
        }
    }
}
