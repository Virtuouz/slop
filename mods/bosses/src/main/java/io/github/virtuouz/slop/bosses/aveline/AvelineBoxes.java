package io.github.virtuouz.slop.bosses.aveline;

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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Takes Aveline's hitboxes along with what she does, so that a blow on what one sees hits: in her
 * last stage she hangs in the air, and her claw reaches far. A small table has the place and size
 * of each for every tick of every clip. AvelineBoxesTest makes it from the model.
 */
public final class AvelineBoxes {
    public static final String FILE = "/assets/slop_bosses/boxes/aveline.json";

    /** On her way back from a clip to how she stands, and from one gait to the next. */
    private static final int BACK = 4;

    /** From one of her moves into the next. */
    private static final int INTO = 6;

    /** At once, as the way there is worked out here. */
    private static final double AT_ONCE = 1000;

    /** Blocks per second. Slower than this she counts as standing. */
    private static final double STANDS = 0.2;

    private static final Map<String, Map<String, List<Box>>> TABLE = read();

    // Blocks per second, evened out.
    private double speed;
    @Nullable private Vec3 last;
    private int serial;
    private int age = BACK;
    private String clip = "";
    // Whether the clip is one she plays once, and no loop.
    private boolean once;
    private final Map<String, Box> now = new HashMap<>();
    // Where they were when this clip began.
    private final Map<String, Box> before = new HashMap<>();

    /**
     * @param at right, up and ahead, as in {@link PartSpec}
     */
    public record Box(Vec3 at, double width, double height) {
        Box lerp(Box to, double share) {
            return new Box(
                    at.lerp(to.at, share),
                    width + (to.width - width) * share,
                    height + (to.height - height) * share);
        }
    }

    private static Map<String, Map<String, List<Box>>> read() {
        Map<String, Map<String, List<Box>>> table = new HashMap<>();
        try (InputStream in = AvelineBoxes.class.getResourceAsStream(FILE)) {
            if (in == null) {
                return table;
            }
            JsonObject json =
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
            for (String name : json.keySet()) {
                Map<String, List<Box>> parts = new HashMap<>();
                for (Map.Entry<String, JsonElement> part : json.getAsJsonObject(name).entrySet()) {
                    List<Box> boxes = new ArrayList<>();
                    for (JsonElement box : part.getValue().getAsJsonArray()) {
                        boxes.add(box(box.getAsJsonArray()));
                    }
                    parts.put(part.getKey(), boxes);
                }
                table.put(name, parts);
            }
            return table;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Box box(JsonArray n) {
        return new Box(
                new Vec3(n.get(0).getAsDouble(), n.get(1).getAsDouble(), n.get(2).getAsDouble()),
                n.get(3).getAsDouble(),
                n.get(4).getAsDouble());
    }

    /** Where a hitbox belongs at a time of a clip, or null if the table doesn't say. */
    @Nullable
    public static Box at(String clip, String part, double ticks) {
        List<Box> boxes = TABLE.getOrDefault(clip, Map.of()).get(part);
        if (boxes == null) {
            return null;
        }
        double step = Math.clamp(ticks, 0, boxes.size() - 1);
        int from = (int) step;
        return boxes.get(from).lerp(boxes.get(Math.min(from + 1, boxes.size() - 1)), step - from);
    }

    /** How many ticks a clip has, or 0 if the table doesn't have it. */
    public static int ticks(String clip) {
        return TABLE.getOrDefault(clip, Map.of()).values().stream()
                .mapToInt(boxes -> boxes.size() - 1)
                .findFirst()
                .orElse(0);
    }

    public void tick(Boss boss) {
        measure(boss);
        if (fights(boss)) {
            return;
        }
        String plays = plays(boss);
        if (once && boss.animationSerial() != serial || !plays.equals(clip)) {
            serial = boss.animationSerial();
            clip = plays;
            age = 0;
            before.clear();
            before.putAll(now);
        }
        age++;
        // A clip waits at its start until she has come into it.
        int blend = once ? Look.blendTicks(boss.animation()) : BACK;
        double share = blend == 0 ? 1 : Math.min(1, (double) age / blend);
        double ticks = Math.max(0, age - blend) * (once ? (double) boss.animationPace() : 1);
        move(boss, ticks, share);
    }

    private void move(Boss boss, double ticks, double share) {
        for (PartSpec spec : boss.kind().parts()) {
            Box to = goes(spec.name(), ticks);
            if (to == null) {
                continue;
            }
            Box box = before.getOrDefault(spec.name(), to).lerp(to, share);
            now.put(spec.name(), box);
            boss.movePart(spec.name(), box.at, AT_ONCE);
            boss.sizePart(spec.name(), (float) box.width, (float) box.height);
        }
    }

    /** Her moves aren't animations of the boss: the combat engine says which and how far. */
    private boolean fights(Boss boss) {
        ResourceLocation move = boss.attacks() == null ? null : boss.attacks().move();
        if (move == null) {
            return false;
        }
        String path = move.getPath();
        String plays = "fight_" + path.substring(path.lastIndexOf('/') + 1);
        int ticks = boss.attacks().moveAge();
        if (!plays.equals(clip) || ticks < age) {
            clip = plays;
            before.clear();
            before.putAll(now);
        }
        age = ticks;
        once = false;
        move(boss, ticks, Math.min(1, ticks / (double) INTO));
        return true;
    }

    private void measure(Boss boss) {
        Vec3 at = boss.position();
        double moved =
                last == null ? 0 : at.subtract(last).horizontalDistance() * 20 / boss.getScale();
        last = at;
        // Not where she is put elsewhere.
        speed += ((moved > 40 ? 0 : moved) - speed) * 0.3;
    }

    /** The clip in the table for what she does now, found as her model finds it. */
    private String plays(Boss boss) {
        int stage = boss.stage();
        String plays = boss.animation().isEmpty() ? null : find(boss.animation(), stage);
        once = plays != null;
        if (once) {
            return plays;
        }
        String loop = boss.loop().isEmpty() && boss.isWeak() ? "weak" : boss.loop();
        String goesOn = loop.isEmpty() ? null : find(loop, stage);
        if (goesOn != null) {
            return goesOn;
        }
        Look look = boss.kind().looks().get("");
        double walk = Look.speed(look.walkSpeeds(), stage);
        double run = Look.speed(look.runSpeeds(), stage);
        String gait = speed < STANDS ? "idle" : speed > (walk + run) / 2 ? "run" : "walk";
        String found = find(gait, stage);
        return found == null ? "" : found;
    }

    @Nullable
    private static String find(String name, int stage) {
        for (String candidate : Look.animationNames(name, stage)) {
            if (TABLE.containsKey(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    @Nullable
    private Box goes(String part, double ticks) {
        if (once) {
            return at(clip, part, ticks);
        }
        if (clip.startsWith("fight_")) {
            return at(clip, part, ticks);
        }
        // She goes down once, and then breathes for as long as it lasts.
        String start = clip.startsWith("weak_") ? clip.replace("weak_", "weak_start_") : "";
        int down = ticks(start);
        return ticks < down
                ? at(start, part, ticks)
                : at(clip, part, (ticks - down) % Math.max(1, ticks(clip)));
    }
}
