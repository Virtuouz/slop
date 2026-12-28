package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;

/**
 * A {@code history} file: what happened to a place since it was built.
 *
 * @param damage severity, 0 to 1
 * @param mobs entity types that live there now
 * @param loot loot tables for its chests
 * @param light the share of its lights that still burn, 0 to 1
 */
public record History(
        double damage, List<Weighted> mobs, List<Weighted> loot, double light, Kind kind) {
    public History(double damage, List<Weighted> mobs, List<Weighted> loot, double light) {
        this(damage, mobs, loot, light, Kind.LEGACY);
    }

    /** With no kind, keep drawing old saves and packs as before. */
    public enum Kind {
        LEGACY,
        ABANDONED,
        BURNED,
        OCCUPIED;

        static final Codec<Kind> CODEC =
                Codec.STRING
                        .validate(name ->
                                Checks.oneOf(
                                        name,
                                        List.of("legacy", "abandoned", "burned", "occupied"),
                                        "history"))
                        .xmap(
                                name -> valueOf(name.toUpperCase(Locale.ROOT)),
                                kind -> kind.name().toLowerCase(Locale.ROOT));
    }

    public boolean damaged() {
        return damage > 0 && (kind == Kind.ABANDONED || kind == Kind.BURNED);
    }

    public double legacyDamage() {
        return kind == Kind.LEGACY ? damage : 0;
    }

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
                                                    .forGetter(History::light),
                                            Fields.optional(Kind.CODEC, "kind", Kind.LEGACY)
                                                    .forGetter(History::kind))
                                    .apply(instance, History::new)));
}
