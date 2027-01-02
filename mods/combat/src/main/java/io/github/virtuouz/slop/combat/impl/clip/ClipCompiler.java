package io.github.virtuouz.slop.combat.impl.clip;

import static io.github.virtuouz.slop.combat.impl.clip.Gltf.require;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Turns a drawn glTF into what the game reads: the {@link Clip} for the picture and the {@link
 * BladePath} that server, picture and trail share. {@code ./gradlew :mods:combat:compileClips} runs
 * it over mods/combat/art/clips.
 */
public final class ClipCompiler {
    /** Nodes with this in front are tracks of their own: a thrown weapon, a claw, a tail. */
    private static final String FREE = "track_";

    // Keys that the ones around them already say, up to this much, are left out.
    private static final double PLACE = 1.0 / 1024;
    private static final double TURN = Math.toRadians(0.1);

    /**
     * @param clip empty if the file draws no player, only tracks of its own
     */
    public record Compiled(Optional<Clip> clip, BladePath path, Optional<Support> support) {}

    private ClipCompiler() {}

    /**
     * @throws IllegalArgumentException with the reason if the file can't be used
     */
    public static Compiled compile(byte[] gltf) {
        Map<String, List<Track.Key>> body = null;
        Map<String, List<Track.Key>> own = Map.of();
        for (Gltf.Animation animation : Gltf.read(gltf)) {
            if (animation.name().equals("own")) {
                own = animation.nodes();
            } else {
                require(body == null, "expected one animation, and one called own at most");
                body = animation.nodes();
            }
        }
        require(body != null, "there is only the own view");
        Map<String, Track> joints = new TreeMap<>();
        Map<String, Track> blades = new TreeMap<>();
        boolean player = body.containsKey("hips");
        for (var node : body.entrySet()) {
            String name = node.getKey();
            if (name.startsWith(FREE)) {
                blades.put(name.substring(FREE.length()), track(name, node.getValue()));
            } else if (!name.startsWith("blade_")) {
                require(
                        player && (Clip.BODY.contains(name) || Clip.OPTIONAL_BODY.contains(name)),
                        "unexpected node " + name);
                joints.put(name, track(name, node.getValue()));
            }
        }
        for (String side : List.of("_r", "_l")) {
            if (body.containsKey("blade" + side)) {
                require(player, "blade" + side + " needs a body to hold it");
                blades.put(side.equals("_r") ? "main" : "off", blade(body, side));
            }
        }
        require(!blades.isEmpty(), "has no blade_r, blade_l or " + FREE + "...");
        Map<String, Track> stage = new TreeMap<>();
        own.forEach((name, keys) -> stage.put(name, track("own: " + name, keys)));
        BladePath path =
                BladePath.checked(new BladePath(blades)).getOrThrow(IllegalArgumentException::new);
        require(player || stage.isEmpty(), "an own view needs a body too");
        Optional<Clip> clip = player ? Optional.of(new Clip(joints, stage)) : Optional.empty();
        clip.ifPresent(drawn -> {
            for (Map<String, Track> view : List.of(drawn.body(), drawn.own())) {
                view.forEach((name, track) ->
                        require(
                                track.ticks() == path.ticks(),
                                name + " must end when the blades do"));
            }
        });
        var extras =
                JsonParser.parseString(new String(gltf, StandardCharsets.UTF_8))
                        .getAsJsonObject()
                        .get("extras");
        if (extras == null
                || !extras.isJsonObject()
                || !extras.getAsJsonObject().has("slop_support")) {
            return new Compiled(clip, path, Optional.empty());
        }
        var art =
                Support.ART
                        .parse(JsonOps.INSTANCE, extras.getAsJsonObject().get("slop_support"))
                        .getOrThrow(why -> new IllegalArgumentException("slop_support: " + why));
        Clip packed =
                Clip.read(
                        clip.orElseThrow(() ->
                                        new IllegalArgumentException("support needs a player"))
                                .write());
        Support support = SupportBake.bake(art, packed, path);
        var dense = extras.getAsJsonObject().get("slop_joints");
        if (dense != null)
            clip =
                    clip.map(c ->
                            new Clip(
                                    c.body(),
                                    c.own(),
                                    null,
                                    JointTake.source(dense.getAsString(), c.ticks())));
        if (!extras.getAsJsonObject().has("slop_hurt")
                || !extras.getAsJsonObject().get("slop_hurt").getAsBoolean()) {
            return new Compiled(clip, path, Optional.of(support));
        }
        addBody(blades, packed, support);
        return new Compiled(
                clip,
                BladePath.checked(new BladePath(blades)).getOrThrow(IllegalArgumentException::new),
                Optional.of(support));
    }

