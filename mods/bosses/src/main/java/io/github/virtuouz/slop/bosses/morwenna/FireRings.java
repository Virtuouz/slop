package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import net.minecraft.nbt.CompoundTag;

/**
 * Rings of black flame that spread over the ground, one after the other on a steady beat, each
 * right outside the last. A ring is marked before it burns, burns for a moment all around, and is
 * out before the next one rises. They travel a little faster than a player sprints, so the way past
 * one is inward, onto the ground that has just burnt. Distances are in blocks.
 *
 * @param start from the middle to the first ring; 0 for one that burns the middle too
 * @param width of each ring. Divided by the beat it is how fast they travel
 * @param reach no ring goes farther out than this
 * @param height whoever's feet are higher over the ground isn't hit
 * @param warnSeconds how long each is marked before it burns. In that time it has to be walked
 * @param beatSeconds from one fire to the next
 * @param burnSeconds how long each hurts
 * @param damage once for each ring
 * @param fireSeconds for how long it sets on fire
 * @param fireResistantShare of the damage left for one with fire resistance
 */
public record FireRings(
        double start,
        double width,
        double reach,
        double height,
        double warnSeconds,
        double beatSeconds,
        double burnSeconds,
        double damage,
        double fireSeconds,
        double fireResistantShare) {
    /** The rings that end her dance. */
    static final FireRings USUAL = new FireRings(4, 4, 24, 5, 1.4, 0.65, 0.2, 6, 4, 0.4);

    /** Her answer to a crowd: these begin under her feet. */
    static final FireRings FROM_HER_FEET = new FireRings(0, 4, 24, 5, 1.4, 0.65, 0.2, 6, 4, 0.4);

    /** So long nothing burns between two rings, at the least. */
    private static final double LEAST_GAP = 0.3;

    static Codec<FireRings> codec(FireRings d) {
        Codec<Double> share = Codec.doubleRange(0, 1);
        return RecordCodecBuilder.create(i ->
                i.group(
                                Settings.setting("start", Codec.doubleRange(0, 32), d.start)
                                        .forGetter(FireRings::start),
                                Settings.setting("width", Codec.doubleRange(1, 8), d.width)
                                        .forGetter(FireRings::width),
                                Settings.setting("reach", Codec.doubleRange(2, 48), d.reach)
                                        .forGetter(FireRings::reach),
                                Settings.setting("height", Codec.doubleRange(0.5, 16), d.height)
                                        .forGetter(FireRings::height),
                                Settings.setting(
                                                "warn_seconds",
                                                Codec.doubleRange(0.4, 10),
                                                d.warnSeconds)
                                        .forGetter(FireRings::warnSeconds),
                                Settings.setting(
                                                "beat_seconds",
                                                Codec.doubleRange(0.4, 10),
                                                d.beatSeconds)
                                        .forGetter(FireRings::beatSeconds),
                                Settings.setting(
                                                "burn_seconds",
                                                Codec.doubleRange(0.05, 10),
                                                d.burnSeconds)
                                        .forGetter(FireRings::burnSeconds),
                                Settings.setting("damage", Codec.doubleRange(0, 1000), d.damage)
                                        .forGetter(FireRings::damage),
                                Settings.setting(
                                                "fire_seconds",
                                                Codec.doubleRange(0, 30),
                                                d.fireSeconds)
                                        .forGetter(FireRings::fireSeconds),
                                Settings.setting(
                                                "fire_resistant_share", share, d.fireResistantShare)
                                        .forGetter(FireRings::fireResistantShare))
                        .apply(i, FireRings::new));
    }

    /** What is wrong with numbers that are each fine by themselves, or null. */
    String problem() {
        if (beatSeconds - burnSeconds < LEAST_GAP) {
            return "rings.burn_seconds must be at least " + LEAST_GAP + " less than beat_seconds";
        }
        return reach < start + width ? "rings.reach leaves no room for one ring" : null;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    /** Where and when they burn, counted in ticks from the first mark. */
    Course course(double scale) {
        // Only where they begin grows with her: a wider ring couldn't be walked in time.
        double from = start * scale;
        int count = Math.max(1, (int) Math.floor((reach - from) / width + 1.0E-6));
        return new Course(
                from,
                width,
                height,
                count,
                ticks(warnSeconds),
                ticks(beatSeconds),
                Math.max(1, ticks(burnSeconds)));
    }

    /**
     * The same as the server hits by it and a player's game draws it.
     *
     * @param first the tick in which the first burns, and for how many each is marked
     */
    public record Course(
            double start, double width, double height, int count, int first, int beat, int burn) {
        /** How long the last flames take to sink, when they no longer hurt. */
        public static final int SINK = 4;

        public double inner(int ring) {
            return start + ring * width;
        }

        public double outer(int ring) {
            return inner(ring) + width;
        }

        public int burnsFrom(int ring) {
            return first + ring * beat;
        }

        /** The first tick in which it no longer hurts. */
        public int burnsUntil(int ring) {
            return burnsFrom(ring) + burn;
        }

        public int over() {
            return burnsUntil(count - 1) + SINK;
        }

        /** Which ring burns in a tick, or -1. */
        public int burning(int tick) {
            int ring = Math.floorDiv(tick - first, beat);
            return ring >= 0 && ring < count && tick < burnsUntil(ring) ? ring : -1;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putDouble("start", start);
            tag.putDouble("width", width);
            tag.putDouble("height", height);
            tag.putInt("count", count);
            tag.putInt("first", first);
            tag.putInt("beat", beat);
            tag.putInt("burn", burn);
            return tag;
        }

        public static Course load(CompoundTag tag) {
            return new Course(
                    tag.getDouble("start"),
                    tag.getDouble("width"),
                    tag.getDouble("height"),
                    tag.getInt("count"),
                    tag.getInt("first"),
                    tag.getInt("beat"),
                    tag.getInt("burn"));
        }
    }
}
