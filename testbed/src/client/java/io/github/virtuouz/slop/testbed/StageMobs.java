package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;

/** Own the baked parts for one take. No client or server entities enter the world. */
final class StageMobs {
    private static final MobCast CAST = MobCast.load();
    private final Map<MobCast.Track, MobActors> actors = new HashMap<>();
    private final Map<String, Clip> clips = new HashMap<>();
    private final MobCast.Take take;

    StageMobs(Minecraft game, String scene) {
        take = CAST.takes().get(scene);
        if (take == null) return;
        for (var track : take.tracks()) {
            var role = Objects.requireNonNull(CAST.roles().get(track.actor()), track.actor());
            actors.put(track, new MobActors(game, role));
            for (var cue : track.cues()) clips.computeIfAbsent(cue.move(), MobCast::clip);
        }
    }

    void draw(WorldRenderContext context, int index) {
        if (take == null || context.consumers() == null) return;
        int f = take.first() + index;
        for (var track : take.tracks()) {
            if (!track.visible(f)) continue;
            var cue = track.cue(f);
            var clip = clips.get(cue.move());
            double phase = cue.phase(f);
            var pose = Drawing.joints(clip, phase * clip.ticks(), false);
            // Carry the outgoing stance into the first three exposures, even on a seek.
            int age = f - cue.frame();
            if (age < 3 && cue != track.cues().getFirst()) {
                var old = track.cue(cue.frame() - 1);
                var previous = clips.get(old.move());
                var from =
                        Drawing.joints(previous, old.phase(cue.frame()) * previous.ticks(), false);
                pose = pose.shifted(from, Drawing.joints(clip, 0, false), 1 - age / 3f);
            }
            var mark = track.mark(f);
            if (cue.move().equals("aim"))
                pose = MobCast.archer(pose, (float) Math.min(1, phase * 1.6));
            if (cue.move().equals("release"))
                pose = MobCast.archer(pose, Math.max(0, 1 - age / 4f));
            double fall = cue.move().equals("fall") ? phase : 0;
            actors.get(track)
                    .show(
                            context,
                            pose,
                            mark.feet(),
                            mark.yaw(),
                            fall,
                            cue.move().equals("release") ? f - cue.frame() : -1);
        }
    }
}
