package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CounterOrbitTest {
    @Test
    void plateCrossesWhileTheDeparturePoseStaysBehind() {
        var scene = Scene.load("s15");
        var echo =
                scene.figures().stream()
                        .filter(d -> d.name().equals("echo"))
                        .findFirst()
                        .orElseThrow();
        float slip = (float) scene.time(1381 - 1338);
        float brake = (float) scene.time(1397 - 1338);
        assertEquals(slip, (float) echo.from());
        var frozen = echo.clip().pose(slip);
        var end = echo.clip().pose(brake);
        var player = scene.figures().getFirst().clip().pose(slip);
        frozen.forEach((joint, limb) -> {
            assertEquals(limb.at(), end.get(joint).at());
            assertEquals(limb.turn(), end.get(joint).turn());
            assertEquals(limb.at(), player.get(joint).at());
        });
        assertTrue(plate(scene.view(slip)) > 0);
        assertTrue(plate(scene.view(brake)) < 0);
    }

    private static double plate(Scene.View view) {
        var right = view.at().subtract(view.eye()).cross(new Vec3(0, 1, 0));
        return new Vec3(.5, 80, .5).subtract(view.eye()).dot(right);
    }
}
