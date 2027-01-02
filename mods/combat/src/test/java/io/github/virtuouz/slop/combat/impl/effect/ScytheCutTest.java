package io.github.virtuouz.slop.combat.impl.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.impl.fx.MarkPlan;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ScytheCutTest {
    @Test
    void sweep() {
        assertEquals(0, ScytheCut.light(.12));
        assertTrue(ScytheCut.light(.35) < ScytheCut.light(.8));
        assertEquals(1, ScytheCut.light(2));
        double quarter = ScytheCut.turn(new Vec3(0, 0, 1), new Vec3(0, 1, 0));
        assertTrue(ScytheCut.visible(3, 2 * quarter));
        assertFalse(ScytheCut.visible(4, 0));
        assertFalse(ScytheCut.visible(1, Math.toRadians(201)));
    }

    @Test
    void swordContactIsSmall() throws Exception {
        try (var in =
                new InputStreamReader(
                        getClass()
                                .getResourceAsStream(
                                        "/assets/slop_combat/slop_core/effect/sword/cut.json"),
                        StandardCharsets.UTF_8)) {
            var file = FxFile.read("sword/cut", JsonParser.parseReader(in));
            MarkPlan mark = (MarkPlan) file.layers().getFirst().plan();
            assertTrue(mark.length().at(n -> 1) <= .5);
        }
    }

    @Test
    void files() throws Exception {
        for (String name : new String[] {"cut", "hit", "pull", "grass", "drag", "chip"}) {
            try (var in =
                    new InputStreamReader(
                            getClass()
                                    .getResourceAsStream(
                                            "/assets/slop_combat/slop_core/effect/scythe/"
                                                    + name
                                                    + ".json"),
                            StandardCharsets.UTF_8)) {
                var file = FxFile.read(name, JsonParser.parseReader(in));
                if (name.equals("cut")) {
                    MarkPlan mark = (MarkPlan) file.layers().getFirst().plan();
                    assertEquals(80, mark.duration().at(n -> 1));
                    assertEquals(.185F, mark.lift());
                    assertEquals(2, mark.bankUntil());
                    assertEquals(.14F, mark.size().at(n -> 0));
                    assertEquals(.285F, mark.size().at(n -> 2));
                }
            }
        }
    }
}
