package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.serialization.Codec;
import java.util.List;
import org.joml.Quaterniond;

/** The paid clock and whole-body rotation of a roll. Steps still carry the feet. */
public record Dodge(
        int ticks,
        int protectFrom,
        int protectThrough,
        double cost,
        int recovery,
        boolean mirror,
        List<Key> turn,
        int cooldown,
        boolean drawn,
        List<List<Double>> air,
        List<String> optional) {
    public Dodge(
            int ticks,
            int from,
            int through,
            double cost,
            int recovery,
            boolean mirror,
            List<Key> turn) {
        this(ticks, from, through, cost, recovery, mirror, turn, -1, false, List.of(), List.of());
    }

    // The original v2 field named recovery meant time until the next roll.
    public int rest() {
        return cooldown < 0 ? recovery : cooldown;
    }

    public int after() {
        return cooldown < 0 ? 0 : recovery;
    }

    public boolean flying(double tick) {
        return air.stream().anyMatch(span -> tick >= span.getFirst() && tick < span.getLast());
    }

    public static boolean outside(double value, double base) {
        return Math.abs(value - base) > base * .25;
    }

    public static double distance(List<Graph.Place> step) {
        return step.isEmpty() ? 0 : step.getLast().at().horizontalDistance();
    }

    public record Key(double at, double yaw, double pitch, double roll) {
        static final Codec<Key> CODEC =
                Codecs.numbers("[fraction, yaw, pitch, roll]", 4)
                        .xmap(
                                v -> new Key(v.get(0), v.get(1), v.get(2), v.get(3)),
                                k -> List.of(k.at, k.yaw, k.pitch, k.roll));
    }

    public static final Codec<Dodge> CODEC =
            Codecs.record(
                    b ->
                            b.group(
                                            Codec.intRange(2, 40)
                                                    .fieldOf("ticks")
                                                    .forGetter(Dodge::ticks),
                                            Codec.intRange(0, 40)
                                                    .optionalFieldOf("protect_from", 0)
                                                    .forGetter(Dodge::protectFrom),
                                            Codec.intRange(0, 40)
                                                    .fieldOf("protect_through")
                                                    .forGetter(Dodge::protectThrough),
                                            Codecs.field("cost", 0, 10000)
                                                    .fieldOf("cost")
                                                    .forGetter(Dodge::cost),
                                            Codec.intRange(0, 200)
                                                    .fieldOf("recovery")
                                                    .forGetter(Dodge::recovery),
                                            Codec.BOOL
                                                    .optionalFieldOf("mirror", false)
                                                    .forGetter(Dodge::mirror),
                                            Key.CODEC
                                                    .listOf(0, 64)
                                                    .optionalFieldOf("turn", List.of())
                                                    .forGetter(Dodge::turn),
                                            Codec.intRange(-1, 200)
                                                    .optionalFieldOf("cooldown", -1)
                                                    .forGetter(Dodge::cooldown),
                                            Codec.BOOL
                                                    .optionalFieldOf("drawn", false)
                                                    .forGetter(Dodge::drawn),
                                            Codecs.numbers("[from,to]", 2)
                                                    .listOf(0, 64)
                                                    .optionalFieldOf("air", List.of())
                                                    .forGetter(Dodge::air),
                                            Codecs.NAME
                                                    .listOf(0, 64)
                                                    .optionalFieldOf("optional", List.of())
                                                    .forGetter(Dodge::optional))
                                    .apply(b, Dodge::new),
                    Dodge::problem);

    private String problem() {
        if (protectThrough > ticks || protectFrom > protectThrough) return "invalid protected span";
        double end = 0;
        for (var span : air) {
            if (span.getFirst() < end
                    || span.getFirst() >= span.getLast()
                    || span.getLast() > ticks) return "invalid flight span";
            end = span.getLast();
        }
        if (drawn && !turn.isEmpty()) return "drawn clip already includes the turn";
        double prev = -1;
        for (var key : turn) {
            if (key.at < 0
                    || key.at <= prev
                    || (key.at > 0 && key.at - Math.max(0, prev) < 1e-4)
                    || key.at > 1
                    || Math.max(
                                    Math.abs(key.yaw),
                                    Math.max(Math.abs(key.pitch), Math.abs(key.roll)))
                            > 1440)
                return "turn needs fractions in [0,1] at least 0.0001 apart and at most four turns";
            prev = key.at;
        }
        return null;
    }

    /** Conservative angular speed in radians per game tick, between adjacent keys. */
    public double speed(double fraction) {
        var a = new Key(0, 0, 0, 0);
        for (var b : turn) {
            if (fraction < b.at && b.at > a.at)
                return Math.toRadians(
                                Math.abs(b.yaw - a.yaw)
                                        + Math.abs(b.pitch - a.pitch)
                                        + Math.abs(b.roll - a.roll))
                        / ((b.at - a.at) * ticks);
            a = b;
        }
        return 0;
    }

    // Interpolate unwrapped degrees so a full revolution survives equal end orientations.
    public Quaterniond rotation(double fraction, boolean mirrored) {
        var a = new Key(0, 0, 0, 0);
        double side = mirrored ? -1 : 1;
        for (var b : turn) {
            if (fraction < b.at && b.at > a.at) {
                double t = Math.max(0, fraction - a.at) / (b.at - a.at);
                a =
                        new Key(
                                fraction,
                                a.yaw + t * (b.yaw - a.yaw),
                                a.pitch + t * (b.pitch - a.pitch),
                                a.roll + t * (b.roll - a.roll));
                break;
            }
            a = b;
        }
        return new Quaterniond()
                .rotationYXZ(
                        Math.toRadians(side * a.yaw),
                        Math.toRadians(a.pitch),
                        Math.toRadians(side * a.roll));
    }
}