    /** Use the packed rig and the same hip correction as the renderer. */
    private static void addBody(Map<String, Track> paths, Clip clip, Support support) {
        Map<String, List<Track.Key>> parts = new TreeMap<>();
        for (var key : support.pelvis().keys()) {
            float t = key.tick();
            var pose = Drawing.joints(clip, t, false);
            var shift = Drawing.place(support, clip, t, false);
            var trunk = new Limb(pose.neck(), pose.chest(), pose.waist());
            center(parts, "hurt_pelvis", t, pose.hips(), shift);
            center(parts, "hurt_chest", t, trunk.point(new Vector3f(0, 4, 0)), shift);
            center(
                    parts,
                    "hurt_head",
                    t,
                    pose.head().transform(new Vector3f(0, -4, 0)).add(pose.neck()),
                    shift);
        }
        parts.forEach((name, keys) -> {
            require(!paths.containsKey(name), "duplicate hurt track " + name);
            paths.put(name, track(name, keys));
        });
    }

    private static void center(
            Map<String, List<Track.Key>> parts,
            String name,
            float t,
            Vector3f point,
            Vector3f shift) {
        var p = new Vector3f(point).add(shift);
        float pixel = (float) Support.PIXEL;
        parts.computeIfAbsent(name, ignored -> new ArrayList<>())
                .add(new Track.Key(t, p.x * pixel, (24 - p.y) * pixel, -p.z * pixel, 0, 0, 0, 1));
    }

    private static Track blade(Map<String, List<Track.Key>> body, String side) {
        List<Track.Key> blade = body.get("blade" + side);
        List<List<Track.Key>> bones = new ArrayList<>();
        for (String name : List.of("hips", "chest", "arm" + side, "elbow" + side, "waist")) {
            if (name.equals("waist") && !body.containsKey(name)) continue;
            require(body.containsKey(name), name + " is missing");
            List<Track.Key> bone = body.get(name);
            require(
                    bone.size() == blade.size(),
                    name + " needs a key wherever blade" + side + " has one");
            bones.add(bone);
        }
        var waist = body.get("waist");
        var slide = side.equals("_r") ? body.get("track_main_grip") : null;
        if (slide != null) {
            require(slide.size() == blade.size(), "main grip needs a key per blade key");
            bones.add(slide);
        }
        List<Track.Key> keys = new ArrayList<>();
        for (int i = 0; i < blade.size(); i++) {
            Track.Key key = blade.get(i);
            for (List<Track.Key> bone : bones) {
                require(
                        bone.get(i).tick() == key.tick(),
                        "blade" + side + " needs its keys when the body has them");
            }
            Vector3d fist =
                    Rig.fist(
                            bones.get(0).get(i).place(),
                            bones.get(0).get(i).turn(),
                            bones.get(1).get(i).turn(),
                            bones.get(2).get(i).turn(),
                            bones.get(3).get(i).turn(),
                            side.equals("_r") ? -1 : 1,
                            waist == null ? null : waist.get(i).turn(),
                            null,
                            key.tick());
            // Drawn blades point along -z, as Blender's arrows do. A path's point along +z.
            Quaterniond turn = key.turn().rotateY(Math.PI);
            // Sweep from the painted grip even as the fist slides toward the head.
            if (slide != null) {
                fist.sub(turn.transform(new Vector3d(0, 0, slide.get(i).place().z)));
            }
            keys.add(
                    new Track.Key(
                            key.tick(),
                            (float) fist.x,
                            (float) fist.y,
                            (float) fist.z,
                            (float) turn.x,
                            (float) turn.y,
                            (float) turn.z,
                            (float) turn.w));
        }
        return track("blade" + side, keys);
    }

    private static Track track(String name, List<Track.Key> keys) {
        List<Track.Key> left = new ArrayList<>();
        int from = 0;
        left.add(rounded(keys.getFirst()));
        while (from < keys.size() - 1) {
            int to = from + 1;
            while (to + 1 < keys.size() && straight(keys, from, to + 1)) {
                to++;
            }
            left.add(rounded(keys.get(to)));
            from = to;
        }
        return Track.checked(new Track(left))
                .getOrThrow(why -> new IllegalArgumentException(name + ": " + why));
    }

