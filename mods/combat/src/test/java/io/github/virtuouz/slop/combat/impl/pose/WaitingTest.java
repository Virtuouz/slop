package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class WaitingTest {
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));

    @Test
    void greatswordUsesItsOwnTwoHandedOpening() throws Exception {
        assertEquals(2, Waiting.row("sword"));
        assertEquals(-1, Waiting.row("ultra_greatsword"));
        for (int side : new int[] {1, -1}) check("ultra_greatsword", side);
    }

    @Test
    void everyInstalledMeleeRowDrawsBothWays() throws Exception {
        for (var folder :
                new Path[] {
                    MOD.resolve(
                            "../weapons/src/main/resources/data/slop_weapons/slop_combat/weapon"),
                    MOD.resolve("src/main/resources/data/slop_combat/slop_combat/weapon")
                }) {
            try (var rows = Files.list(folder)) {
                for (var path : rows.toList()) {
                    var id =
                            JsonParser.parseString(Files.readString(path))
                                    .getAsJsonObject()
                                    .get("items");
                    if (id == null
                            || !id.isJsonPrimitive()
                            || !id.getAsString().startsWith("slop_weapons:")) continue;
                    String name = id.getAsString().split(":")[1];
                    for (int side : new int[] {1, -1}) check(name, side);
                }
            }
        }
    }

    private void check(String name, int side) throws Exception {
        Stance pose;
        if (Waiting.row(name) < 0) {
            Path dir =
                    MOD.resolve("src/main/resources/assets/slop_combat/slop_combat/clip")
                            .resolve(name);
            var file = Files.exists(dir.resolve("stance.clip")) ? "stance.clip" : "main.clip";
            pose = Waiting.opening(Clip.read(Files.readAllBytes(dir.resolve(file))), side);
        } else
            try (var stream =
                    new DataInputStream(
                            Files.newInputStream(MOD.resolve("src/client/resources/guards.bin")))) {
                pose = Waiting.read(stream, Waiting.row(name), side);
            }
        assertNotNull(pose, name);
        var calm = Waiting.sample(pose, side, 0, 0);
        for (int i = 0; i <= 32; i++) {
            var frame = Waiting.sample(pose, side, i / 32f, i * .25);
            var solved = frame.solve(side, false, false);
            assertTrue(
                    solved.main().turn().isFinite() && solved.otherLeg().turn().isFinite(), name);
            if (i <= 16) assertEquals(calm.otherFoot().sole(), frame.otherFoot().sole(), name);
            else
                assertTrue(pose.mainFoot().sole().distance(frame.mainFoot().sole()) < .0001f, name);
        }
    }

    @Test
    void movingGuardIsLimitedToTheTwoCarriedWeapons() throws Exception {
        assertTrue(Waiting.keepsGrip("slop_weapons:glaive"));
        assertTrue(Waiting.keepsGrip("slop_weapons:harpoon"));
        assertFalse(Waiting.keepsGrip("slop_weapons:sword"));
        assertFalse(Waiting.keepsGrip("other:glaive"));
        for (int side : new int[] {1, -1}) {
            var path =
                    MOD.resolve(
                            "src/main/resources/assets/slop_combat/slop_combat/clip/glaive/main.clip");
            var opening = Waiting.opening(Clip.read(Files.readAllBytes(path)), side);
            var guard = Waiting.sample(opening, side, 1, 0);
            var gait = Waiting.sample(opening, side, 0, 1);
            for (float stride : new float[] {0, .05f, .1f, 1}) {
                var moving = guard.mix(gait, 0, stride);
                assertEquals(
                        0,
                        guard.main()
                                .weapon()
                                .difference(moving.main().weapon(), new org.joml.Quaternionf())
                                .angle(),
                        .001);
                assertEquals(0, guard.other().fist().distance(moving.other().fist()), 1e-5);
            }
        }
    }
}
