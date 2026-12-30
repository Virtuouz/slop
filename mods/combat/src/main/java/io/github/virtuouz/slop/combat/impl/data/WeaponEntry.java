package io.github.virtuouz.slop.combat.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;

/**
 * Which items use a moveset: {@code data/<pack>/slop_combat/weapon/<name>.json}. It names either
 * items or what their attack attributes must be.
 *
 * <p>Items and tags are kept as names: an item of a mod that isn't installed just never matches.
 */
public record WeaponEntry(
        Optional<List<ItemRef>> items,
        Optional<AttributeMatch> attributes,
        ResourceLocation moveset,
        int priority,
        Optional<ResourceLocation> calibration) {

    /** An item ID, or with {@code #} an item tag. */
    public record ItemRef(boolean tag, ResourceLocation id) {
        public static final Codec<ItemRef> CODEC =
                Codec.STRING.comapFlatMap(
                        text -> {
                            boolean tag = text.startsWith("#");
                            return ResourceLocation.read(tag ? text.substring(1) : text)
                                    .map(id -> new ItemRef(tag, id));
                        },
                        ref -> (ref.tag ? "#" : "") + ref.id);
    }

    /**
     * Limits on an item's attack speed and damage in the main hand, as the tooltip shows them.
     * Without any limit every item with attack damage matches.
     */
    public record AttributeMatch(Map<String, Double> limits) {
        private static final Set<String> KEYS =
                Set.of(
                        "min_attack_speed",
                        "max_attack_speed",
                        "min_attack_damage",
                        "max_attack_damage");

        static final Codec<AttributeMatch> CODEC =
                Codec.unboundedMap(Codec.STRING, DataCodecs.number("limit", 0, 1024))
                        .validate(limits ->
                                KEYS.containsAll(limits.keySet())
                                        ? DataResult.success(limits)
                                        : DataResult.error(() ->
                                                "unknown field in "
                                                        + limits.keySet()
                                                        + ", known: "
                                                        + new TreeSet<>(KEYS)))
                        .xmap(AttributeMatch::new, AttributeMatch::limits);

        boolean matches(AttackStats stats) {
            return stats.speed() >= limits.getOrDefault("min_attack_speed", 0.0)
                    && stats.speed() <= limits.getOrDefault("max_attack_speed", 1.0E9)
                    && stats.damage() >= limits.getOrDefault("min_attack_damage", 0.0)
                    && stats.damage() <= limits.getOrDefault("max_attack_damage", 1.0E9);
        }
    }

    /** A player's attack speed and damage with the item in the main hand. */
    public record AttackStats(double speed, double damage) {}

    static final Codec<List<ItemRef>> ITEMS =
            Codec.withAlternative(
                    ItemRef.CODEC.listOf(1, 1024), ItemRef.CODEC.xmap(List::of, List::getFirst));

    public static final Codec<WeaponEntry> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<WeaponEntry>mapCodec(i ->
                                    i.group(
                                                    DataCodecs.named("items", ITEMS)
                                                            .optionalFieldOf("items")
                                                            .forGetter(WeaponEntry::items),
                                                    DataCodecs.named(
                                                                    "attributes",
                                                                    AttributeMatch.CODEC)
                                                            .optionalFieldOf("attributes")
                                                            .forGetter(WeaponEntry::attributes),
                                                    ResourceLocation.CODEC
                                                            .fieldOf("moveset")
                                                            .forGetter(WeaponEntry::moveset),
                                                    Codec.INT
                                                            .optionalFieldOf("priority", 0)
                                                            .forGetter(WeaponEntry::priority),
                                                    ResourceLocation.CODEC
                                                            .optionalFieldOf("calibration")
                                                            .forGetter(WeaponEntry::calibration))
                                            .apply(i, WeaponEntry::new)))
                    .codec()
                    .validate(entry ->
                            entry.calibration.isPresent() && entry.items.isEmpty()
                                    ? DataResult.error(() -> "calibration requires items")
                                    : entry.items.isPresent() != entry.attributes.isPresent()
                                            ? DataResult.success(entry)
                                            : DataResult.error(() ->
                                                    "needs either \"items\" or"
                                                            + " \"attributes\""));
}
