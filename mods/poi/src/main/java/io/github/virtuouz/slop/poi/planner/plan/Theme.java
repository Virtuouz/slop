package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** The chosen style and history. */
public record Theme(String style, String history) {
    static final Codec<Theme> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.STRING.fieldOf("style").forGetter(Theme::style),
                                    Codec.STRING.fieldOf("history").forGetter(Theme::history))
                            .apply(instance, Theme::new));
}
