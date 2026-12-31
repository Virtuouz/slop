package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class FootPlantTest {
    private static FigureClip read(String spans) {
        return FigureClip.read(
                """
                {"origin":[7,80,-2],"plants":[%s],"parents":{"spur":"foot_r"},
                 "boxes":[],"colors":{},"tracks":{
                 "hips":[[0,0,-10,0,0,0,0,1],[4,2,-10,1,0,0.707107,0,0.707107]],
                 "spur":[[0,0,3,0,0,0,0,1]]}}
                """
                        .formatted(spans));
    }

    @Test
    void legAndMountedSoleReachTheMarkWhileHipsTurnAndTravel() {
        var clip =
                read(
                        """
                        {"foot":"r","from":1,"to":3,"at":[7,80,-2],"roll":1}
                        """);
        for (float t : new float[] {3, 1, 1.25f, 2, 2.75f}) {
            var pose = clip.pose(t);
            var leg = pose.get("leg_r");
            var ankle = pose.get("foot_r");
            assertEquals(0, leg.point(new Vector3f(0, 9, 0)).distance(ankle.at()), .0001);
            assertTrue(leg.bend().angle() > 0);
            assertEquals(0, clip.space().world(pose.get("spur").at()).distance(7, 80, -2), .0001);
            assertEquals(clip.raw("l", t).boot(), pose.get("foot_l"));
        }
        assertTrue(clip.step("r", .5f).boot().turn().x < 0);
        assertTrue(clip.step("r", 3.5f).boot().turn().x > 0);
    }

    @Test
    void firstSampleIsIndependentOfPlaybackOrderAndOutOfReachIsMeasured() {
        var clip =
                read(
                        """
                        {"foot":"r","from":0,"to":4}
                        """);
        var span = clip.plants().getFirst();
        assertEquals(0, clip.step("r", 0).sole().distance(clip.raw("r", 0).sole()), .001);
        assertTrue(span.slide(clip::step, clip.space(), .25f) > .02);
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        read(
                                """
                                {"foot":"r","from":0,"to":2},{"foot":"r","from":2.5,"to":3,"roll":1}
                                """));
    }

    @Test
    void aBentKneeHoldsItsOriginalSoleWithoutAnExplicitMark() {
        var clip =
                FigureClip.read(
                        """
                        {"origin":[0,80,0],"tracks":{
                        "hips":[[0,0,-10,0,0,0,0,1],[2,1,-10,0,0,0,0,1]],
                        "leg_r":[[0,0,0,0,-0.258819,0,0,0.965926]],
                        "knee_r":[[0,0,0,0,0.5,0,0,0.8660254]],
                        "ankle_r":[[0,0,0,0,-0.258819,0,0,0.965926]]},
                        "plants":[{"foot":"r","from":0,"to":2}],"parents":{},"colors":{},"boxes":[]}
                        """);
        var span = clip.plants().getFirst();
        assertEquals(FootPlant.PIXEL, span.slide(clip::raw, clip.space(), .25f), .0001);
        assertEquals(0, span.slide(clip::step, clip.space(), .25f), .0001);
        assertEquals(0, clip.raw("r", 0).sole().distance(clip.step("r", 2).sole()), .001);
    }

    @Test
    void detectorSplitsFastTravelAndRejectsRaisedFeet() {
        var clip =
                FigureClip.read(
                        """
                        {"origin":[0,80,0],"tracks":{
                        "hips":[[0,0,-12,0,0,0,0,1],[2,1,-12,0,0,0,0,1],
                                [3,9,-12,0,0,0,0,1],[5,9,-12,0,0,0,0,1]],
                        "leg_l":[[0,0,0,0,1,0,0,0]]},"parents":{},"colors":{},"boxes":[]}
                        """);
        assertEquals(
                List.of(new FootPlant("r", 0, 2, null, 0), new FootPlant("r", 3, 5, null, 0)),
                FootPlant.detect(clip::raw, clip.space(), 80, 5, 1, .03f, .08f));
    }
}
