package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;

/**
 * How a card or nameplate looks. Its box holds the name and the line below; everything else is
 * placed around that. All sizes are in pixels of the pictures.
 *
 * @param fill the colors of the box at the top and bottom
 * @param hang chains from the top of the screen
 * @param padding of the box: at the sides, above and below
 * @param light when the name begins to take its colors, and for how long, in ticks
 * @param appear the same for when the name appears
 */
public record CardLook(
        Optional<Frame> frame,
        Optional<List<Integer>> fill,
        Optional<Hang> hang,
        List<Picture> pieces,
        List<Integer> padding,
        Room room,
        double seconds,
        Ink name,
        List<Integer> light,
        List<Integer> appear,
        Line line,
        Move enter,
        Move leave,
        Sounds sounds) {

    /**
     * The room it takes.
     *
     * @param minWidth the least width of the box, without its padding
     * @param maxName the widest the name may get, for looks whose pictures don't grow, or 0
     * @param top how far down the box is on a screen 360 high, and in proportion on others
     * @param maxHeight which part of the screen's height it may take, pictures and all. It gets
     *     smaller to keep to that, so that a boss can be seen below its own card
     */
    public record Room(int minWidth, int maxName, int top, double maxHeight) {
        static final MapCodec<Room> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Codec.intRange(0, 1024)
                                                .optionalFieldOf("min_width", 0)
                                                .forGetter(Room::minWidth),
                                        Codec.intRange(0, 1024)
                                                .optionalFieldOf("max_name", 0)
                                                .forGetter(Room::maxName),
                                        Codec.intRange(0, 180)
                                                .optionalFieldOf("top", 28)
                                                .forGetter(Room::top),
                                        Codec.doubleRange(0.05, 0.5)
                                                .optionalFieldOf("max_height", 0.5)
                                                .forGetter(Room::maxHeight))
                                .apply(i, Room::new));
    }

    /**
     * A picture of which the corners stay and the edges repeat, mirrored on the right half.
     *
     * @param slice the size of the corners: left, top, right, bottom
     * @param reach how much of the picture lies outside the box, in the same order
     */
    public record Frame(Picture picture, List<Integer> slice, List<Integer> reach) {
        static final Codec<Frame> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Picture.MAP_CODEC.forGetter(Frame::picture),
                                        Fields.numbers(4).fieldOf("slice").forGetter(Frame::slice),
                                        Fields.numbers(4).fieldOf("reach").forGetter(Frame::reach))
                                .apply(i, Frame::new));
    }

    /**
     * @param spread how far from the middle, as a part of the box's width
     */
    public record Hang(Picture picture, double spread) {
        static final Codec<Hang> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Picture.MAP_CODEC.forGetter(Hang::picture),
                                        Codec.doubleRange(0, 0.5)
                                                .optionalFieldOf("spread", 0.36)
                                                .forGetter(Hang::spread))
                                .apply(i, Hang::new));
    }

    /**
     * The line below the name.
     *
     * @param gap between the two
     * @param divider the color of a line between them, with {@code mark} at its ends and middle
     */
    public record Line(
            int color, int rim, int gap, Optional<Integer> divider, Optional<Integer> mark) {
        static final Line PLAIN =
                new Line(0xFFE8E0D0, 0xFF0A090C, 6, Optional.empty(), Optional.empty());
        static final Codec<Line> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Fields.COLOR
                                                .optionalFieldOf("ink", PLAIN.color)
                                                .forGetter(Line::color),
                                        Fields.COLOR
                                                .optionalFieldOf("rim", PLAIN.rim)
                                                .forGetter(Line::rim),
                                        Codec.intRange(0, 64)
                                                .optionalFieldOf("gap", PLAIN.gap)
                                                .forGetter(Line::gap),
                                        Fields.COLOR
                                                .optionalFieldOf("divider")
                                                .forGetter(Line::divider),
                                        Fields.COLOR
                                                .optionalFieldOf("divider_mark")
                                                .forGetter(Line::mark))
                                .apply(i, Line::new));
    }

    /** How it comes or goes. */
    public enum How implements StringRepresentable {
        FADE,
        /** Falls in from the top of the screen. */
        DROP,
        /** Is pulled up out of the screen. */
        RISE,
        /** Shrinks into the place of the boss bar, which appears meanwhile. */
        TO_BAR;

        static final Codec<How> CODEC = StringRepresentable.fromEnum(How::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public record Move(How how, int ticks) {
        static final Move FADE = new Move(How.FADE, 10);
        static final Codec<Move> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        How.CODEC
                                                .optionalFieldOf("how", How.FADE)
                                                .forGetter(Move::how),
                                        Codec.intRange(1, 200)
                                                .optionalFieldOf("ticks", 10)
                                                .forGetter(Move::ticks))
                                .apply(i, Move::new));
    }

    /** For later: they are read and kept, and nothing plays them yet. */
    public record Sounds(Optional<ResourceLocation> enter, Optional<ResourceLocation> leave) {
        public static final Sounds NONE = new Sounds(Optional.empty(), Optional.empty());
        public static final Codec<Sounds> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("enter")
                                                .forGetter(Sounds::enter),
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("leave")
                                                .forGetter(Sounds::leave))
                                .apply(i, Sounds::new));
    }

    private static final List<Integer> AT_ONCE = List.of(0, 0);

    private static MapCodec<List<Integer>> times(String name) {
        return Codec.intRange(0, 1200).listOf(2, 2).optionalFieldOf(name, AT_ONCE);
    }

    static final Codec<CardLook> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Frame.CODEC.optionalFieldOf("frame").forGetter(CardLook::frame),
                                    Fields.COLOR
                                            .listOf(2, 2)
                                            .optionalFieldOf("fill")
                                            .forGetter(CardLook::fill),
                                    Hang.CODEC.optionalFieldOf("hang").forGetter(CardLook::hang),
                                    Picture.CODEC
                                            .listOf(0, 16)
                                            .optionalFieldOf("pieces", List.of())
                                            .forGetter(CardLook::pieces),
                                    Fields.numbers(3)
                                            .optionalFieldOf("padding", List.of(8, 8, 8))
                                            .forGetter(CardLook::padding),
                                    Room.CODEC.forGetter(CardLook::room),
                                    Codec.doubleRange(0.5, 60)
                                            .optionalFieldOf("seconds", 4.0)
                                            .forGetter(CardLook::seconds),
                                    Ink.CODEC.fieldOf("name").forGetter(CardLook::name),
                                    times("light").forGetter(CardLook::light),
                                    times("appear").forGetter(CardLook::appear),
                                    Line.CODEC
                                            .optionalFieldOf("line", Line.PLAIN)
                                            .forGetter(CardLook::line),
                                    Move.CODEC
                                            .optionalFieldOf("enter", Move.FADE)
                                            .forGetter(CardLook::enter),
                                    Move.CODEC
                                            .optionalFieldOf("leave", Move.FADE)
                                            .forGetter(CardLook::leave),
                                    Sounds.CODEC
                                            .optionalFieldOf("sounds", Sounds.NONE)
                                            .forGetter(CardLook::sounds))
                            .apply(i, CardLook::new));

    Stream<Picture> pictures() {
        return Stream.concat(
                Stream.concat(frame.stream().map(Frame::picture), hang.stream().map(Hang::picture)),
                pieces.stream());
    }
}
