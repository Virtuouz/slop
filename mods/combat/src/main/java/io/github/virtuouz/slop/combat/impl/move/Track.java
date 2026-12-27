package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Where one thing is and how it is turned, over time. Between two keys it moves straight and turns
 * the short way.
 */
public record Track(List<Key> keys) {
    /**
     * Two keys next to each other may not be turned further apart, or the way is anybody's guess.
     */
    private static final double MOST_TURN = Math.toRadians(170);

    /**
     * A place in blocks, x to the left, y up and z forward, and a turn as a quaternion.
     *
     * @param tick when, on the file's own clock
     */
    public record Key(
            float tick, float x, float y, float z, float qx, float qy, float qz, float qw) {
        static final Codec<Key> CODEC =
                Codec.FLOAT
                        .listOf()
                        .comapFlatMap(
                                row -> {
                                    if (row.size() != 8) {
                                        return DataResult.error(() ->
                                                "a key is [tick, x, y, z, qx, qy, qz, qw],"
                                                        + " got "
                                                        + row);
                                    }
                                    return DataResult.success(
                                            new Key(
                                                    row.get(0),
                                                    row.get(1),
                                                    row.get(2),
                                                    row.get(3),
                                                    row.get(4),
                                                    row.get(5),
                                                    row.get(6),
                                                    row.get(7)));
                                },
                                key ->
                                        List.of(
                                                key.tick, key.x, key.y, key.z, key.qx, key.qy,
                                                key.qz, key.qw));

        public Vector3d place() {
            return new Vector3d(x, y, z);
        }

        public Quaterniond turn() {
            return new Quaterniond(qx, qy, qz, qw).normalize();
        }

        private boolean finite() {
            return Float.isFinite(tick + x + y + z + qx + qy + qz + qw);
        }
    }

    /** One moment of a track. */
    public record Pose(Vector3d place, Quaterniond turn) {
        /** Where a point fixed to the thing is, given from its grip with z along the blade. */
        public Vector3d point(Vec3 fixed) {
            return turn.transform(new Vector3d(fixed.x, fixed.y, fixed.z)).add(place);
        }
    }

    public static final int MOST_KEYS = 512;
    public static final float LONGEST = 1200;

    public static final Codec<Track> CODEC =
            Key.CODEC.listOf().xmap(Track::new, Track::keys).validate(Track::checked);

    public static DataResult<Track> checked(Track track) {
        List<Key> keys = track.keys;
        if (keys.size() < 2 || keys.size() > MOST_KEYS) {
            return DataResult.error(
                    () -> "must have 2 to " + MOST_KEYS + " keys, got " + keys.size());
        }
        for (int i = 0; i < keys.size(); i++) {
            Key key = keys.get(i);
            if (!key.finite()) {
                return DataResult.error(() -> "a key holds something that isn't a number");
            }
            double length = new Quaterniond(key.qx, key.qy, key.qz, key.qw).lengthSquared();
            if (Math.abs(length - 1) > 0.01) {
                return DataResult.error(() -> "the turn at tick " + key.tick + " has not length 1");
            }
            if (i == 0) {
                if (key.tick != 0) {
                    return DataResult.error(() -> "must begin at tick 0, not " + key.tick);
                }
                continue;
            }
            Key last = keys.get(i - 1);
            if (key.tick <= last.tick || key.tick > LONGEST) {
                return DataResult.error(() -> "tick " + key.tick + " can't follow " + last.tick);
            }
            if (angle(last, key) > MOST_TURN) {
                return DataResult.error(() ->
                        "turns more than 170 degrees from tick "
                                + last.tick
                                + " to "
                                + key.tick
                                + ": add a key between them");
            }
        }
        return DataResult.success(track);
    }

    public Track {
        keys = List.copyOf(keys);
    }

    public float ticks() {
        return keys.getLast().tick;
    }

    /** The key at or before the tick. */
    public int before(double tick) {
        int low = 0;
        int high = keys.size() - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (keys.get(middle).tick <= tick) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    /** Before the first key and after the last it stays as it is there. */
    public Pose at(double tick) {
        int i = before(tick);
        Key from = keys.get(i);
        if (i + 1 == keys.size() || tick <= from.tick) {
            return new Pose(from.place(), from.turn());
        }
        Key to = keys.get(i + 1);
        double part = (tick - from.tick) / ((double) to.tick - from.tick);
        return new Pose(from.place().lerp(to.place(), part), from.turn().slerp(to.turn(), part));
    }

    /** The angle between two keys, in radians. */
    public static double angle(Key a, Key b) {
        double dot = Math.abs(a.turn().dot(b.turn()));
        return 2 * Math.acos(Math.min(1, dot));
    }
}
