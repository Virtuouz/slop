package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

class SceneTest {
    private static Scene.Action action(String json) {
        return new Gson().fromJson(json, Scene.Action.class);
    }

    @Test
    void presentationClockSplitsAtBothEndsOfSlowMotion() {
        Scene scene = Scene.load("exchange");
        assertEquals(36, scene.time(54), 1e-9);
        assertEquals(40, scene.time(69), 1e-9);
        assertEquals(42 + 1.0 / 3, scene.time(77), 1e-9);
        assertEquals(8, scene.rate(36));
        assertEquals(20, scene.rate(42));
        for (int i = 1; i < 108; i++) assertTrue(scene.time(i) > scene.time(i - 1));
    }

    @Test
    void cutHoldsPreviousKeyAndShakeCanBeSampledOutOfOrder() {
        Scene scene = Scene.load("exchange");
        assertEquals(scene.view(28), scene.view(28.999));
        assertEquals(-6, scene.view(29).roll());
        var shaken = scene.view(39.2);
        scene.view(8);
        assertEquals(shaken, Scene.load("exchange").view(39.2));
    }

    @Test
    void offsetSpeedPauseAndHoldUseNodeTime() {
        var move =
                action(
                                """
                                {"op":"move","offset":1.25,"speed":2,"clock":[[2,4],[5,4]]}
                                """)
                        .timing(10);
        assertEquals(1.25, move.file(0));
        assertEquals(4, move.file(3.5));
        assertEquals(6, move.file(6));
        assertEquals(8, move.length());
        var hold =
                action(
                                """
                                {"op":"hold","offset":3,"duration":7}
                                """)
                        .timing(8);
        assertEquals(3, hold.file(5));
        assertEquals(7, hold.length());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        action(
                                        """
                                        {"op":"move","offset":3,"clock":[[2,1]]}
                                        """)
                                .timing(8));
    }

    @Test
    void jumpHasAnApexAndKeepsTravelAfterLanding() {
        var jump =
                action(
                        """
                        {"t":3,"op":"jump","by":[2,0,0],"height":1.5,"duration":8}
                        """);
        assertEquals(0, jump.travel(1).length());
        assertEquals(1.5, jump.travel(7).y);
        assertEquals(1, jump.travel(7).x);
        assertEquals(0, jump.travel(12).y);
        assertEquals(2, jump.travel(12).x);
    }
}
