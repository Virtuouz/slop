package io.github.virtuouz.slop.combat.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.client.camera.MoveCamera.View;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class MoveCameraTest {
    @Test
    void bigMovesFrameBothViewsWithoutChangingPerspective() {
        var view = MoveCamera.view(null, true);
        var own = MoveCamera.sample(view, true, 6, 10, List.of());
        assertFalse(own.detached());
        assertEquals(105, own.fov(70));
        var rear = MoveCamera.sample(view, false, 6, 10, List.of());
        assertTrue(rear.rise() > 0);
        assertTrue(rear.back() > 0);
        assertEquals(70, rear.fov(70));
    }

    @Test
    void leaveUnmarkedMovesAndPlayerChoicesAlone() {
        assertEquals(View.OFF, MoveCamera.view(null, false));
        for (View choice : View.values()) {
            assertEquals(choice, MoveCamera.view(choice, true));
            assertEquals(choice, MoveCamera.view(choice, false));
        }
        assertEquals(MoveCamera.NONE, MoveCamera.sample(View.OFF, false, 6, 10, List.of()));
    }

    @Test
    void onlyShoulderLeavesFirstPersonAndOnlyDuringTheNode() {
        assertEquals(MoveCamera.NONE, MoveCamera.sample(View.REAR, true, 8, 10, List.of()));
        assertEquals(MoveCamera.NONE, MoveCamera.sample(View.SHOULDER, true, -1, 10, List.of()));
        assertTrue(MoveCamera.sample(View.SHOULDER, true, 0, 10, List.of()).detached());
        assertEquals(MoveCamera.NONE, MoveCamera.sample(View.SHOULDER, true, 10, 0, List.of()));
    }

    @Test
    void wideEasesBothProjectionsAndNeverNarrowsTheView() {
        var middle = MoveCamera.sample(View.WIDE, true, 6, 6, List.of());
        assertFalse(middle.detached());
        assertEquals(105, middle.fov(70));
        assertEquals(110, middle.fov(110));
        assertEquals(87.5, MoveCamera.sample(View.WIDE, true, 2.5, 10, List.of()).fov(70));
        assertEquals(95, MoveCamera.sample(View.WIDE, true, 9, 3, List.of()).fov(85));
        assertEquals(70, MoveCamera.sample(View.WIDE, false, 6, 6, List.of()).fov(70));
    }

    @Test
    void anticipateThePeakAndTheFullTripBeforeLanding() {
        var small = MoveCamera.sample(View.REAR, false, 5, 20, List.of());
        var high =
                MoveCamera.sample(
                        View.REAR,
                        false,
                        5,
                        20,
                        List.of(
                                new Graph.Place(12, new Vec3(0, 10, 0)),
                                new Graph.Place(18, Vec3.ZERO)));
        var far =
                MoveCamera.sample(
                        View.REAR, false, 5, 20, List.of(new Graph.Place(18, new Vec3(20, 0, 0))));
        var lifted =
                MoveCamera.sample(
                        View.WIDE,
                        false,
                        5,
                        20,
                        List.of(new Graph.Place(18, Vec3.ZERO)),
                        List.of(new Graph.Height(12, 10)));
        assertEquals(high, lifted);
        assertTrue(high.rise() > small.rise());
        assertTrue(high.back() > small.back());
        assertTrue(far.back() > small.back());
    }
}
