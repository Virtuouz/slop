package io.github.virtuouz.slop.bosses.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** What the clips of Morwenna's last form must keep to, as her moves are timed by them. */
class MorwennaBeastClipsTest {
    /** The seconds each takes. Whoever changes one changes the move that plays it too. */
    private static final Map<String, Double> LENGTHS =
            Map.ofEntries(
                    Map.entry("swipe_right", 1.1),
                    Map.entry("swipe_left", 1.1),
                    Map.entry("swipe_right_follow", 0.9),
                    Map.entry("swipe_left_follow", 0.9),
                    Map.entry("swipe_both", 1.3),
                    Map.entry("swipe_both_follow", 1.1),
                    Map.entry("swipe_both_follow_left", 1.1),
                    Map.entry("dive", 0.8),
                    Map.entry("rise", 1.6),
                    Map.entry("spawn", 1.6),
                    Map.entry("uppercut", 1.2),
                    Map.entry("pool_swipe", 1.3),
                    Map.entry("portal_dash", 1.1),
                    Map.entry("volley", 2.2),
                    Map.entry("weak_start", 0.8),
                    Map.entry("weak_end", 1.0),
                    Map.entry("hurt", 0.35),
                    Map.entry("death", 3.2));

    private static final Set<String> REPEATED = Set.of("idle", "walk", "run", "prayer", "weak");

    @Test
    void everyMoveHasItsClip() throws IOException {
        Map<String, Double> lengths = new TreeMap<>();
        Set<String> repeated = new TreeSet<>();
        JsonObject clips = clips();
        for (String name : clips.keySet()) {
            JsonObject clip = clips.getAsJsonObject(name);
            if (clip.has("loop") && clip.get("loop").getAsString().equals("true")) {
                repeated.add(name);
            } else {
                lengths.put(name, clip.get("animation_length").getAsDouble());
            }
        }
        assertEquals(new TreeMap<>(LENGTHS), lengths);
        assertEquals(new TreeSet<>(REPEATED), repeated);
    }

    /** A bone that a clip leaves out would jump back to rest at once. A flinch goes on top. */
    @Test
    void everyClipMovesTheSameBones() throws IOException {
        JsonObject clips = clips();
        Set<String> standing = bones(clips, "idle");
        for (String name : clips.keySet()) {
            if (!name.equals("hurt")) {
                assertEquals(standing, bones(clips, name), name);
            }
        }
        for (String bone : bones(clips, "hurt")) {
            assertTrue(!standing.contains(bone), bone + " is moved by a flinch and by a move");
        }
    }

    /** The game turns this one towards whom she hunts. */
    @Test
    void noClipMovesTheLook() throws IOException {
        JsonObject clips = clips();
        for (String name : clips.keySet()) {
            for (String bone : List.of("look", "head_look")) {
                assertTrue(!bones(clips, name).contains(bone), name + " moves " + bone);
            }
        }
    }

    private static Set<String> bones(JsonObject clips, String name) {
        return new TreeSet<>(clips.getAsJsonObject(name).getAsJsonObject("bones").keySet());
    }

    private static JsonObject clips() throws IOException {
        String file = "/assets/slop_bosses/animations/entity/morwenna_beast.animation.json";
        try (Reader reader =
                new InputStreamReader(
                        MorwennaBeastClipsTest.class.getResourceAsStream(file),
                        StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
        }
    }
}
