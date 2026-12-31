package io.github.virtuouz.slop.testbed;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.world.phys.Vec3;

/** World anchors survive the actor. Time is in source frames at 30 Hz. */
final class ContactCues {
    enum Kind {
        CUT(24),
        FLARE(2),
        PIN(6),
        CHIP(24),
        PUFF(76),
        WARM(36),
        LOOT(Double.POSITIVE_INFINITY);

        final double life;

        Kind(double life) {
            this.life = life;
        }
    }

    record Key(String victim, String occurrence, Kind kind) {}

    record Cue(Kind kind, double start, Vec3 at, double degrees, double scale, long seed) {}

    private final Map<Key, Cue> cues = new LinkedHashMap<>();

    void read(String[] parts) {
        if (parts[1].equals("clear")) {
            cues.clear();
            return;
        }
        Kind kind = Kind.valueOf(parts[3].toUpperCase(Locale.ROOT));
        var at =
                new Vec3(
                        Double.parseDouble(parts[5]),
                        Double.parseDouble(parts[6]),
                        Double.parseDouble(parts[7]));
        double scale = Double.parseDouble(parts[9]);
        if (!(scale > 0)) throw new IllegalArgumentException("Contact scale must be positive");
        cues.putIfAbsent(
                new Key(parts[1], parts[2], kind),
                new Cue(
                        kind,
                        Double.parseDouble(parts[4]),
                        at,
                        Double.parseDouble(parts[8]),
                        scale,
                        Long.parseLong(parts[10])));
    }

    void sample(double frame, BiConsumer<Cue, Double> draw) {
        for (Cue cue : cues.values()) {
            double age = frame - cue.start;
            if (age >= 0 && age < cue.kind.life) draw.accept(cue, age);
        }
    }
}
