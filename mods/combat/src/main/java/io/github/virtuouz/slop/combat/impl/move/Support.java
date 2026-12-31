package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/** The room movement and the player relative to it. All distances are in blocks. */
public record Support(Art art, Track pelvis, Map<String, Track> feet) {
    public static final double PIXEL = .9375 / 16;
    private static final Set<String> POINTS =
            Set.of("left_heel", "left_toe", "right_heel", "right_toe");

    // Dense tracks may outlast the 512 keys of a reduced blade path.
    private static final Codec<Track> SAMPLES = samples(false);
    private static final Codec<Track> JOINTS = samples(true);

    private static Codec<Track> samples(boolean joints) {
        int extra = joints ? 2 * Track.MOST_KEYS : 0;
        return Track.Key.CODEC
                .listOf(2, (int) Track.LONGEST * 4 + 1 + extra)
                .xmap(Track::new, Track::keys)
                .validate(track -> {
                    List<Track.Key> keys = track.keys();
                    double next = 0;
                    for (int i = 0; i < keys.size(); i++) {
                        var key = keys.get(i);
                        double norm =
                                key.qx() * key.qx()
                                        + key.qy() * key.qy()
                                        + key.qz() * key.qz()
                                        + key.qw() * key.qw();
                        // A packed turn may need extra samples between required quarters.
                        boolean between =
                                joints
                                        && i > 0
                                        && i + 1 < keys.size()
                                        && key.tick() > keys.get(i - 1).tick()
                                        && key.tick() < next;
                        if (key.tick() == next) next += .25;
                        else if (!between) {
                            return DataResult.error(
                                    () -> "missing quarter-tick transform at " + key.tick());
                        }
                        if (key.tick() > Track.LONGEST
                                || !Double.isFinite(key.place().length())
                                || !(Math.abs(norm - 1) < .0001)
                                || (i > 0
                                        && Track.angle(keys.get(i - 1), key)
                                                > Math.toRadians(170))) {
                            return DataResult.error(
                                    () -> "invalid quarter-tick transform at " + key.tick());
                        }
                    }
                    return DataResult.success(track);
                });
    }

    public enum Mode {
        PLANT,
        RELEASE,
        PIVOT,
        SLIDE
    }

