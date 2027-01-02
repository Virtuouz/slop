package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.Map;

/**
 * The one truth about where blades are: {@code data/<pack>/slop_combat/path/<id>.json}, written by
 * the clip compiler. The server sweeps it, the picture draws the weapon along it and the trail
 * follows it. A key's place is the middle of the fist, in blocks from the feet, with x to the left,
 * y up and z forward, for a right-handed player who looks straight ahead. Its turn takes +z to
 * where the blade points and the y axis to where its edge faces.
 *
 * @param tracks {@code main} and {@code off} for the two hands, any other name for a thing of its
 *     own
 */
public record BladePath(Map<String, Track> tracks) {
    public static final Codec<BladePath> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<BladePath>mapCodec(path ->
                                    path.group(
                                                    DataCodecs.named(
                                                                    "tracks",
                                                                    Codec.unboundedMap(
                                                                            Codecs.NAME,
                                                                            Track.CODEC))
                                                            .fieldOf("tracks")
                                                            .forGetter(BladePath::tracks))
                                            .apply(path, BladePath::new)))
                    .codec()
                    .validate(BladePath::checked);

    public static DataResult<BladePath> checked(BladePath path) {
        if (path.tracks.isEmpty() || path.tracks.size() > 16) {
            return DataResult.error(() -> "tracks: must be 1 to 16, got " + path.tracks.size());
        }
        float ticks = path.ticks();
        for (var track : path.tracks.entrySet()) {
            if (track.getValue().ticks() != ticks) {
                return DataResult.error(() ->
                        "tracks: "
                                + track.getKey()
                                + " ends at "
                                + track.getValue().ticks()
                                + ", another at "
                                + ticks);
            }
        }
        return DataResult.success(path);
    }

    public BladePath {
        tracks = Map.copyOf(tracks);
    }

    public float ticks() {
        return tracks.values().iterator().next().ticks();
    }
}
