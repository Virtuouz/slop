package io.github.virtuouz.slop.bosses.wound;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What a Wound looks like, how large it is and how long it takes: a tear in the air or in the
 * ground, through which a fist strikes. From {@code data/<namespace>/slop_wound/<name>.json}.
 * Lengths are in blocks, and all of them grow with {@link #sized}.
 *
 * @param length of the tear from end to end
 * @param width of it where it is widest, wide open
 * @param lean how far it leans to its side, in degrees
 * @param flat it lies in the ground, and the fist comes up out of it
 * @param height of its middle above the struck place, or with {@code flat} how high the fist goes
 * @param behind how far from the struck place it hangs, on the side the fist comes from
 * @param echoes how many outlines stand beside it, as if it were torn again and again
 */
public record WoundLook(
        double length,
        double width,
        double lean,
        boolean flat,
        double height,
        double behind,
        int echoes,
        Times times,
        Ring ring,
        Fist fist,
        Colors colors) {

    /**
     * @param warn from the first sign until the fist strikes, in seconds
     * @param close how long it takes to close, once the fist is on its way home
     * @param back how long the fist takes to go home
     */
    public record Times(double warn, double back, double close) {
        static final Times USUAL = new Times(1.2, 0.9, 0.6);
        static final Codec<Times> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.4, 10, USUAL.warn)
                                                .forGetter(Times::warn),
                                        number("back_seconds", 0.2, 10, USUAL.back)
                                                .forGetter(Times::back),
                                        number("close_seconds", 0.1, 10, USUAL.close)
                                                .forGetter(Times::close))
                                .apply(i, Times::new));
    }

    /**
     * The mark on the ground, which shuts until the fist strikes.
     *
     * @param radius exactly what is struck; 0 for no ring
     * @param curtain how high the light on it stands, so that it is seen from far
     * @param light how far its light falls on the ground
     */
    public record Ring(double radius, double curtain, double light) {
        static final Ring USUAL = new Ring(4, 1.8, 13);
        static final Codec<Ring> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("radius", 0, 16, USUAL.radius)
                                                .forGetter(Ring::radius),
                                        number("curtain", 0, 16, USUAL.curtain)
                                                .forGetter(Ring::curtain),
                                        number("light", 0, 24, USUAL.light).forGetter(Ring::light))
                                .apply(i, Ring::new));
    }

    /**
     * @param size against her own hand; 0 for a Wound without a fist
     * @param opens its strength leaves it once it has struck: the fingers open, its light goes out,
     *     and it hangs there until it wakes and goes home
     */
    public record Fist(double size, boolean opens) {
        static final Fist USUAL = new Fist(1.7, false);
        static final Codec<Fist> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("size", 0, 10, USUAL.size).forGetter(Fist::size),
                                        Codec.BOOL
                                                .optionalFieldOf("opens", USUAL.opens)
                                                .forGetter(Fist::opens))
                                .apply(i, Fist::new));
    }

    /**
     * @param edge the brightest, of its rim and of the ring
     * @param light of its first glow, of the embers and of what falls on the ground
     * @param rim the inner line of its rim, and of the embers that go out
     * @param echo of the outlines beside it, and of what is shut of the ring
     * @param cloud of the clouds inside it
     * @param deep the darkest place there
     */
    public record Colors(int edge, int light, int rim, int echo, int cloud, int deep) {
        static final Colors USUAL =
                new Colors(0xFFFAFF, 0xFFE296, 0xBE9442, 0x8E6CD6, 0xE08A3C, 0x3A1858);
        static final Codec<Colors> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        color("edge", USUAL.edge).forGetter(Colors::edge),
                                        color("light", USUAL.light).forGetter(Colors::light),
                                        color("rim", USUAL.rim).forGetter(Colors::rim),
                                        color("echo", USUAL.echo).forGetter(Colors::echo),
                                        color("cloud", USUAL.cloud).forGetter(Colors::cloud),
                                        color("deep", USUAL.deep).forGetter(Colors::deep))
                                .apply(i, Colors::new));

        private static MapCodec<Integer> color(String name, int usual) {
            Codec<Integer> hex =
                    Codec.STRING.comapFlatMap(
                            text ->
                                    text.matches("#[0-9a-fA-F]{6}")
                                            ? DataResult.success(
                                                    Integer.parseInt(text.substring(1), 16))
                                            : DataResult.error(
                                                    () -> "Not a color like #ffe296: " + text),
                            value -> String.format("#%06x", value));
            return hex.optionalFieldOf(name, usual);
        }
    }

    public static final Codec<WoundLook> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    number("length", 1, 64, 12.5).forGetter(WoundLook::length),
                                    number("width", 0.5, 32, 7.75).forGetter(WoundLook::width),
                                    number("lean", -80, 80, 13.5).forGetter(WoundLook::lean),
                                    Codec.BOOL
                                            .optionalFieldOf("flat", false)
                                            .forGetter(WoundLook::flat),
                                    number("height", 1, 64, 9.4).forGetter(WoundLook::height),
                                    number("behind", 0, 64, 4.9).forGetter(WoundLook::behind),
                                    Codec.intRange(0, 8)
                                            .optionalFieldOf("echoes", 4)
                                            .forGetter(WoundLook::echoes),
                                    Times.CODEC
                                            .optionalFieldOf("times", Times.USUAL)
                                            .forGetter(WoundLook::times),
                                    Ring.CODEC
                                            .optionalFieldOf("ring", Ring.USUAL)
                                            .forGetter(WoundLook::ring),
                                    Fist.CODEC
                                            .optionalFieldOf("fist", Fist.USUAL)
                                            .forGetter(WoundLook::fist),
                                    Colors.CODEC
                                            .optionalFieldOf("colors", Colors.USUAL)
                                            .forGetter(WoundLook::colors))
                            .apply(i, WoundLook::new));

    private static MapCodec<Double> number(String name, double min, double max, double usual) {
        return Codec.doubleRange(min, max).optionalFieldOf(name, usual);
    }

    /** The same, so many times as large, as far as its numbers may go. Its times stay. */
    public WoundLook sized(double by) {
        return new WoundLook(
                Math.clamp(length * by, 1, 64),
                Math.clamp(width * by, 0.5, 32),
                lean,
                flat,
                Math.clamp(height * by, 1, 64),
                Math.min(behind * by, 64),
                echoes,
                times,
                new Ring(
                        Math.min(ring.radius * by, 16),
                        Math.min(ring.curtain * by, 16),
                        Math.min(ring.light * by, 24)),
                new Fist(Math.min(fist.size * by, 10), fist.opens),
                colors);
    }

    /** Its ends reach this much farther than half its length when it is wide open. */
    public static final double FARTHEST_EDGE = 1.03;

    /** How far beside it the middle of an echo stands when it is wide open, the first one's 1. */
    public double echoSide(int place) {
        return place * (width / 2 * 0.62 + length / 25);
    }

    public int warnTicks() {
        return ticks(times.warn);
    }

    public int backTicks() {
        return fist.size == 0 ? 0 : ticks(times.back);
    }

    public int closeTicks() {
        return ticks(times.close);
    }

    /** The same, but the fist goes home so many times as fast. */
    public WoundLook hurried(double by) {
        return new WoundLook(
                length,
                width,
                lean,
                flat,
                height,
                behind,
                echoes,
                new Times(times.warn, Math.clamp(times.back / by, 0.2, 10), times.close),
                ring,
                fist,
                colors);
    }

    /** From letting go until nothing is left of it. It begins to close before the fist is home. */
    public int endTicks() {
        return backTicks() + closeTicks() + EMBER_TICKS;
    }

    /** So long before one that {@link Fist#opens} goes home its strength comes back. */
    public static final int WAKE_TICKS = 26;

    /** The last embers fall so long after it has closed. */
    public static final int EMBER_TICKS = 16;

    private static int ticks(double seconds) {
        return Math.max(1, (int) Math.round(seconds * 20));
    }
}