    /** Whether the keys in between lie on the way from one to the other. */
    private static boolean straight(List<Track.Key> keys, int from, int to) {
        // Far apart, the short way round may be another one.
        if (Track.angle(keys.get(from), keys.get(to)) > Math.PI / 2) {
            return false;
        }
        Track way = new Track(List.of(keys.get(from), keys.get(to)));
        for (int i = from + 1; i < to; i++) {
            Track.Key key = keys.get(i);
            Track.Pose pose = way.at(key.tick());
            if (pose.place().distance(key.place()) > PLACE
                    || 2 * Math.acos(Math.min(1, Math.abs(pose.turn().dot(key.turn())))) > TURN) {
                return false;
            }
        }
        return true;
    }

    // Hundred thousandths are more than enough, and keep the files short and the same everywhere.
    private static Track.Key rounded(Track.Key key) {
        return new Track.Key(
                round(key.tick()),
                round(key.x()),
                round(key.y()),
                round(key.z()),
                round(key.qx()),
                round(key.qy()),
                round(key.qz()),
                round(key.qw()));
    }

    private static float round(float value) {
        // Adding 0 makes -0 a plain 0.
        return Math.round(value * 1.0E5) / 1.0E5F + 0F;
    }

    /** The path as a file: a line for each key. */
    public static String json(BladePath path) {
        StringBuilder text = new StringBuilder("{\n  \"tracks\": {");
        String between = "\n";
        for (var track : new TreeMap<>(path.tracks()).entrySet()) {
            text.append(between).append("    \"").append(track.getKey()).append("\": [");
            String comma = "\n";
            for (Track.Key key : track.getValue().keys()) {
                text.append(comma)
                        .append("      [")
                        .append(
                                String.join(
                                        ", ",
                                        Stream.of(
                                                        key.tick(),
                                                        key.x(),
                                                        key.y(),
                                                        key.z(),
                                                        key.qx(),
                                                        key.qy(),
                                                        key.qz(),
                                                        key.qw())
                                                .map(ClipCompiler::number)
                                                .toList()))
                        .append("]");
                comma = ",\n";
            }
            text.append("\n    ]");
            between = ",\n";
        }
        return text.append("\n  }\n}\n").toString();
    }

    public static String json(Support support) {
        return Support.CODEC
                        .encodeStart(JsonOps.INSTANCE, support)
                        .getOrThrow(IllegalArgumentException::new)
                + "\n";
    }

    private static String number(float value) {
        return value == Math.rint(value)
                ? Integer.toString((int) value)
                : String.format(Locale.ROOT, "%.5f", value).replaceAll("0+$", "");
    }

    /**
     * Compiles every {@code <pack>/<id>.gltf} below a folder.
     *
     * @param args the folder and the resources to write to
     */
    public static void main(String[] args) throws IOException {
        for (var file : files(Path.of(args[0]), Path.of(args[1])).entrySet()) {
            Files.createDirectories(file.getKey().getParent());
            Files.write(file.getKey(), file.getValue());
            System.out.println("Wrote " + file.getKey());
        }
    }

    /** What the drawings below a folder compile to, by the file to write. */
    public static Map<Path, byte[]> files(Path drawings, Path resources) throws IOException {
        Map<Path, byte[]> files = new TreeMap<>();
        List<Path> found;
        try (Stream<Path> all = Files.walk(drawings)) {
            found = all.filter(path -> path.toString().endsWith(".gltf")).sorted().toList();
        }
        for (Path file : found) {
            Path inside = drawings.relativize(file);
            require(inside.getNameCount() > 1, file + ": must be in a folder named like its pack");
            String pack = inside.getName(0).toString();
            String id =
                    inside.subpath(1, inside.getNameCount())
                            .toString()
                            .replace('\\', '/')
                            .replaceAll("\\.gltf$", "");
            Compiled compiled;
            try {
                compiled = compile(Files.readAllBytes(file));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(file + ": " + e.getMessage(), e);
            }
            files.put(
                    resources.resolve("data/" + pack + "/slop_combat/path/" + id + ".json"),
                    json(compiled.path()).getBytes(StandardCharsets.UTF_8));
            compiled.support()
                    .ifPresent(support ->
                            files.put(
                                    resources.resolve(
                                            "data/"
                                                    + pack
                                                    + "/slop_combat/support/"
                                                    + id
                                                    + ".json"),
                                    json(support).getBytes(StandardCharsets.UTF_8)));
            compiled.clip()
                    .ifPresent(clip ->
                            files.put(
                                    resources.resolve(
                                            "assets/" + pack + "/slop_combat/clip/" + id + ".clip"),
                                    clip.write()));
        }
        return files;
    }
}
