package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;
import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.List;
import java.util.Optional;

/**
 * How a kind of weapon fights: {@code data/<pack>/slop_combat/moveset/<name>.json}.
 *
 * @param twoHanded whether it takes both hands
 * @param moveSpeed the attacker's speed while swinging, as a part of the normal one
 * @param light the combo of light attacks, in order
 * @param heavy the heavy attack, if it has one
 * @param block how it blocks, if it can
 * @param comboReset how long after a swing the next one still continues the combo, where 1 is one
 *     swing at the weapon's attack speed
 * @param grip how much of the grip attribute holding it in one hand of a pair takes, if it is
 *     two-handed
 */
public record Moveset(
        boolean twoHanded,
        double moveSpeed,
        List<Attack> light,
        Optional<Attack> heavy,
        Optional<Guard> block,
        double comboReset,
        double grip) {
    /** How far a light combo's damage per time may be from single swings. */
    public static final double BALANCE_TOLERANCE = 0.02;

    // Not listOf(1, 16): that reports a wrong attack only as a list that is too short.
    private static final Codec<List<Attack>> LIGHT =
            Attack.CODEC
                    .listOf()
                    .validate(attacks ->
                            !attacks.isEmpty() && attacks.size() <= 16
                                    ? DataResult.success(attacks)
                                    : DataResult.error(() -> "needs 1 to 16 attacks"));

    public static final Codec<Moveset> CODEC =
            DataCodecs.strict(
                            RecordCodecBuilder.<Moveset>mapCodec(i ->
                                    i.group(
                                                    Codec.BOOL
                                                            .optionalFieldOf("two_handed", false)
                                                            .forGetter(Moveset::twoHanded),
                                                    number("move_speed", 0, 1)
                                                            .optionalFieldOf("move_speed", 0.6)
                                                            .forGetter(Moveset::moveSpeed),
                                                    named("light", LIGHT)
                                                            .fieldOf("light")
                                                            .forGetter(Moveset::light),
                                                    named("heavy", Attack.CODEC)
                                                            .optionalFieldOf("heavy")
                                                            .forGetter(Moveset::heavy),
                                                    named("block", Guard.CODEC)
                                                            .optionalFieldOf("block")
                                                            .forGetter(Moveset::block),
                                                    number("combo_reset", 0, 10)
                                                            .optionalFieldOf("combo_reset", 1.0)
                                                            .forGetter(Moveset::comboReset),
                                                    number("grip", 0, 1024)
                                                            .optionalFieldOf("grip", 1.0)
                                                            .forGetter(Moveset::grip))
                                            .apply(i, Moveset::new)))
                    .codec();

    public Moveset {
        light = List.copyOf(light);
    }

    public Moveset(
            boolean twoHanded,
            double moveSpeed,
            List<Attack> light,
            Optional<Attack> heavy,
            Optional<Guard> block,
            double comboReset) {
        this(twoHanded, moveSpeed, light, heavy, block, comboReset, 1);
    }

    /** The same weapon, held in one hand or in both. */
    public Moveset withTwoHanded(boolean both) {
        return both == twoHanded
                ? this
                : new Moveset(both, moveSpeed, light, heavy, block, comboReset, grip);
    }

    /** The light combo's damage per time, where single swings are 1. */
    public double comboDamagePerTime() {
        return light.stream().mapToDouble(Attack::damage).sum()
                / light.stream().mapToDouble(Attack::duration).sum();
    }

    /**
     * A balanced combo does as much damage over time as single swings, so a moveset never changes
     * how strong a weapon is.
     */
    public boolean balanced() {
        // The tiny extra keeps a combo of exactly 0.98 or 1.02 inside, despite rounding.
        return Math.abs(comboDamagePerTime() - 1) <= BALANCE_TOLERANCE + 1.0E-9;
    }
}
