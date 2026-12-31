package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class MobCastTest {
    private final MobCast cast = MobCast.load();

    @Test
    void allCuesLoadAndKeepBothHands() {
        var moves = new HashSet<String>();
        for (var scene : cast.takes().entrySet()) {
            Scene.load(scene.getKey());
            for (var track : scene.getValue().tracks()) {
                assertTrue(cast.roles().containsKey(track.actor()));
                for (var cue : track.cues()) {
                    if (!moves.add(cue.move())) continue;
                    var clip = MobCast.clip(cue.move());
                    for (double t = 0; t <= clip.ticks(); t += .25) {
                        var pose = Drawing.joints(clip, t, false);
                        assertTrue(pose.main().end().isFinite());
                        assertTrue(pose.other().end().isFinite());
                        assertTrue(pose.hips().isFinite());
                    }
                }
            }
        }
    }

    @Test
    void seekAcrossFallAndDualAttack() {
        var lead =
                new MobCast.Track(
                        "U",
                        new double[][] {{0, 0, 0, 0, 0}, {30, 0, 0, 0, 0}},
                        List.of(
                                new MobCast.Cue(0, "shamble", 10, true),
                                new MobCast.Cue(20, "fall", 10, false)));
        assertTrue(lead.visible(29));
        assertFalse(lead.visible(30));
        assertEquals("fall", lead.cue(20).move());
        assertEquals("shamble", lead.cue(19).move());
        assertEquals(0, lead.cue(20).phase(20));
        assertEquals(1, lead.cue(20).phase(30));
        var loop = lead.cue(19);
        assertEquals(loop.phase(4), loop.phase(4 + loop.span()));

        var castTracks = cast.takes().get("cast_study").tracks();
        var club = castTracks.get(5);
        var second =
                new MobCast.Track(
                        "U2",
                        new double[][] {{40, -1, 0, 0, 0}, {48, -2, 0, 0, 0}},
                        List.of(new MobCast.Cue(40, "club", 8, false)));
        assertEquals("club", club.cue(41).move());
        assertEquals("club", second.cue(41).move());
        assertEquals(-1.125, second.mark(41).feet().x, 1e-8);
    }
}
