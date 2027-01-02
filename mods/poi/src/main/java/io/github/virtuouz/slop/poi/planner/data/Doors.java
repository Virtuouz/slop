package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * What a style builds where the plan has more than an open doorway.
 *
 * @param door of iron or another that no hand opens: it is locked, or has its lever on one side
 * @param paintings one block wide and two high, one of which hides a secret way; with none the wall
 *     goes on there, of the style's role {@code hidden}
 */
public record Doors(String door, List<String> paintings) {
    public static final Codec<Doors> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(
                                                            Fields.ID,
                                                            "door",
                                                            "minecraft:iron_door")
                                                    .forGetter(Doors::door),
                                            Fields.optional(
                                                            Fields.ID.listOf(),
                                                            "paintings",
                                                            List.of())
                                                    .forGetter(Doors::paintings))
                                    .apply(instance, Doors::new)));

    public Doors {
        paintings = List.copyOf(paintings);
    }
}
