package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.TextColor;

/** {@code data/<pack>/slop_weapons/rarity/<name>.json}. */
public record Rarity(int effects, int gems, int weight, TextColor color) {
    public static final Codec<Rarity> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.intRange(0, 16)
                                                    .fieldOf("effects")
                                                    .forGetter(Rarity::effects),
                                            Codec.intRange(0, 16)
                                                    .fieldOf("gems")
                                                    .forGetter(Rarity::gems),
                                            Codec.intRange(0, 1_000_000)
                                                    .fieldOf("weight")
                                                    .forGetter(Rarity::weight),
                                            TextColor.CODEC
                                                    .fieldOf("color")
                                                    .forGetter(Rarity::color))
                                    .apply(i, Rarity::new)),
                    "effects",
                    "gems",
                    "weight",
                    "color");
}
