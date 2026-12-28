package io.github.virtuouz.slop.bosses.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LookTest {
    private final Look staged =
            Look.of("somebody")
                    .stages(
                            Look.StageBones.from("growth_1_", 1),
                            Look.StageBones.from("growth_2_", 2),
                            Look.StageBones.until("clean_hair_", 1))
                    .gaits(List.of(2.0, 3.0), List.of());

    @Test
    void showsTheBonesOfTheStageAndThoseBelow() {
        assertTrue(staged.hides("growth_1_arm", 0));
        assertFalse(staged.hides("growth_1_arm", 2));
        assertTrue(staged.hides("growth_2_arm", 1));
        assertFalse(staged.hides("growth_2_arm", 2));
        assertFalse(staged.hides("clean_hair_3", 1));
        assertTrue(staged.hides("clean_hair_3", 2));
        assertFalse(staged.hides("head", 0));
    }

    @Test
    void showsBothStagesWhileItChanges() {
        assertFalse(staged.hides("growth_2_arm", staged.shownStages(1, "change_1_2", false)));
        assertFalse(staged.hides("clean_hair_3", staged.shownStages(2, "change_1_2", false)));
        assertTrue(staged.hides("growth_2_arm", staged.shownStages(1, "dash", false)));
    }

    /** Or the arm it is about to grow is there for a moment, before it grows. */
    @Test
    void showsOnlyTheOldStageUntilTheChangeBegins() {
        assertTrue(staged.hides("growth_2_arm", staged.stagesBefore(2, "change_1_2")));
        assertFalse(staged.hides("clean_hair_3", staged.stagesBefore(2, "change_1_2")));
        assertFalse(staged.hides("growth_2_arm", staged.stagesBefore(2, "dash")));
    }

    @Test
    void showsTheStagesGivenForItsDeath() {
        Look dying = staged.dying(2, 0);
        int[] shown = dying.shownStages(2, "", true);
        assertFalse(dying.hides("growth_2_arm", shown));
        assertFalse(dying.hides("clean_hair_1", shown));
        assertTrue(staged.hides("clean_hair_1", staged.shownStages(2, "", true)));
    }

    @Test
    void looksForTheAnimationOfTheStageFirst() {
        assertEquals(List.of("walk_1", "walk_0", "walk"), Look.animationNames("walk", 1));
    }

    @Test
    void usesTheLastSpeedForLaterStages() {
        assertEquals(3, Look.speed(staged.walkSpeeds(), 5));
        assertEquals(0, Look.speed(staged.runSpeeds(), 1));
    }

    @Test
    void drawsTheOverlayBonesOnlyInTheSecondPass() {
        Look mirror = Look.viewerSkin("mirror");
        assertTrue(mirror.draws("head", false));
        assertFalse(mirror.draws("head", true));
        assertFalse(mirror.draws("over_eyes", false));
        assertTrue(mirror.draws("over_eyes", true));
        assertTrue(staged.draws("over_eyes", false));
    }

    @Test
    void takesTheSlimModelForSlimViewers() {
        assertEquals("mirror_slim", Look.viewerSkin("mirror").model(true));
        assertEquals("mirror", Look.viewerSkin("mirror").model(false));
        assertEquals("somebody", staged.model(true));
    }
}
