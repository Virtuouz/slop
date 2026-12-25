package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;

/** What Bula's blade, rings and lanes are drawn with. */
final class WaveShapes {
    private WaveShapes() {}

    /** The way an effect runs along. Worked out once, as the server did, by the same land. */
    private static final Map<AttackEffect, Track[]> TRACKS = new WeakHashMap<>();

    static Track[] tracks(AttackEffect effect, Supplier<Track[]> make) {
        return TRACKS.computeIfAbsent(effect, key -> make.get());
    }

    /**
     * Lays a picture along part of a track, following the land across it too.
     *
     * @param half its width to either side
     * @param shift to the right of the track
     */
    static void strip(
            Paint paint,
            Paint.Brush brush,
            Track track,
            double from,
            double to,
            double half,
            double shift,
            double run,
            int color) {
        int columns = Math.max(1, (int) Math.ceil(half));
        for (double s = from; s < to; s += 1) {
            double next = Math.min(to, s + 1);
            for (int i = 0; i < columns; i++) {
                double left = shift - half + 2 * half * i / columns;
                double right = shift - half + 2 * half * (i + 1) / columns;
                brush.face(
                        beside(paint, track, s, left),
                        beside(paint, track, s, right),
                        beside(paint, track, next, right),
                        beside(paint, track, next, left),
                        left / 4,
                        (s - run) / 4,
                        right / 4,
                        (next - run) / 4,
                        color,
                        color);
            }
        }
    }

    static Vec3 beside(Paint paint, Track track, double along, double right) {
        Vec3 way = way(track);
        return paint.onGround(track.at(along).add(-way.z * right, 0, way.x * right), 0.08);
    }

    static Vec3 way(Track track) {
        return track.end().subtract(track.at(0)).multiply(1, 0, 1).normalize();
    }
}
