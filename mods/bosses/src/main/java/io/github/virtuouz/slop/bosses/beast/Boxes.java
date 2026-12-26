package io.github.virtuouz.slop.bosses.beast;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Look;
import io.github.virtuouz.slop.bosses.entity.PartSpec;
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

    /** On her way back from a clip to how she stands. */
    private static final int BACK = 4;

    /** At once, as the way there is worked out here. */
    private static final double AT_ONCE = 1000;

    // Blocks per second her gaits are made for, as in her Look.
    private static final double WALK = 2.35;
    private static final double RUN = 7.2;

    // For each clip, for each hitbox, right, up and ahead as in PartSpec. Her gaits have only their
    // middle.
    private static final Map<String, Map<String, List<Vec3>>> TABLE = read();

    // Blocks per second, evened out.
    private double speed;
    private Vec3 last = Vec3.ZERO;
    private int serial;
    // Of the clip that plays, in ticks, or since the last one ended.
    private int age;
    private String clip = "";
    private final Map<String, Vec3> now = new HashMap<>();
    // Where they were when this clip began, or the last one ended.
    private final Map<String, Vec3> before = new HashMap<>();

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

    void tick(Boss boss, List<PartSpec> parts) {
        double moved = boss.position().subtract(last).horizontalDistance() * 20 / boss.getScale();
        last = boss.position();
        // Not where she comes out of a pool elsewhere.
        speed += ((moved > 20 ? 0 : moved) - speed) * 0.3;
        String plays = boss.animation();
        if (boss.animationSerial() != serial || !plays.equals(clip)) {
            serial = boss.animationSerial();
            clip = plays;
            age = 0;
            before.clear();
            before.putAll(now);
        }
        age++;
        // A clip waits at its start until she has come into it.
        int blend = clip.isEmpty() ? BACK : Look.blendTicks(clip);
        double share = blend == 0 ? 1 : Math.min(1, (double) age / blend);
        double ticks = Math.max(0, age - blend) * boss.animationPace();
        for (PartSpec spec : parts) {
            Vec3 stands = goes(spec);
            Vec3 to = clip.isEmpty() ? null : at(clip, spec.name(), ticks);
            Vec3 place =
                    before.getOrDefault(spec.name(), stands).lerp(to == null ? stands : to, share);
            now.put(spec.name(), place);
            boss.movePart(spec.name(), place, AT_ONCE);
        }
    }

    /** How she stands, walks and runs, by her speed. */
    private Vec3 goes(PartSpec spec) {
        Vec3 stands = new Vec3(spec.right(), spec.up(), spec.ahead());
        Vec3 walks = at("walk", spec.name(), 0);
        Vec3 runs = at("run", spec.name(), 0);
        if (walks == null || runs == null) {
            return stands;
        }
        return speed < WALK
                ? stands.lerp(walks, speed / WALK)
                : walks.lerp(runs, Math.min(1, (speed - WALK) / (RUN - WALK)));
    }
}
