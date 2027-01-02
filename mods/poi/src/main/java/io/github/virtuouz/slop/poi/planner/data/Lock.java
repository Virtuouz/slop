package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * The {@code key} of a place: one item that opens its locked doors and its vaults. Every place of
 * the same file has the same key, so that one found here opens the vault of another.
 *
 * @param name what it is called
 * @param lore a line below that
 * @param item what it is, as players need no mod to see it
 * @param held where it may be, with weights; see {@link #WAYS}
 */
public record Lock(String name, Optional<String> lore, String item, List<Weighted> held) {
    public static final String CHEST = "slop_poi:chest";
    public static final String GUARD = "slop_poi:guard";
    public static final String CAPTIVE = "slop_poi:captive";
    public static final String FRAME = "slop_poi:frame";

    /**
     * In a container, carried by a guard who drops it, sold by a captive, or hanging where a piece
     * has a place for it.
     */
    public static final List<String> WAYS = List.of(CHEST, GUARD, CAPTIVE, FRAME);

    private static final List<Weighted> ALL =
            WAYS.stream().map(way -> new Weighted(way, 1)).toList();

    public static final Codec<Lock> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(Codec.STRING, "name")
                                                    .forGetter(Lock::name),
                                            Fields.named(Codec.STRING, "lore")
                                                    .optionalFieldOf("lore")
                                                    .forGetter(Lock::lore),
                                            Fields.optional(
                                                            Fields.ID,
                                                            "item",
                                                            "minecraft:trial_key")
                                                    .forGetter(Lock::item),
                                            Fields.optional(Checks.choices(), "held", ALL)
                                                    .forGetter(Lock::held))
                                    .apply(instance, Lock::new)));

    public Lock {
        held = List.copyOf(held);
    }
}
