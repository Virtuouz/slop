package io.github.virtuouz.slop.combat.impl.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.impl.fx.MarkPlan;
import io.github.virtuouz.slop.core.impl.fx.RoundPlan;
import io.github.virtuouz.slop.core.impl.fx.RubblePlan;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HammerContactTest {
    @Test
    void downwardSpeedAndWeight() {
        assertEquals(0, HammerContact.grade(new Vec3(.08, 0, 0), 2));
        assertEquals(1, HammerContact.grade(new Vec3(2, -.08, 0), 2));
        assertEquals(1, HammerContact.grade(new Vec3(0, 2, 0), 2));
        assertEquals(2, HammerContact.grade(new Vec3(.4, -.5, 0), 1));
        assertEquals(3, HammerContact.grade(new Vec3(.4, -.5, 0), 2));
        assertEquals(3, HammerContact.grade(new Vec3(0, -.8, 0), 1));
    }

    @Test
    void bothDrumsAndSide() {
        Vec3 end = new Vec3(0, .5576, 0);
        assertEquals(-.74347, HammerContact.sole(end, end.scale(-1)).y, .001);
        assertEquals(-.74347, HammerContact.sole(end.scale(-1), end).y, .001);
        assertEquals(-.31863, HammerContact.sole(Vec3.ZERO, new Vec3(1.1152, 0, 0)).y, .001);
    }

    @Test
    void files() throws Exception {
        for (String file :
                new String[] {
                    "air", "stake", "scratch", "stone", "blow", "slam", "hit", "wake", "water",
                    "furrow", "banks"
                }) {
            try (var reader =
                    new InputStreamReader(
                            getClass()
                                    .getResourceAsStream(
                                            "/assets/slop_combat/slop_core/effect/hammer/"
                                                    + file
                                                    + ".json"),
                            StandardCharsets.UTF_8)) {
                var effect = FxFile.read(file, JsonParser.parseReader(reader));
                assertTrue(effect.life().hold() > 0);
                if (file.equals("slam")) {
                    var waves =
                            effect.layers().stream()
                                    .map(layer -> layer.plan())
                                    .filter(RoundPlan.class::isInstance)
                                    .map(RoundPlan.class::cast)
                                    .filter(round -> round.speed() > 0)
                                    .toList();
                    assertEquals(1, waves.size());
                    var wave = waves.getFirst();
                    assertEquals(1, wave.ragged());
                    assertEquals(6, wave.radius().at(n -> 3) / wave.speed());
                    assertEquals(3, wave.radius().at(n -> 4));
                }
                for (var layer : effect.layers()) {
                    if (layer.plan() instanceof MarkPlan mark) {
                        assertNotEquals("water", file);
                        if (file.equals("blow")) assertEquals(1.5F, mark.length().at(n -> 2));
                        if (file.equals("slam")) assertEquals(3, mark.length().at(n -> 2));
                        assertEquals(
                                (file.equals("slam") || file.equals("furrow"))
                                        ? 160
                                        : (file.equals("blow") || file.equals("stake")) ? 120 : 60,
                                mark.duration().at(n -> 1));
                        if (file.equals("slam")) {
                            assertEquals(1, mark.glow().at(n -> 0));
                            assertEquals(0, mark.glow().at(n -> 10));
                        }
                    }
                    if (layer.plan() instanceof RubblePlan rubble) {
                        assertTrue(file.equals("slam") || file.equals("banks"));
                        if (file.equals("slam")) {
                            assertEquals(0, rubble.rise(5, 2.6));
                            assertTrue(rubble.rise(9, 1) > .85);
                            assertTrue(rubble.rise(14, 1) < .5);
                            assertTrue(
                                    rubble.lift().at(n -> n.equals("heave") ? 1.3F : 1)
                                            > rubble.lift().at(n -> 1));
                        }
                        assertEquals(0, rubble.rise(0, 1));
                        assertTrue(rubble.rise(4, 1) > .5);
                        assertEquals(0, rubble.rise(40, 1));
                    }
                }
            }
        }
    }
}
