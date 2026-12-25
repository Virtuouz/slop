package io.github.virtuouz.slop.core.api.gear.effect;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Optional;

/** A number in an action: fixed, or {@code "$strength"}, what the weapon's share pays for. */
public record Amount(Optional<Double> fixed) {
    public static final Amount STRENGTH = new Amount(Optional.empty());

    public static final Codec<Amount> CODEC =
            Codec.either(Codec.STRING, Codec.DOUBLE)
                    .comapFlatMap(
                            either -> either.map(Amount::named, Amount::number),
                            amount ->
                                    amount.fixed
                                            .<Either<String, Double>>map(Either::right)
                                            .orElseGet(() -> Either.left("$strength")));

    public static Amount of(double value) {
        return new Amount(Optional.of(value));
    }

    public double get(double strength) {
        return fixed.orElse(strength);
    }

    private static DataResult<Amount> named(String name) {
        return name.equals("$strength")
                ? DataResult.success(STRENGTH)
                : DataResult.error(() -> "amount: not a number or \"$strength\": " + name);
    }

    private static DataResult<Amount> number(double value) {
        return Double.isFinite(value) && value >= 0
                ? DataResult.success(of(value))
                : DataResult.error(() -> "amount: must be a finite number of at least 0: " + value);
    }
}
