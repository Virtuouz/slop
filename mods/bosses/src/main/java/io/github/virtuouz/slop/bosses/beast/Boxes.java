package io.github.virtuouz.slop.bosses.beast;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.PartSpec;
import io.github.virtuouz.slop.bosses.entity.Stance;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Takes her hitboxes along with her clips, so that a blow on what one sees hits. Where each of them
 * is, is in a small table with a place for every tick. A test makes the table from the model and
 * compares it.
 */
public final class Boxes {
    public static final String FILE = "/assets/slop_bosses/boxes/morwenna_beast.json";

    /** At once, as the way there is worked out here. */
    private static final double AT_ONCE = 1000;

    // For each clip, for each hitbox, right, up and ahead as in PartSpec.
    private static final Map<String, Map<String, List<Vec3>>> TABLE = read();

    private Boxes() {}

    private static Map<String, Map<String, List<Vec3>>> read() {
        Map<String, Map<String, List<Vec3>>> table = new HashMap<>();
        try (InputStream in = Boxes.class.getResourceAsStream(FILE)) {
            if (in == null) {
                return table;
            }
            JsonObject json =
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
            for (String clip : json.keySet()) {
                Map<String, List<Vec3>> parts = new HashMap<>();
                for (Map.Entry<String, JsonElement> part : json.getAsJsonObject(clip).entrySet()) {
                    List<Vec3> places = new ArrayList<>();
                    for (JsonElement place : part.getValue().getAsJsonArray()) {
                        JsonArray at = place.getAsJsonArray();
                        places.add(
                                new Vec3(
                                        at.get(0).getAsDouble(),
                                        at.get(1).getAsDouble(),
                                        at.get(2).getAsDouble()));
                    }
                    parts.put(part.getKey(), places);
                }
                table.put(clip, parts);
            }
            return table;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Where a hitbox belongs at a time of a clip, or null if the table doesn't say. */
    @Nullable
    public static Vec3 at(String clip, String part, double ticks) {
        List<Vec3> places = TABLE.getOrDefault(clip, Map.of()).get(part);
        if (places == null) {
            return null;
        }
        double step = Math.clamp(ticks, 0, places.size() - 1);
        int from = (int) step;
        return places.get(from)
                .lerp(places.get(Math.min(from + 1, places.size() - 1)), step - from);
    }

    /** Puts them where the pose is that she shows now. */
    static void place(Boss boss) {
        Stance stance = boss.stance();
        if (stance == null) {
            return;
        }
        for (PartSpec spec : boss.kind().parts()) {
            Vec3 there = at(stance.clip(), spec.name(), stance.second() * 20);
            Vec3 stands = new Vec3(spec.right(), spec.up(), spec.ahead());
            boss.movePart(spec.name(), stance.drawn(boss, there == null ? stands : there), AT_ONCE);
        }
    }
}
