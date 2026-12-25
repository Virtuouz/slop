package io.github.virtuouz.slop.bosses.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * What {@code wear/<model>.json} says of a model that holds two worn states and what its
 * instruments look like awake: when each of its boxes is drawn. {@code bula_worn.mjs} writes and
 * explains it.
 */
final class WornParts {
    enum Kind {
        FIRST,
        SECOND,
        FLAKE,
        AWAKE_FIRST,
        AWAKE_SECOND,
        ALWAYS;

        private static final Kind[] ALL = values();
    }

    // Blocks from the middle of the change to the farthest boxes, in the model's own size.
    private static final float REACH = 118 / 16F;
    // Marks a box with light of its own.
    private static final int LIT = 8;

    /**
     * One box.
     *
     * @param from when a change reaches its lower end, {@code to} its upper end
     * @param off how far from its place it is at the other end of its move, in blocks; null if it
     *     doesn't move
     * @param turn how it is turned there
     * @param far from the middle of the change, 0 to 1
     */
    record Part(
            GeoCube cube,
            Kind kind,
            boolean lit,
            float from,
            float to,
            @Nullable Vector3f off,
            @Nullable Quaternionf turn,
            Vector3f middle,
            float low,
            float high,
            float far) {}

    /** The soft light about a bone of an instrument that is awake. */
    record Aura(float red, float green, float blue, float radius, Vector3f middle) {}

    private record Line(int kind, float from, float to, float @Nullable [] move) {}

    private final Map<String, List<Line>> lines = new HashMap<>();
    private final Map<String, Integer> instruments = new HashMap<>();
    private final Map<String, Aura> auras = new HashMap<>();
    // By the bone itself: a model loaded again has new ones.
    private final Map<GeoBone, List<Part>> parts = new HashMap<>();
    private final Vector3f heart;

    private WornParts(JsonObject json) {
        heart = vector(json.getAsJsonArray("heart"), 0);
        for (JsonElement element : json.getAsJsonArray("instruments")) {
            JsonObject instrument = element.getAsJsonObject();
            Instrument which = Instrument.of(GsonHelper.getAsString(instrument, "name"));
            if (which == null) {
                continue;
            }
            for (JsonElement about : instrument.getAsJsonArray("bones")) {
                JsonArray a = about.getAsJsonArray();
                String bone = a.get(0).getAsString();
                auras.put(
                        bone,
                        new Aura(
                                a.get(1).getAsFloat() / 255,
                                a.get(2).getAsFloat() / 255,
                                a.get(3).getAsFloat() / 255,
                                a.get(4).getAsFloat() / 16,
                                vector(a, 5)));
            }
            for (JsonElement bone : instrument.getAsJsonArray("wakes")) {
                instruments.put(bone.getAsString(), which.ordinal());
            }
        }
        json.getAsJsonObject("bones")
                .entrySet()
                .forEach(entry -> {
                    List<Line> own = new ArrayList<>();
                    for (JsonElement line : entry.getValue().getAsJsonArray()) {
                        JsonArray a = line.getAsJsonArray();
                        float[] move = a.size() > 3 ? new float[7] : null;
                        for (int i = 0; move != null && i < 7; i++) {
                            move[i] = a.get(3 + i).getAsFloat();
                        }
                        own.add(
                                new Line(
                                        a.get(0).getAsInt(),
                                        a.get(1).getAsFloat(),
                                        a.get(2).getAsFloat(),
                                        move));
                    }
                    lines.put(entry.getKey(), own);
                });
    }

    /** Three numbers of a list, in the model's units, as blocks. */
    private static Vector3f vector(JsonArray from, int at) {
        return new Vector3f(
                        from.get(at).getAsFloat(),
                        from.get(at + 1).getAsFloat(),
                        from.get(at + 2).getAsFloat())
                .div(16);
    }

    /** Those of the model, or null if it has none. */
    @Nullable
    static WornParts of(String model) {
        ResourceLocation file = SlopBosses.id("wear/" + model + ".json");
        var found = Minecraft.getInstance().getResourceManager().getResource(file);
        if (found.isEmpty()) {
            return null;
        }
        try (Reader reader = found.get().openAsReader()) {
            return new WornParts(GsonHelper.parse(reader));
        } catch (IOException | RuntimeException e) {
            SlopBosses.LOGGER.warn("Could not read {}: drawing every box of it", file, e);
            return null;
        }
    }

    /** Which instrument the bone is of, or -1. */
    int instrument(String bone) {
        return instruments.getOrDefault(bone, -1);
    }

    @Nullable
    Aura aura(String bone) {
        return auras.get(bone);
    }

    List<Part> parts(GeoBone bone) {
        return parts.computeIfAbsent(bone, this::read);
    }

    private List<Part> read(GeoBone bone) {
        List<Line> own = lines.getOrDefault(bone.getName(), List.of());
        List<GeoCube> cubes = bone.getCubes();
        if (own.size() != cubes.size()) {
            // Another model than ours, such as a resource pack's: all of it, always.
            own = cubes.stream().map(cube -> new Line(5, 0, 0, null)).toList();
        }
        List<Part> read = new ArrayList<>();
        for (int i = 0; i < cubes.size(); i++) {
            read.add(read(cubes.get(i), own.get(i)));
        }
        return read;
    }

    private Part read(GeoCube cube, Line line) {
        Vector3f low = new Vector3f(Float.MAX_VALUE);
        Vector3f high = new Vector3f(-Float.MAX_VALUE);
        for (GeoQuad quad : cube.quads()) {
            if (quad != null) {
                for (GeoVertex vertex : quad.vertices()) {
                    low.min(vertex.position());
                    high.max(vertex.position());
                }
            }
        }
        // Boxes turn about their middle, so it is the same before and after their own turn.
        Vector3f middle = new Vector3f(low).add(high).mul(0.5F);
        float[] move = line.move;
        return new Part(
                cube,
                Kind.ALL[Math.min(line.kind & (LIT - 1), Kind.ALL.length - 1)],
                (line.kind & LIT) != 0,
                line.from,
                line.to,
                move == null ? null : new Vector3f(move[0], move[1], move[2]).div(16),
                move == null ? null : new Quaternionf(move[3], move[4], move[5], move[6]),
                middle,
                low.y,
                high.y,
                Math.min(1, middle.distance(heart) / REACH));
    }
}