    public record Span(String point, Mode mode, double from, double to) {
        static final Codec<Span> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codecs.NAME.fieldOf("point").forGetter(Span::point),
                                                Codecs.named(Mode.values())
                                                        .fieldOf("mode")
                                                        .forGetter(Span::mode),
                                                Codecs.field("tick", 0, Track.LONGEST)
                                                        .fieldOf("from")
                                                        .forGetter(Span::from),
                                                Codecs.field("tick", 0, Track.LONGEST)
                                                        .fieldOf("to")
                                                        .forGetter(Span::to))
                                        .apply(b, Span::new),
                        s ->
                                POINTS.contains(s.point) && s.from < s.to
                                        ? null
                                        : "invalid support span " + s);
    }

    /** Which rigid implement the hand holds and where on it, including a sliding grip. */
    public record Socket(String track, Track offset) {
        static final Codec<Socket> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codecs.NAME
                                                        .fieldOf("track")
                                                        .forGetter(Socket::track),
                                                SAMPLES.fieldOf("offset").forGetter(Socket::offset))
                                        .apply(b, Socket::new),
                        s -> null);
    }

    /** A capsule in the implement's grip space. */
    public record Section(String track, List<Double> start, List<Double> end, double radius) {
        static final Codec<Section> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                Codecs.NAME
                                                        .fieldOf("track")
                                                        .forGetter(Section::track),
                                                Codecs.numbers("xyz", 3)
                                                        .fieldOf("start")
                                                        .forGetter(Section::start),
                                                Codecs.numbers("xyz", 3)
                                                        .fieldOf("end")
                                                        .forGetter(Section::end),
                                                Codecs.field("radius", 0, 32)
                                                        .fieldOf("radius")
                                                        .forGetter(Section::radius))
                                        .apply(b, Section::new),
                        s -> null);

        public Section {
            start = List.copyOf(start);
            end = List.copyOf(end);
        }
    }

    private static final Codec<Double> TIME = Codecs.field("tick", 0, Track.LONGEST);
    private static final Codec<Map<String, Double>> MARKERS = Codec.unboundedMap(Codecs.NAME, TIME);
    private static final Codec<Map<String, Section>> SECTIONS =
            Codec.unboundedMap(Codecs.NAME, Section.CODEC);

    public enum Trigger {
        TIME,
        HIT,
        GROUND
    }

    /** A clip tick opens the window. A blade point is a fraction of a solid section. */
    public record Cue(
            double tick,
            ResourceLocation file,
            String at,
            double point,
            double strength,
            Trigger on,
            Optional<Double> until) {
        static final Codec<Cue> CODEC =
                Codecs.record(
                        b ->
                                b.group(
                                                TIME.fieldOf("tick").forGetter(Cue::tick),
                                                ResourceLocation.CODEC
                                                        .fieldOf("file")
                                                        .forGetter(Cue::file),
                                                Codecs.NAME.fieldOf("at").forGetter(Cue::at),
                                                Codecs.field("point", 0, 1)
                                                        .optionalFieldOf("point", 1.0)
                                                        .forGetter(Cue::point),
                                                Codecs.field("strength", 0, 10)
                                                        .optionalFieldOf("strength", 1.0)
                                                        .forGetter(Cue::strength),
                                                Codecs.named(Trigger.values())
                                                        .optionalFieldOf("on", Trigger.TIME)
                                                        .forGetter(Cue::on),
                                                TIME.optionalFieldOf("until").forGetter(Cue::until))
                                        .apply(b, Cue::new),
                        cue ->
                                cue.until.orElse(Double.POSITIVE_INFINITY) <= cue.tick
                                        ? "cue must end after it starts"
                                        : null);

        public Trigger trigger() {
            return at.equals("ground") ? Trigger.GROUND : on;
        }

        public boolean accepts(Trigger event, double clip) {
            return trigger() == event && tick <= clip && (until.isEmpty() || clip < until.get());
        }
    }

    // The codec writes groups out of order. Preserve the baked bytes of clips without cues.
    public record Art(
            int version,
            Track root,
            List<Span> spans,
            Map<Graph.Side, Socket> sockets,
            Map<String, Double> entries,
            Map<String, Double> cosmetic,
            Map<String, Section> strike,
            Map<String, Section> solid,
            List<Cue> cues) {
        public Art {
            spans = List.copyOf(spans);
            sockets = sorted(sockets);
            strike = sorted(strike);
            solid = sorted(solid);
            entries = sorted(entries);
            cosmetic = sorted(cosmetic);
            cues = List.copyOf(cues);
        }

        /** At a shared boundary the incoming span owns the foot. */
        public boolean freeFeet(double tick) {
            for (Span span : spans) {
                if (tick >= span.from
                        && (tick < span.to || span.to == root.ticks())
                        && span.mode != Mode.RELEASE) return false;
            }
            return true;
        }

        private String problem() {
            if (root.keys().getFirst().place().length() != 0)
                return "root must start at the origin";
            for (String side : List.of("left", "right")) {
                double next = 0;
                for (Span span : spans) {
                    if (span.point.startsWith(side)) {
                        if (span.from != next) return side + " support gap or overlap at " + next;
                        next = span.to;
                    }
                }
                if (next != root.ticks()) return side + " support must cover the clip";
            }
            for (var socket : sockets.entrySet()) {
                if (socket.getValue().offset.ticks() != root.ticks())
                    return socket.getKey() + " socket duration";
            }
            for (Cue cue : cues) {
                if (cue.until.orElse(cue.tick) > root.ticks())
                    return "cue outside clip: " + cue.file;
                if (cue.at.equals("ground") && cue.on == Trigger.HIT)
                    return "ground needs ground contact";
                if (!switch (cue.at) {
                    case "main", "off", "feet", "ground" -> true;
                    case "tip", "grip" -> solid.containsKey("blade");
                    default -> solid.containsKey(cue.at);
                }) return "unknown cue socket: " + cue.at;
            }
            for (var marks : List.of(entries, cosmetic)) {
                for (var mark : marks.entrySet()) {
                    if (mark.getValue() > root.ticks())
                        return "marker outside clip: " + mark.getKey();
                }
            }
            return null;
        }
    }

    private static <K extends Comparable<K>, V> Map<K, V> sorted(Map<K, V> values) {
        return Collections.unmodifiableMap(new TreeMap<>(values));
    }

    public static final Codec<Art> ART =
            Codecs.record(
                    b ->
                            b.group(
                                            Codecs.field("version", 2, 2)
                                                    .xmap(Double::intValue, Integer::doubleValue)
                                                    .fieldOf("version")
                                                    .forGetter(Art::version),
                                            SAMPLES.fieldOf("root").forGetter(Art::root),
                                            Span.CODEC
                                                    .listOf()
                                                    .fieldOf("spans")
                                                    .forGetter(Art::spans),
                                            Codec.unboundedMap(Graph.Side.CODEC, Socket.CODEC)
                                                    .fieldOf("sockets")
                                                    .forGetter(Art::sockets),
                                            MARKERS.fieldOf("entries").forGetter(Art::entries),
                                            MARKERS.fieldOf("cosmetic").forGetter(Art::cosmetic),
                                            SECTIONS.fieldOf("strike").forGetter(Art::strike),
                                            SECTIONS.fieldOf("solid").forGetter(Art::solid),
                                            Cue.CODEC
                                                    .listOf(0, 64)
                                                    .optionalFieldOf("cues", List.of())
                                                    .forGetter(Art::cues))
                                    .apply(b, Art::new),
                    Art::problem);

    public static final Codec<Support> CODEC =
            Codecs.record(
                    b ->
                            b.group(
                                            ART.fieldOf("art").forGetter(Support::art),
                                            JOINTS.fieldOf("pelvis").forGetter(Support::pelvis),
                                            Codec.unboundedMap(Codecs.NAME, JOINTS)
                                                    .fieldOf("feet")
                                                    .forGetter(Support::feet))
                                    .apply(b, Support::new),
                    Support::problem);

    public Support {
        feet = sorted(feet);
    }

    private String problem() {
        if (!feet.keySet().equals(POINTS)) return "need both heels and toes";
        if (pelvis.ticks() != art.root.ticks()
                || feet.values().stream().anyMatch(t -> t.ticks() != pelvis.ticks()))
            return "support duration mismatch";
        return null;
    }
}
