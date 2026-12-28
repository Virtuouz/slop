package io.github.virtuouz.slop.bosses.attack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** How a boss gets from one stroke into the next, and whom a plain one meets. */
class MoveSettingsTest {
    private static final MoveSettings.Way WAY = new MoveSettings.Way(6, 120, 20, 3, 1.5, 0.5);

    /** Facing south, so that those to the east stand to its left. */
    private static MoveDriver.Entry to(double x, double z) {
        return WAY.to(new Vec3(5, 0, 5), 0, 0, new Vec3(5 + x, 0, 5 + z));
    }

    private static void same(double turn, double approach, double ticks, MoveDriver.Entry is) {
        assertEquals(turn, is.turn(), 1.0E-4);
        assertEquals(approach, is.approach(), 1.0E-6);
        assertEquals(ticks, is.ticks(), 1.0E-4);
    }

    @Test
    void itTurnsFromHowItStands() {
        // The last move left it with its back to where it struck, and somebody is there.
        MoveDriver.Entry entry = WAY.to(Vec3.ZERO, 0, 170, new Vec3(0, 0, -5));
        assertEquals(180, Math.abs(entry.turn()), 1.0E-4);
        assertEquals(WAY.ticks(), entry.ticks(), 1.0E-6);
    }

    @Test
    void itTurnsAndSteps() {
        same(0, 0, 6, to(0, 3));
        same(0, 1, 6, to(0, 4));
        same(0, 1.5, 6, to(0, 9));
        same(0, -0.5, 6, to(0, 1));
        same(-90, 0, 6, to(3, 0));
        same(90, 0, 6, to(-3, 0));
        // At 20 degrees a tick.
        double far = Math.toRadians(119);
        same(119, 0, 6, to(-3 * Math.sin(far), 3 * Math.cos(far)));
        same(
                -90,
                0,
                9,
                new MoveSettings.Way(6, 120, 10, 3, 0, 0).to(Vec3.ZERO, 0, 0, new Vec3(3, 0, 0)));
        assertNull(to(0, -3));
        same(0, -0.5, 6, to(0, 0));
    }

    /** A step takes at least a tick. */
    @Test
    void aStepWithoutTime() {
        same(
                0,
                1,
                1,
                new MoveSettings.Way(0, 180, 30, 3, 1, 0).to(Vec3.ZERO, 0, 0, new Vec3(0, 0, 9)));
    }

    @Test
    void aPlainOneMeetsWhatIsBeforeIt() {
        MoveSettings.Plain plain = new MoveSettings.Plain("", 20, List.of(10), 4, 120);
        assertTrue(plain.meets(Vec3.ZERO, 0, new Vec3(0, 0, 3.9)));
        assertFalse(plain.meets(Vec3.ZERO, 0, new Vec3(0, 0, 4.1)));
        assertTrue(plain.meets(Vec3.ZERO, 0, new Vec3(3, 0, 2)));
        assertFalse(plain.meets(Vec3.ZERO, 0, new Vec3(3, 0, 1)));
        assertTrue(plain.meets(Vec3.ZERO, 180, new Vec3(0, 0, -3)));
    }

    @Test
    void howFarOneStandsRoundIt() {
        assertEquals(90, MoveAttack.between(new Vec3(0, 0, 3), new Vec3(-5, 2, 0)), 1.0E-3);
        assertEquals(20, MoveAttack.between(way(170), way(-170)), 1.0E-3);
    }

    private static Vec3 way(double degrees) {
        return new Vec3(Math.cos(Math.toRadians(degrees)), 0, Math.sin(Math.toRadians(degrees)));
    }

    /** What is wrong with one stroke of these settings, or null. */
    @Nullable
    private static String problem(String json) {
        MoveSettings.Stroke stroke =
                MoveSettings.Stroke.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')))
                        .getOrThrow();
        return new MoveSettings(1, List.of(stroke)).problem();
    }

    @Test
    void mistakes() {
        assertEquals("strokes is empty", new MoveSettings(1, List.of()).problem());
        assertNull(problem("{}"));
        assertTrue(problem("{'plain': {'ticks': 20, 'hits': [21]}}").contains("21"));
        assertTrue(problem("{'stuck_from': 9, 'stuck_to': 5}").contains("stuck_from"));
        String frees = "'frees': {'part': 'claw', 'sort': 'claw'}";
        assertTrue(problem("{" + frees + "}").contains("frees"));
        assertNull(problem("{'stuck_from': 5, 'stuck_to': 9, " + frees + "}"));
    }

    /** The blows that her file speaks of are blows of that move. */
    @Test
    void herFileNamesBlowsThatThereAre() throws IOException {
        JsonObject attacks = read("boss_fight/aveline.json").getAsJsonObject("attacks");
        int named = 0;
        for (String attack : attacks.keySet()) {
            for (JsonElement each :
                    attacks.getAsJsonObject(attack)
                            .getAsJsonObject("settings")
                            .getAsJsonArray("strokes")) {
                MoveSettings.Stroke stroke =
                        MoveSettings.Stroke.CODEC.parse(JsonOps.INSTANCE, each).getOrThrow();
                List<String> blows = new ArrayList<>();
                read("slop_combat/graph/" + stroke.move().getPath() + ".json")
                        .getAsJsonObject("nodes")
                        .getAsJsonObject("stroke")
                        .getAsJsonArray("blows")
                        .forEach(blow -> blows.add(blow.getAsJsonObject().get("id").getAsString()));
                List<String> told = new ArrayList<>();
                stroke.once().forEach(told::addAll);
                stroke.pulls().forEach(pull -> told.add(pull.blow()));
                assertTrue(blows.containsAll(told), attack + ": " + told + " of " + blows);
                named += told.size();
            }
        }
        assertTrue(named > 0);
    }

    private static JsonObject read(String file) throws IOException {
        try (var in = MoveSettings.class.getResourceAsStream("/data/slop_bosses/" + file)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }
}
