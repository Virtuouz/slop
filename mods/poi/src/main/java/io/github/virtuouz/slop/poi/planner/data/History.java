package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * A {@code history} file: what happened to a place since it was built.
 *
 * @param damage the share of the building that is broken, 0 to 1
 * @param mobs entity types that live there now
 * @param loot loot tables for its chests
 * @param light the share of its lights that still burn, 0 to 1
 */
public record History(double damage, List<Weighted> mobs, List<Weighted> loot, double light) {
    private static final Codec<Double> SHARE = Codec.doubleRange(0, 1);

    public static final Codec<History> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(SHARE, "damage", 0.0)
                                                    .forGetter(History::damage),
                                            Fields.optional(
                                                            Weighted.CODEC.listOf(),
                                                            "mobs",
                                                            List.of())
                                                    .forGetter(History::mobs),
                                            Fields.optional(
                                                            Weighted.CODEC.listOf(),
                                                            "loot",
                                                            List.of())
                                                    .forGetter(History::loot),
                                            Fields.optional(SHARE, "light", 1.0)
                                                    .forGetter(History::light))
                                    .apply(instance, History::new)));
}
