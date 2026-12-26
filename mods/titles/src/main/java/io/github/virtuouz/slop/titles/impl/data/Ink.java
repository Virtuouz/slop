package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * How a name is written.
 *
 * @param fonts the largest first; a name that is too long takes the next. None means the game's own
 *     small font.
 * @param colors of a letter's upper edge, body, lower part and lower edge
 * @param cold the same before the name has taken light
 */
public record Ink(
        List<ResourceLocation> fonts, List<Integer> colors, Optional<List<Integer>> cold, int rim) {
    public static final Codec<Ink> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .listOf(0, 8)
                                            .fieldOf("fonts")
                                            .forGetter(Ink::fonts),
                                    Fields.INK.fieldOf("ink").forGetter(Ink::colors),
                                    Fields.INK.optionalFieldOf("cold").forGetter(Ink::cold),
                                    Fields.COLOR
                                            .optionalFieldOf("rim", 0xFF0A090C)
                                            .forGetter(Ink::rim))
                            .apply(i, Ink::new));
}
