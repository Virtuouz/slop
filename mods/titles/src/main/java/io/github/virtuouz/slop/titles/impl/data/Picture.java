package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * A picture and where it lies.
 *
 * @param x of its left edge. On a card from the middle, and if missing it is centered; on a bar
 *     from the left end of the fill.
 * @param y of its top edge, from the top of the card's box or of the bar's fill
 * @param introFrames pictures under each other that play once
 * @param frames those after them, which repeat
 * @param frameTicks how long each shows
 */
public record Picture(
        ResourceLocation texture,
        int width,
        int height,
        Optional<Integer> x,
        int y,
        int introFrames,
        int frames,
        int frameTicks) {
    public static final MapCodec<Picture> MAP_CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("texture")
                                            .forGetter(Picture::texture),
                                    Codec.intRange(1, 1024)
                                            .fieldOf("width")
                                            .forGetter(Picture::width),
                                    Codec.intRange(1, 512)
                                            .fieldOf("height")
                                            .forGetter(Picture::height),
                                    Codec.intRange(-1024, 1024)
                                            .optionalFieldOf("x")
                                            .forGetter(Picture::x),
                                    Codec.intRange(-512, 512)
                                            .optionalFieldOf("y", 0)
                                            .forGetter(Picture::y),
                                    Codec.intRange(0, 64)
                                            .optionalFieldOf("intro_frames", 0)
                                            .forGetter(Picture::introFrames),
                                    Codec.intRange(1, 64)
                                            .optionalFieldOf("frames", 1)
                                            .forGetter(Picture::frames),
                                    Codec.intRange(1, 1200)
                                            .optionalFieldOf("frame_ticks", 4)
                                            .forGetter(Picture::frameTicks))
                            .apply(i, Picture::new));
    public static final Codec<Picture> CODEC = MAP_CODEC.codec();

    /** Its left edge, from the middle of a card. */
    public int left() {
        return x.orElse(-width / 2);
    }

    /** How many pictures its file has under each other. */
    public int stages() {
        return introFrames + frames;
    }

    /**
     * Which of them shows.
     *
     * @param age ticks since it appeared
     * @param still for players who want less motion: neither intro nor loop
     */
    public int stage(double age, boolean still) {
        if (still) {
            return introFrames;
        }
        int step = (int) Math.max(0, age / frameTicks);
        return step < introFrames ? step : introFrames + (step - introFrames) % frames;
    }
}
