package io.github.virtuouz.slop.combat.impl.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * Something that is true of a body for a time: {@code data/<pack>/slop_combat/state/<id>.json}. See
 * "States" in {@code docs/combat-engine.md}.
 *
 * @param seconds how long, or empty if it lasts as long as the move that gave it
 * @param most how high it counts
 * @param deals a factor on the damage of the holder's own attacks, once for each count
 * @param takes the same on what the holder takes
 * @param blows it ends after so many of the holder's blows that hurt, or 0 for never
 * @param hurt a state that the holder gets each time it is hurt
 * @param boss how much of {@code deals} and {@code takes} is left on a boss
 * @param effect what is drawn on the holder
 * @param stays whether it stays on its own player when the weapon leaves the hand
 * @param perGiver whether each giver has a count of their own
 */
public record StateKind(
        Optional<Double> seconds,
        int most,
        double deals,
        double takes,
        double blows,
        boolean steady,
        boolean untouchable,
        Optional<ResourceLocation> hurt,
        double boss,
        Optional<ResourceLocation> effect,
        boolean stays,
        boolean perGiver) {
    private static final Codec<String> LASTS =
            Codec.STRING.validate(text ->
                    text.equals("move")
                            ? DataResult.success(text)
                            : DataResult.error(() -> "can only be \"move\", not " + text));

    public static final Codec<StateKind> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<Read>mapCodec(i ->
                                    i.group(
                                                    DataCodecs.number("seconds", 0.05, 3600)
                                                            .optionalFieldOf("seconds")
                                                            .forGetter(Read::seconds),
                                                    DataCodecs.named("lasts", LASTS)
                                                            .optionalFieldOf("lasts")
                                                            .forGetter(Read::lasts),
                                                    DataCodecs.named(
                                                                    "most", Codec.intRange(1, 1024))
                                                            .optionalFieldOf("most", 1)
                                                            .forGetter(read -> read.kind.most),
                                                    DataCodecs.number("deals", 0, 16)
                                                            .optionalFieldOf("deals", 1.0)
                                                            .forGetter(read -> read.kind.deals),
                                                    DataCodecs.number("takes", 0, 16)
                                                            .optionalFieldOf("takes", 1.0)
                                                            .forGetter(read -> read.kind.takes),
                                                    DataCodecs.number("blows", 0, 1024)
                                                            .optionalFieldOf("blows", 0.0)
                                                            .forGetter(read -> read.kind.blows),
                                                    Codec.BOOL
                                                            .optionalFieldOf("steady", false)
                                                            .forGetter(read -> read.kind.steady),
                                                    Codec.BOOL
                                                            .optionalFieldOf("untouchable", false)
                                                            .forGetter(
                                                                    read -> read.kind.untouchable),
                                                    DataCodecs.named("hurt", ResourceLocation.CODEC)
                                                            .optionalFieldOf("hurt")
                                                            .forGetter(read -> read.kind.hurt),
                                                    DataCodecs.number("boss", 0, 1)
                                                            .optionalFieldOf("boss", 0.5)
                                                            .forGetter(read -> read.kind.boss),
                                                    DataCodecs.named(
                                                                    "effect",
                                                                    ResourceLocation.CODEC)
                                                            .optionalFieldOf("effect")
                                                            .forGetter(read -> read.kind.effect),
                                                    Codec.BOOL
                                                            .optionalFieldOf("stays", false)
                                                            .forGetter(read -> read.kind.stays),
                                                    Codec.BOOL
                                                            .optionalFieldOf("per_giver", false)
                                                            .forGetter(read -> read.kind.perGiver))
                                            .apply(i, Read::of)))
                    .codec()
                    .comapFlatMap(Read::checked, Read::new);

    /** As the file has it, where the time is one of two fields. */
    private record Read(Optional<Double> seconds, Optional<String> lasts, StateKind kind) {
        Read(StateKind kind) {
            this(
                    kind.seconds,
                    kind.seconds.isPresent() ? Optional.empty() : Optional.of("move"),
                    kind);
        }

        static Read of(
                Optional<Double> seconds,
                Optional<String> lasts,
                int most,
                double deals,
                double takes,
                double blows,
                boolean steady,
                boolean untouchable,
                Optional<ResourceLocation> hurt,
                double boss,
                Optional<ResourceLocation> effect,
                boolean stays,
                boolean perGiver) {
            return new Read(
                    seconds,
                    lasts,
                    new StateKind(
                            seconds,
                            most,
                            deals,
                            takes,
                            blows,
                            steady,
                            untouchable,
                            hurt,
                            boss,
                            effect,
                            stays,
                            perGiver));
        }

        DataResult<StateKind> checked() {
            return seconds.isPresent() == lasts.isPresent()
                    ? DataResult.error(
                            () -> "needs either seconds or \"lasts\": \"move\", and not both")
                    : DataResult.success(kind);
        }
    }

    /** How long it lasts in ticks, or -1 with its move. */
    public int ticks() {
        return seconds.map(time -> Math.max(1, (int) Math.round(time * 20))).orElse(-1);
    }
}
