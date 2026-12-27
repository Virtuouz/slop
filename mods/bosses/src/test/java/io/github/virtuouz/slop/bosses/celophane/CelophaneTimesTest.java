package io.github.virtuouz.slop.bosses.celophane;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/** Her fight plays each clip to its end: one cut short stops in the middle of a gesture. */
class CelophaneTimesTest {
    /** The models of her forms. */
    private static final List<String> FORMS =
            List.of("celophane", "celophane_veil", "celophane_cosmos");

    @TestFactory
    Stream<DynamicTest> theFightKnowsHowLongHerClipsTake() {
        return FORMS.stream()
                .map(form ->
                        DynamicTest.dynamicTest(
                                form, () -> theFightKnowsHowLongHerClipsTake(form)));
    }

    private static void theFightKnowsHowLongHerClipsTake(String form) throws IOException {
        JsonObject clips;
        try (Reader file =
                new InputStreamReader(
                        CelophaneTimesTest.class.getResourceAsStream(
                                "/assets/slop_bosses/animations/entity/"
                                        + form
                                        + ".animation.json"),
                        StandardCharsets.UTF_8)) {
            clips = JsonParser.parseReader(file).getAsJsonObject().getAsJsonObject("animations");
        }
        check(clips, CelophaneFight.PHASE_TICKS, "phase");
        check(clips, DoomFight.RAISE_TICKS, "doom_start");
        check(clips, FistsAttack.CLIP, "arms_out");
        check(clips, DoomFight.BEAM_END_TICKS, "beam_end");
        for (String state : List.of("doom", "doom_limp_left", "doom_limp_right")) {
            check(clips, DoomFight.BEAM_END_TICKS, state + "_beam_end");
        }
        for (String side : DoomHands.SIDES) {
            check(clips, FistsAttack.CLIP, "arm_in_" + side);
            check(clips, FistsAttack.CLIP, "arm_out_" + side);
            check(clips, FistsAttack.JOIN_TICKS, "arms_join_" + side);
            check(clips, DoomFight.HIT_TICKS, "doom_hit_" + side);
            check(clips, DoomFight.HIT_TICKS, "doom_last_hit_" + side);
            check(clips, DoomFight.DOWN_TICKS, "doom_down_" + side);
            check(clips, DoomFight.DOWN_TICKS, "doom_down_" + side + "_beam");
            check(clips, DoomFight.BROKEN_TICKS, "doom_broken_" + side);
        }
    }

    private static void check(JsonObject clips, int ticks, String name) {
        double seconds = clips.getAsJsonObject(name).get("animation_length").getAsDouble();
        assertEquals(ticks, seconds * 20, 0.01, name);
    }
}
