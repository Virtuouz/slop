package io.github.virtuouz.slop.bosses.celophane;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.entity.PartSpec;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** Whatever works on her model of today must work on those of her further forms. */
class CelophaneFormTest {
    /** Bones that code looks for or that her attacks show and hide, for each hand. */
    private static final List<String> OF_A_HAND =
            List.of(
                    "aim_%s",
                    "aim_%s_at",
                    "hand_%s",
                    "hand_%s_skin",
                    "knuckles_%s_fine",
                    "glow_%s",
                    "light_%s",
                    "crack_%s",
                    "face_%s",
                    "eye_%s",
                    "finger1_%s",
                    "finger1_%s_mid",
                    "finger2_%s_tip",
                    "finger4_%s_tip",
                    "thumb_%s_tip",
                    "extra_hurt4_%s",
                    "extra_hurt4_%s_arm",
                    "extra_light4_%s",
                    "extra_chip1_%s",
                    "extra_chip2_%s",
                    "extra_chip4_%s",
                    "extra_broken_%s",
                    "extra_broken_%s_arm");

    private static final List<String> OTHERS =
            List.of(
                    "even_glow",
                    "smooth_joins",
                    "look",
                    "head",
                    "nose",
                    "crack_line",
                    "muzzle",
                    "heart",
                    "ring1",
                    "ring2",
                    "ring3",
                    DoomHands.STAR);

    @Test
    void theyHaveTheBonesThatHerAttacksUse() throws IOException {
        for (CelophaneForm form : CelophaneForm.ALL) {
            Set<String> bones = bones("celophane_" + form.look());
            Set<String> missing = new TreeSet<>(OTHERS);
            for (String side : DoomHands.SIDES) {
                OF_A_HAND.forEach(bone -> missing.add(bone.replace("%s", side)));
            }
            missing.removeAll(bones);
            assertTrue(missing.isEmpty(), form.look() + " lacks " + missing);
        }
    }

    @Test
    void theyHaveHerClipsAtTheirLength() throws IOException {
        JsonObject today = clips("celophane");
        for (CelophaneForm form : CelophaneForm.ALL) {
            JsonObject clips = clips("celophane_" + form.look());
            for (String name : today.keySet()) {
                assertTrue(clips.has(name), form.look() + " lacks " + name);
                assertEquals(length(today, name), length(clips, name), form.look() + " " + name);
            }
            for (String name : List.of("descend", "false_death")) {
                assertTrue(clips.has(name), form.look() + " lacks " + name);
            }
        }
    }

    /** The arm out of the crack is the same attack in every form, each with its own arm. */
    @Test
    void theirArmsHaveTheClipsOfHerFirst() throws IOException {
        JsonObject today = clips("celophane_arm");
        for (CelophaneForm form : CelophaneForm.ALL) {
            String model = "celophane_" + form.look() + "_arm";
            assertEquals(bones("celophane_arm"), bones(model), model);
            JsonObject clips = clips(model);
            assertEquals(today.keySet(), clips.keySet(), model);
            for (String name : today.keySet()) {
                assertEquals(length(today, name), length(clips, name), model + " " + name);
            }
        }
    }

    /** One that grew at once was carried on by the blending and flew out over the players. */
    @Test
    void noRingGrowsAtOnce() throws IOException {
        for (String model : List.of("celophane", "celophane_veil", "celophane_cosmos")) {
            JsonObject clips = clips(model);
            for (String name : clips.keySet()) {
                JsonObject bones = clips.getAsJsonObject(name).getAsJsonObject("bones");
                for (String bone : bones.keySet()) {
                    JsonObject moves = bones.getAsJsonObject(bone);
                    if (!bone.startsWith("ring") || !moves.has("scale")) {
                        continue;
                    }
                    JsonObject scale = moves.getAsJsonObject("scale");
                    double time = 0;
                    double size = Double.MAX_VALUE;
                    for (String key :
                            scale.keySet().stream()
                                    .filter(key -> !key.equals("vector"))
                                    .sorted(Comparator.comparingDouble(Double::parseDouble))
                                    .toList()) {
                        double now = Double.parseDouble(key);
                        double next =
                                scale.getAsJsonObject(key)
                                        .getAsJsonArray("vector")
                                        .get(0)
                                        .getAsDouble();
                        assertTrue(
                                next - size <= 3 * (now - time) + 0.01,
                                model + " " + name + ": " + bone + " at " + key);
                        time = now;
                        size = next;
                    }
                }
            }
        }
    }

    @Test
    void theirHitboxesHaveOneSetOfNames() {
        List<String> names = List.of("torso", "head", "hand_right", "hand_left");
        for (CelophaneForm form : CelophaneForm.ALL) {
            assertEquals(names, form.parts().stream().map(PartSpec::name).toList());
            assertEquals(names, form.weak().parts().stream().map(PartSpec::name).toList());
        }
    }

    private static double length(JsonObject clips, String name) {
        return clips.getAsJsonObject(name).get("animation_length").getAsDouble();
    }

    private static JsonObject clips(String model) throws IOException {
        return read("animations/entity/" + model + ".animation.json").getAsJsonObject("animations");
    }

    private static Set<String> bones(String model) throws IOException {
        Set<String> names = new TreeSet<>();
        JsonObject geometry =
                read("geo/entity/" + model + ".geo.json")
                        .getAsJsonArray("minecraft:geometry")
                        .get(0)
                        .getAsJsonObject();
        for (JsonElement bone : geometry.getAsJsonArray("bones")) {
            names.add(bone.getAsJsonObject().get("name").getAsString());
        }
        return names;
    }

    private static JsonObject read(String file) throws IOException {
        try (Reader reader =
                new InputStreamReader(
                        CelophaneFormTest.class.getResourceAsStream("/assets/slop_bosses/" + file),
                        StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
