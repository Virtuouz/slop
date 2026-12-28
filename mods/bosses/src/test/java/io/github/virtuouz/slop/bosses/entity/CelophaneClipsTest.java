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
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/** What her clips must keep to in each of her forms, whoever makes them anew. */
class CelophaneClipsTest {
    /** The models of her forms. */
    private static final List<String> FORMS =
            List.of("celophane", "celophane_veil", "celophane_cosmos");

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
                    List.of("wave_%s", "lift_%s"),
                    List.of("reach_%s", "lift_%s"),
                    List.of("lift_%s", "again_%s"),
                    List.of("again_%s", "lift_%s"),
                    List.of("lift_%s", "down_%s"),
                    // Both hands, named by the one that calls the strikes.
                    List.of("upbeat_%s", "rise_%s"),
                    List.of("rise_%s", "inward_%s"),
                    List.of("inward_%s", "outward_%s"),
                    List.of("outward_%s", "inward_%s"),
                    List.of("rise_%s", "last_%s_out"),
                    List.of("outward_%s", "last_%s_out"),
                    List.of("inward_%s", "last_%s_in"),
                    List.of("last_%s_out", "fade_%s"),
                    List.of("last_%s_in", "fade_%s"));

    /** The first and the last of them: she stands before and after. */
    private static final List<String> BEGIN = List.of("wave_%s", "reach_%s", "upbeat_%s");

    private static final List<String> END = List.of("down_%s", "fade_%s");

    /** They follow without blending, so a difference would be a jump. In degrees and pixels. */
    @TestFactory
    Stream<DynamicTest> herLightningJoinsUp() {
        return FORMS.stream()
                .map(form -> DynamicTest.dynamicTest(form, () -> herLightningJoinsUp(form)));
    }

    private static void herLightningJoinsUp(String form) throws IOException {
        JsonObject clips = clips(form);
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

    /** What of her other moves follows by plan. Whatever meets half way is bent into the next. */
    @TestFactory
    Stream<DynamicTest> herOtherMovesJoinUp() {
        return FORMS.stream()
                .map(form -> DynamicTest.dynamicTest(form, () -> herOtherMovesJoinUp(form)));
    }

    private static void herOtherMovesJoinUp(String form) throws IOException {
        JsonObject clips = clips(form);
        List<String> jumps = new ArrayList<>();
        for (String name : List.of("phase", "beam_charge", "arm_in_left", "arm_in_right")) {
            compare(clips, name, false, "idle", jumps);
        }
        compare(clips, "doom_start", false, "idle", jumps);
        for (String name :
                List.of("phase", "beam_end", "arm_out_left", "arm_out_right", "arms_out")) {
            compare(clips, name, true, "idle", jumps);
        }
        compare(clips, "arms_held", true, "arms_held", jumps);
        compare(clips, "arms_held", true, "arms_out", jumps);
        for (String hand : List.of("left", "right")) {
            compare(clips, "arm_in_" + hand, true, "arm_held_" + hand, jumps);
            compare(clips, "arm_held_" + hand, true, "arm_out_" + hand, jumps);
            compare(clips, "arm_held_" + hand, true, "arms_join_" + hand, jumps);
            compare(clips, "arms_join_" + hand, true, "arms_held", jumps);
            compare(clips, "doom_down_" + hand, false, "doom", jumps);
            compare(clips, "doom_down_" + hand, true, "doom_limp_" + hand, jumps);
            String wait = "doom_limp_" + hand + "_beam_wait";
            compare(clips, "doom_down_" + hand + "_beam", true, wait, jumps);
            compare(clips, "doom_broken_" + hand, true, "bowed", jumps);
        }
        // Her rings and hair have no weight that would show it.
        jumps.removeIf(jump -> jump.matches(".*: (ring|hair|gown|spark_).*"));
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
    @TestFactory
    Stream<DynamicTest> noClipSinksHerBodyIntoTheGround() {
        return FORMS.stream()
                .map(form ->
                        DynamicTest.dynamicTest(form, () -> noClipSinksHerBodyIntoTheGround(form)));
    }

    private static void noClipSinksHerBodyIntoTheGround(String form) throws IOException {
        JsonObject clips = clips(form);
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

    private static JsonObject clips(String form) throws IOException {
        try (Reader file =
                new InputStreamReader(
                        CelophaneClipsTest.class.getResourceAsStream(
                                "/assets/slop_bosses/animations/entity/"
                                        + form
                                        + ".animation.json"),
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
