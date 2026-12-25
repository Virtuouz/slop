package io.github.virtuouz.slop.bosses.entity;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** What her clips must keep to, whoever makes them anew. */
class CelophaneClipsTest {
    /**
     * How far down her body may go, in pixels of the model, of 16 a block: as far as the bow takes
     * her until her chest is at the ground, and the breathing there.
     */
    private static final double DEEPEST = 350;

    /** The bones that carry all of her body. */
    private static final List<String> BODY = List.of("root", "float");

    /** The clips of her lightning that follow each other, for a hand and the other one. */
    private static final List<List<String>> FOLLOW =
            List.of(
                    List.of("wave_%s", "hold_%s"),
                    List.of("reach_%s", "hold_%s"),
                    List.of("hold_%s", "again_%s"),
                    List.of("again_%s", "hold_%s"),
                    List.of("hold_%s", "down_%s"),
                    // Both hands, named by the one that gives the beat.
                    List.of("upbeat_%s", "open_%s"),
                    List.of("open_%s", "cross_%s"),
                    List.of("cross_%s", "sweep_%s"),
                    List.of("sweep_%s", "cross_%s"),
                    List.of("open_%s", "last_%s_other"),
                    List.of("sweep_%s", "last_%s_other"),
                    List.of("cross_%s", "last_%s_beat"),
                    List.of("last_%s_beat", "cut_%s_beat"),
                    List.of("last_%s_other", "cut_%s_other"));

    /** The first and the last of them: she stands before and after. */
    private static final List<String> BEGIN = List.of("wave_%s", "reach_%s", "upbeat_%s");

    private static final List<String> END = List.of("down_%s", "cut_%s_beat", "cut_%s_other");

    /** They follow without blending, so a difference would be a jump. In degrees and pixels. */
    @Test
    void herLightningJoinsUp() throws IOException {
        JsonObject clips = clips();
        List<String> jumps = new ArrayList<>();
        for (String hand : List.of("left", "right")) {
            for (List<String> pair : FOLLOW) {
                String[] names =
                        pair.stream()
                                .map(name -> "lightning_" + name)
                                .map(name -> name.replace("%s", hand))
                                .toArray(String[]::new);
                compare(clips, names[0], true, names[1], jumps);
            }
            // And home again: standing begins where they end.
            for (String name : END) {
                compare(clips, "lightning_" + name.replace("%s", hand), true, "idle", jumps);
            }
            for (String name : BEGIN) {
                compare(clips, "lightning_" + name.replace("%s", hand), false, "idle", jumps);
            }
        }
        assertTrue(jumps.isEmpty(), "Jumps: " + jumps);
    }

    private static void compare(
            JsonObject clips, String from, boolean atItsEnd, String to, List<String> jumps) {
        JsonObject a = clips.getAsJsonObject(from).getAsJsonObject("bones");
        JsonObject b = clips.getAsJsonObject(to).getAsJsonObject("bones");
        Set<String> bones = new TreeSet<>(a.keySet());
        bones.addAll(b.keySet());
        for (String bone : bones) {
            for (String channel : List.of("rotation", "position")) {
                double[] one = pose(a, bone, channel, atItsEnd);
                double[] two = pose(b, bone, channel, false);
                for (int i = 0; i < 3; i++) {
                    double apart = Math.abs(one[i] - two[i]);
                    if (channel.equals("rotation")) {
                        apart = Math.abs(Math.IEEEremainder(apart, 360));
                    }
                    // The light in a hand has no size at a seam, wherever it is.
                    // How far she points at the place is told by a height of up to one pixel.
                    double most = bone.startsWith("aim_") ? 0.05 : 0.6;
                    if (apart > most && !bone.startsWith("glow_")) {
                        jumps.add(from + " to " + to + ": " + bone + " " + channel + " " + apart);
                    }
                }
            }
        }
    }

    /** The first or last key of a bone, or rest. */
    private static double[] pose(JsonObject bones, String bone, String channel, boolean last) {
        if (!bones.has(bone) || !bones.getAsJsonObject(bone).has(channel)) {
            return new double[3];
        }
        JsonObject keys = bones.getAsJsonObject(bone).getAsJsonObject(channel);
        if (!keys.has("vector")) {
            Comparator<String> byTime = Comparator.comparingDouble(Double::parseDouble);
            keys =
                    keys.getAsJsonObject(
                            last
                                    ? Collections.max(keys.keySet(), byTime)
                                    : Collections.min(keys.keySet(), byTime));
        }
        return keys.getAsJsonArray("vector").asList().stream()
                .mapToDouble(JsonElement::getAsDouble)
                .toArray();
    }

    /** A clip that goes by two names was once scaled twice and sank her out of sight. */
    @Test
    void noClipSinksHerBodyIntoTheGround() throws IOException {
        JsonObject clips = clips();
        List<String> sunk = new ArrayList<>();
        for (Map.Entry<String, JsonElement> clip : clips.entrySet()) {
            double depth = 0;
            JsonObject bones = clip.getValue().getAsJsonObject().getAsJsonObject("bones");
            for (String bone : BODY) {
                if (bones.has(bone) && bones.getAsJsonObject(bone).has("position")) {
                    depth += -lowest(bones.getAsJsonObject(bone).getAsJsonObject("position"));
                }
            }
            if (depth > DEEPEST) {
                sunk.add(clip.getKey() + " " + depth);
            }
        }
        assertTrue(sunk.isEmpty(), "Sunk into the ground: " + sunk);
    }

    private static JsonObject clips() throws IOException {
        try (Reader file =
                new InputStreamReader(
                        CelophaneClipsTest.class.getResourceAsStream(
                                "/assets/slop_bosses/animations/entity/celophane.animation.json"),
                        StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(file).getAsJsonObject().getAsJsonObject("animations");
        }
    }

    /** The lowest height among a bone's keys, or 0. */
    private static double lowest(JsonObject position) {
        if (position.has("vector")) {
            return Math.min(0, position.getAsJsonArray("vector").get(1).getAsDouble());
        }
        return position.entrySet().stream()
                .mapToDouble(key -> lowest(key.getValue().getAsJsonObject()))
                .min()
                .orElse(0);
    }
}
