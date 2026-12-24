package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;

/**
 * A {@code style} file.
 *
 * @param blocks blocks by role: every one of {@link #ROLES}, and any others a step knows
 */
public record Style(
        Map<String, List<Weighted>> blocks,
        List<Weighted> roofShapes,
        List<Weighted> windowShapes) {
    public static final List<String> ROLES = List.of("wall", "base", "trim", "floor", "roof");

    private static final Codec<Map<String, List<Weighted>>> BLOCKS =
            Codec.unboundedMap(Codec.STRING, Checks.choices())
                    .validate(blocks -> {
                        List<String> missing =
                                ROLES.stream().filter(role -> !blocks.containsKey(role)).toList();
                        return missing.isEmpty()
                                ? DataResult.success(blocks)
                                : DataResult.error(
                                        () -> "no blocks for " + String.join(", ", missing));
                    });

    public static final Codec<Style> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(BLOCKS, "blocks")
                                                    .forGetter(Style::blocks),
                                            Fields.required(Checks.choices(), "roof_shapes")
                                                    .forGetter(Style::roofShapes),
                                            Fields.required(Checks.choices(), "window_shapes")
                                                    .forGetter(Style::windowShapes))
                                    .apply(instance, Style::new)));
}
