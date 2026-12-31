package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import java.util.HashSet;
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
        var tracks = cast.takes().get("w09").tracks();
        var lead = tracks.getFirst();
        assertTrue(lead.visible(783));
        assertFalse(lead.visible(784));
        assertEquals("fall", lead.cue(756).move());
        assertEquals("shamble", lead.cue(755).move());
        assertEquals("club", tracks.get(2).cue(829).move());
        assertEquals("club", tracks.get(3).cue(829).move());
        assertEquals(-1.505 - .285 / 8, tracks.get(2).mark(822).feet().x, 1e-8);
        assertEquals(0, lead.cue(756).phase(756));
        assertEquals(1, lead.cue(756).phase(784));
        var loop = lead.cue(755);
        assertEquals(loop.phase(740), loop.phase(740 + loop.span()));
    }
}
