package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.Track;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A drawn movement in our own small format: {@code assets/<pack>/slop_combat/clip/<id>.clip}. It
 * has no blades: where they are says the {@link io.github.virtuouz.slop.combat.impl.move.BladePath}
 * of the same ID, and nothing else.
 *
 * <p>A body's joints are turned as the model stands: each by itself in the body's space, x to the
 * left, y up, z forward, except wrists (local to the forearm), elbows and knees, which bend about x
 * from the part above them. Hips also have a place, in units of 16 of the model's pixels above the
 * ground.
 *
 * <p>An optional waist turns in body space between the chest and hips. Without it the body keeps
 * the original bend and twist below the chest.
 *
 * <p>The own view has a stage of its own. Its hands' places are the middles of the closed fists in
 * blocks from the eye, turned as in a blade path, and an elbow's place is where it points.
 *
 * @param body the joints seen from outside
 * @param own those of the own view, or none, for the usual one
 */
public record Clip(
        Map<String, Track> body, Map<String, Track> own, TorsoTurns turns, JointTake take) {
    public Clip(Map<String, Track> body, Map<String, Track> own) {
        this(body, own, null, null);
    }

    public static final List<String> BODY =
            List.of(
                    "hips", "chest", "head", "arm_r", "elbow_r", "leg_r", "knee_r", "arm_l",
                    "elbow_l", "leg_l", "knee_l");
    static final List<String> OPTIONAL_BODY = List.of("waist", "wrist_r", "wrist_l");
    public static final List<String> OWN = List.of("hand_r", "elbow_r", "hand_l", "elbow_l");

    private static final int MAGIC = 0x534C4350;
    private static final int VERSION = 2;
    private static final float TURN = 32767;
    private static final float PLACE = 1024;

    public Clip {
        body = Map.copyOf(body);
        own = Map.copyOf(own);
        check(body, BODY, OPTIONAL_BODY, "body");
        turns = TorsoTurns.read(body);
        if (!own.isEmpty()) {
            check(own, OWN, List.of(), "own");
        }
    }

    private static void check(
            Map<String, Track> tracks, List<String> joints, List<String> optional, String view) {
        for (String joint : joints) {
            if (!tracks.containsKey(joint)) {
                throw new IllegalArgumentException(view + ": " + joint + " is missing");
            }
        }
        if (tracks.keySet().stream()
                .anyMatch(name -> !joints.contains(name) && !optional.contains(name))) {
            throw new IllegalArgumentException(
                    view + ": may only have " + joints + " and " + optional);
        }
    }

    public float ticks() {
        return body.get("hips").ticks();
    }

    public byte[] write() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream to = new DataOutputStream(bytes)) {
            to.writeInt(MAGIC);
            to.writeByte(take == null ? 1 : take.paired() ? 3 : VERSION);
            write(to, body);
            write(to, own);
            if (take != null) take.write(to);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return bytes.toByteArray();
    }

    private static void write(DataOutputStream to, Map<String, Track> tracks) throws IOException {
        to.writeByte(tracks.size());
        // Sorted, so that the same clip is always the same file.
        for (var entry : new TreeMap<>(tracks).entrySet()) {
            List<Track.Key> keys = entry.getValue().keys();
            to.writeUTF(entry.getKey());
            if (keys.size() > 65535) {
                throw new IllegalArgumentException(
                        entry.getKey() + " exceeds the unsigned short key count");
            }
            to.writeShort(keys.size());
            for (Track.Key key : keys) {
                to.writeFloat(key.tick());
                for (float v : new float[] {key.x(), key.y(), key.z()}) {
                    int packed = Math.round(v * PLACE);
                    if (packed != (short) packed) {
                        throw new IllegalArgumentException(
                                entry.getKey() + " is further than 31 blocks away");
                    }
                    to.writeShort(packed);
                }
                for (float v : new float[] {key.qx(), key.qy(), key.qz(), key.qw()}) {
                    to.writeShort(Math.round(v * TURN));
                }
            }
        }
    }

    /**
     * @throws IllegalArgumentException if it isn't such a file, with the reason
     */
    public static Clip read(byte[] bytes) {
        try (DataInputStream from = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (from.readInt() != MAGIC) {
                throw new IllegalArgumentException("not a clip");
            }
            int version = from.readUnsignedByte();
            if (version != 1 && version != VERSION && version != 3) {
                throw new IllegalArgumentException(
                        "version " + version + ", this game reads 1 through 3");
            }
            var body = readTracks(from);
            var own = readTracks(from);
            Clip clip =
                    new Clip(
                            body,
                            own,
                            null,
                            version == 1
                                    ? null
                                    : JointTake.read(
                                            from,
                                            body.get("hips").ticks(),
                                            true,
                                            version == 3 ? 20 : 19));
            if (from.read() >= 0) {
                throw new IllegalArgumentException("goes on after its end");
            }
            return clip;
        } catch (IOException e) {
            throw new IllegalArgumentException("cut off", e);
        }
    }

    private static Map<String, Track> readTracks(DataInputStream from) throws IOException {
        Map<String, Track> tracks = new TreeMap<>();
        int count = from.readUnsignedByte();
        for (int i = 0; i < count; i++) {
            String name = from.readUTF();
            int size = from.readUnsignedShort();
            List<Track.Key> keys = new ArrayList<>();
            for (int k = 0; k < size; k++) {
                keys.add(
                        new Track.Key(
                                from.readFloat(),
                                from.readShort() / PLACE,
                                from.readShort() / PLACE,
                                from.readShort() / PLACE,
                                from.readShort() / TURN,
                                from.readShort() / TURN,
                                from.readShort() / TURN,
                                from.readShort() / TURN));
            }
            tracks.put(name, checked(name, new Track(keys)));
        }
        return tracks;
    }

    private static Track checked(String name, Track track) {
        return Track.checked(track)
                .getOrThrow(why -> new IllegalArgumentException(name + ": " + why));
    }
}
