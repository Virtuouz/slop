package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * When a card shows: {@code titles/trigger/}, in a resource pack for what a player's own game
 * notices and in a data pack for what only the server knows.
 *
 * @param on the kind of trigger
 * @param of which things of that kind
 * @param except those among them that are left out
 * @param staySeconds how long it has to last before the card shows
 * @param range how near something has to be, for kinds that look around
 * @param first the card for the first time in this world, if that differs
 * @param againAfterSeconds how long the same thing stays silent afterwards
 * @param priority decides between files that mean something equally exactly
 */
public record Trigger(
        ResourceLocation on,
        Of of,
        Of except,
        double staySeconds,
        double range,
        Optional<Either<ResourceLocation, Card>> first,
        Either<ResourceLocation, Card> card,
        double againAfterSeconds,
        int priority) {
    public static final Codec<Trigger> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC.fieldOf("on").forGetter(Trigger::on),
                                    Of.CODEC.fieldOf("of").forGetter(Trigger::of),
                                    Of.CODEC
                                            .optionalFieldOf("except", Of.NOTHING)
                                            .forGetter(Trigger::except),
                                    Codec.doubleRange(0, 600)
                                            .optionalFieldOf("stay_seconds", 0.0)
                                            .forGetter(Trigger::staySeconds),
                                    Codec.doubleRange(1, 256)
                                            .optionalFieldOf("range", 24.0)
                                            .forGetter(Trigger::range),
                                    Card.ID_OR_CARD
                                            .optionalFieldOf("first")
                                            .forGetter(Trigger::first),
                                    Card.ID_OR_CARD.fieldOf("card").forGetter(Trigger::card),
                                    Fields.SECONDS
                                            .optionalFieldOf("again_after_seconds", 300.0)
                                            .forGetter(Trigger::againAfterSeconds),
                                    Codec.INT
                                            .optionalFieldOf("priority", 0)
                                            .forGetter(Trigger::priority))
                            .apply(i, Trigger::new));

    /**
     * The trigger for one thing. One that names it beats one that names a tag, which beats one for
     * its mod, which beats one for all. Among equals the higher priority wins, then the ID that
     * sorts first.
     */
    public static Optional<Map.Entry<ResourceLocation, Trigger>> select(
            Map<ResourceLocation, Trigger> triggers,
            ResourceLocation kind,
            ResourceLocation subject,
            Predicate<ResourceLocation> hasTag) {
        record Found(Map.Entry<ResourceLocation, Trigger> entry, int level) {}
        return triggers.entrySet().stream()
                .filter(entry -> entry.getValue().on.equals(kind))
                .filter(entry -> entry.getValue().except.match(subject, hasTag) == Of.NO)
                .map(entry -> new Found(entry, entry.getValue().of.match(subject, hasTag)))
                .filter(found -> found.level > Of.NO)
                .min(
                        Comparator.comparingInt((Found found) -> -found.level)
                                .thenComparingInt(found -> -found.entry.getValue().priority)
                                .thenComparing(found -> found.entry.getKey()))
                .map(Found::entry);
    }
}
