package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * How a boss bar looks. Everything is placed from the upper left corner of its fill.
 *
 * @param width of the fill
 * @param top how much room the bar takes above the fill, with its name
 * @param bottom how much below
 * @param edge the color of the end of the health that is left
 * @param back drawn before the fill
 * @param glow drawn on the health that is left only
 * @param front drawn over it
 * @param notch where a phase begins: two pictures under each other, for one to come and one that is
 *     past. Its x is counted from the place itself.
 * @param second room for a second, thinner bar, such as stagger
 */
public record BarLook(
        int width,
        int height,
        int top,
        int bottom,
        Ink name,
        int nameY,
        int maxName,
        Fill fill,
        Optional<Integer> edge,
        Optional<Picture> back,
        Optional<Picture> glow,
        Optional<Picture> front,
        Optional<Picture> notch,
        Optional<Second> second,
        Weak weak) {

    /**
     * Four rows, each as high as the fill: health, health just lost, empty, and health in the weak
     * state. Repeats to the right.
     */
    public record Fill(ResourceLocation texture, int width) {
        static final Codec<Fill> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .fieldOf("texture")
                                                .forGetter(Fill::texture),
                                        Codec.intRange(1, 1024)
                                                .fieldOf("width")
                                                .forGetter(Fill::width))
                                .apply(i, Fill::new));
    }

    /**
     * @param ink colors of its upper and lower part
     * @param full the same once it is full
     */
    public record Second(
            int x,
            int y,
            int width,
            int height,
            List<Integer> ink,
            List<Integer> full,
            Optional<Picture> back) {
        static final Codec<Second> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.intRange(-512, 512).fieldOf("x").forGetter(Second::x),
                                        Codec.intRange(-512, 512).fieldOf("y").forGetter(Second::y),
                                        Codec.intRange(1, 512)
                                                .fieldOf("width")
                                                .forGetter(Second::width),
                                        Codec.intRange(1, 32)
                                                .fieldOf("height")
                                                .forGetter(Second::height),
                                        Fields.COLOR
                                                .listOf(2, 2)
                                                .fieldOf("ink")
                                                .forGetter(Second::ink),
                                        Fields.COLOR
                                                .listOf(2, 2)
                                                .fieldOf("full")
                                                .forGetter(Second::full),
                                        Picture.CODEC
                                                .optionalFieldOf("back")
                                                .forGetter(Second::back))
                                .apply(i, Second::new));
    }

    /**
     * What is different while the boss is weak.
     *
     * @param shift how many pixels lower each piece of the bar hangs, from the left
     * @param every how wide those pieces are
     */
    public record Weak(
            Optional<Picture> back,
            Optional<Picture> front,
            List<Integer> shift,
            int every,
            Optional<List<Integer>> ink) {
        static final Weak SAME =
                new Weak(Optional.empty(), Optional.empty(), List.of(), 32, Optional.empty());
        static final Codec<Weak> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Picture.CODEC.optionalFieldOf("back").forGetter(Weak::back),
                                        Picture.CODEC
                                                .optionalFieldOf("front")
                                                .forGetter(Weak::front),
                                        Codec.intRange(-16, 16)
                                                .listOf(0, 64)
                                                .optionalFieldOf("shift", List.of())
                                                .forGetter(Weak::shift),
                                        Codec.intRange(4, 512)
                                                .optionalFieldOf("every", 32)
                                                .forGetter(Weak::every),
                                        Fields.INK.optionalFieldOf("ink").forGetter(Weak::ink))
                                .apply(i, Weak::new));
    }

    static final Codec<BarLook> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.intRange(16, 1024)
                                            .fieldOf("width")
                                            .forGetter(BarLook::width),
                                    Codec.intRange(1, 64)
                                            .fieldOf("height")
                                            .forGetter(BarLook::height),
                                    Codec.intRange(0, 128).fieldOf("top").forGetter(BarLook::top),
                                    Codec.intRange(0, 128)
                                            .fieldOf("bottom")
                                            .forGetter(BarLook::bottom),
                                    Ink.CODEC.fieldOf("name").forGetter(BarLook::name),
                                    Codec.intRange(-128, 128)
                                            .fieldOf("name_y")
                                            .forGetter(BarLook::nameY),
                                    Codec.intRange(16, 1024)
                                            .fieldOf("max_name")
                                            .forGetter(BarLook::maxName),
                                    Fill.CODEC.fieldOf("fill").forGetter(BarLook::fill),
                                    Fields.COLOR.optionalFieldOf("edge").forGetter(BarLook::edge),
                                    Picture.CODEC.optionalFieldOf("back").forGetter(BarLook::back),
                                    Picture.CODEC.optionalFieldOf("glow").forGetter(BarLook::glow),
                                    Picture.CODEC
                                            .optionalFieldOf("front")
                                            .forGetter(BarLook::front),
                                    Picture.CODEC
                                            .optionalFieldOf("notch")
                                            .forGetter(BarLook::notch),
                                    Second.CODEC
                                            .optionalFieldOf("second")
                                            .forGetter(BarLook::second),
                                    Weak.CODEC
                                            .optionalFieldOf("weak", Weak.SAME)
                                            .forGetter(BarLook::weak))
                            .apply(i, BarLook::new));

    Stream<Picture> pictures() {
        return Stream.of(back, glow, front, second.flatMap(Second::back), weak.back, weak.front)
                .flatMap(Optional::stream);
    }

    /** The notch's file has two pictures under each other, whatever its frames say. */
    Stream<ResourceLocation> otherTextures() {
        return Stream.concat(Stream.of(fill.texture), notch.stream().map(Picture::texture));
    }

    public int fullHeight() {
        return top + height + bottom;
    }
}
