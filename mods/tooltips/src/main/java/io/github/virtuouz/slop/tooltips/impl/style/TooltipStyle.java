package io.github.virtuouz.slop.tooltips.impl.style;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * How one kind of item's tooltip looks, read from {@code assets/<namespace>/tooltip_styles/}.
 *
 * <p>The box is the background with a one pixel border. A frame picture, a crest on the top edge
 * and a foot on the bottom edge go over it and reach outward, away from the text.
 *
 * @param background colors at the top and bottom, as ARGB
 * @param border colors at the top and bottom, as ARGB
 * @param accent the color that the accent pictures are tinted with
 * @param divider color of a line under the name
 * @param picture whether the item is shown large beside its name
 */
public record TooltipStyle(
        List<Integer> background,
        List<Integer> border,
        int accent,
        Optional<Frame> frame,
        Optional<Piece> crest,
        Optional<Piece> foot,
        Optional<Integer> divider,
        boolean picture,
        Match match) {

    /**
     * A sheet of three by three square cells: corners, edges that repeat, and an unused middle.
     * Further animation frames follow below.
     *
     * @param overhang how far a cell starts outside the box
     */
    public record Frame(Art art, int cell, int overhang) {}

    /**
     * A picture in the middle of the top or bottom edge.
     *
     * @param rise how far it reaches beyond the box
     */
    public record Piece(Art art, int width, int height, int rise) {}

    /**
     * A picture with an optional second layer that is tinted with the accent color.
     *
     * @param frames pictures under each other in the files
     * @param frameTicks how long each shows
     */
    public record Art(
            ResourceLocation texture,
            Optional<ResourceLocation> accent,
            int frames,
            int frameTicks) {}

    private static final Codec<Integer> COLOR =
            Codec.STRING.comapFlatMap(TooltipStyle::color, color -> "#%08x".formatted(color));

    private static final Codec<List<Integer>> TWO_COLORS = COLOR.listOf(2, 2);

    private static final Codec<Art> ART =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("texture")
                                            .forGetter(Art::texture),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("accent_texture")
                                            .forGetter(Art::accent),
                                    Codec.intRange(1, 64)
                                            .optionalFieldOf("frames", 1)
                                            .forGetter(Art::frames),
                                    Codec.intRange(1, 1200)
                                            .optionalFieldOf("frame_ticks", 4)
                                            .forGetter(Art::frameTicks))
                            .apply(instance, Art::new));

    private static final Codec<Frame> FRAME =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    ART.fieldOf("art").forGetter(Frame::art),
                                    Codec.intRange(1, 64)
                                            .optionalFieldOf("cell", 16)
                                            .forGetter(Frame::cell),
                                    Codec.intRange(0, 32)
                                            .optionalFieldOf("overhang", 8)
                                            .forGetter(Frame::overhang))
                            .apply(instance, Frame::new));

    private static final Codec<Piece> PIECE =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    ART.fieldOf("art").forGetter(Piece::art),
                                    Codec.intRange(1, 256).fieldOf("width").forGetter(Piece::width),
                                    Codec.intRange(1, 64)
                                            .fieldOf("height")
                                            .forGetter(Piece::height),
                                    Codec.intRange(0, 32).fieldOf("rise").forGetter(Piece::rise))
                            .apply(instance, Piece::new));

    public static final Codec<TooltipStyle> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    TWO_COLORS
                                            .fieldOf("background")
                                            .forGetter(TooltipStyle::background),
                                    TWO_COLORS.fieldOf("border").forGetter(TooltipStyle::border),
                                    COLOR.optionalFieldOf("accent", 0xFFFFFFFF)
                                            .forGetter(TooltipStyle::accent),
                                    FRAME.optionalFieldOf("frame").forGetter(TooltipStyle::frame),
                                    PIECE.optionalFieldOf("crest").forGetter(TooltipStyle::crest),
                                    PIECE.optionalFieldOf("foot").forGetter(TooltipStyle::foot),
                                    COLOR.optionalFieldOf("divider")
                                            .forGetter(TooltipStyle::divider),
                                    Codec.BOOL
                                            .optionalFieldOf("item_picture", false)
                                            .forGetter(TooltipStyle::picture),
                                    Match.CODEC
                                            .optionalFieldOf("match", Match.NOTHING)
                                            .forGetter(TooltipStyle::match))
                            .apply(instance, TooltipStyle::new));

    private static DataResult<Integer> color(String text) {
        try {
            if (text.startsWith("#") && (text.length() == 7 || text.length() == 9)) {
                int value = Integer.parseUnsignedInt(text.substring(1), 16);
                return DataResult.success(text.length() == 7 ? value | 0xFF000000 : value);
            }
        } catch (NumberFormatException e) {
            // Reported below.
        }
        return DataResult.error(() -> "Not a color like #rrggbb or #aarrggbb: " + text);
    }

    /** How far ornaments reach beyond the box at the sides. */
    public int sideReach() {
        return frame.map(Frame::overhang).orElse(0);
    }

    public int topReach() {
        return Math.max(sideReach(), crest.map(Piece::rise).orElse(0));
    }

    public int bottomReach() {
        return Math.max(sideReach(), foot.map(Piece::rise).orElse(0));
    }

    /** The narrowest content on which the corners and pieces don't run into each other. */
    public int minWidth() {
        int corners = frame.map(f -> 2 * (f.cell() - f.overhang()) - 8).orElse(0);
        return Stream.of(crest, foot)
                .flatMap(Optional::stream)
                .mapToInt(piece -> piece.width() - 8)
                .reduce(corners, Math::max);
    }

    public Stream<Art> arts() {
        return Stream.concat(
                frame.stream().map(Frame::art),
                Stream.concat(crest.stream(), foot.stream()).map(Piece::art));
    }
}
