package io.github.virtuouz.slop.combat.api;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;
import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.number;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.List;
import java.util.Optional;

/**
 * How a pair of weapons fights.
 *
 * <p>An attack's {@code damage} only says how the hits share the pair's damage: each hand's are
 * scaled so that the pair does the configured bonus over its weapons, however they are written.
 *
 * @param light the combo, each attack with the hand that strikes it
 * @param heavy the heavy attack, struck with both hands
 * @param block how the pair blocks; without it, as the main hand's weapon does
 * @param speed a factor on the average of the two attack speeds
 * @param fullCombo what a light combo earns in which every attack hits, if anything
 * @param moves what the pair does instead of all these swings, if anything
 */
public record DualStyle(
        List<Strike> light,
        Optional<Attack> heavy,
        Optional<Guard> block,
        double speed,
        double moveSpeed,
        double comboReset,
        Optional<FullCombo> fullCombo,
        Optional<Moves> moves) {
    /** One attack of the combo. */
    public record Strike(Hand hand, Attack attack) {
        public static final Codec<Strike> CODEC =
                DataCodecs.strict(
                                RecordCodecBuilder.<Strike>mapCodec(i ->
                                        i.group(
                                                        named("hand", Hand.CODEC)
                                                                .fieldOf("hand")
                                                                .forGetter(Strike::hand),
                                                        named("attack", Attack.CODEC)
                                                                .fieldOf("attack")
                                                                .forGetter(Strike::attack))
                                                .apply(i, Strike::new)))
                        .codec();
    }

    private static final Codec<List<Strike>> LIGHT =
            Strike.CODEC
                    .listOf()
                    .validate(strikes ->
                            !strikes.isEmpty() && strikes.size() <= 16
                                    ? DataResult.success(strikes)
                                    : DataResult.error(() -> "needs 1 to 16 attacks"));

    /** The style's fields, for codecs that add their own. */
    public static final MapCodec<DualStyle> FIELDS =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    named("light", LIGHT)
                                            .fieldOf("light")
                                            .forGetter(DualStyle::light),
                                    named("heavy", Attack.CODEC)
                                            .optionalFieldOf("heavy")
                                            .forGetter(DualStyle::heavy),
                                    named("block", Guard.CODEC)
                                            .optionalFieldOf("block")
                                            .forGetter(DualStyle::block),
                                    number("speed", 0.25, 4)
                                            .optionalFieldOf("speed", 1.0)
                                            .forGetter(DualStyle::speed),
                                    number("move_speed", 0, 1)
                                            .optionalFieldOf("move_speed", 0.6)
                                            .forGetter(DualStyle::moveSpeed),
                                    number("combo_reset", 0, 10)
                                            .optionalFieldOf("combo_reset", 1.0)
                                            .forGetter(DualStyle::comboReset),
                                    named("full_combo", FullCombo.CODEC)
                                            .optionalFieldOf("full_combo")
                                            .forGetter(DualStyle::fullCombo),
                                    named("moves", Moves.CODEC)
                                            .optionalFieldOf("moves")
                                            .forGetter(DualStyle::moves))
                            .apply(i, DualStyle::new));

    public static final Codec<DualStyle> CODEC = DataCodecs.strict(FIELDS).codec();

    public DualStyle {
        light = List.copyOf(light);
    }

    public DualStyle(
            List<Strike> light,
            Optional<Attack> heavy,
            Optional<Guard> block,
            double speed,
            double moveSpeed,
            double comboReset) {
        this(light, heavy, block, speed, moveSpeed, comboReset, Optional.empty());
    }

    public DualStyle(
            List<Strike> light,
            Optional<Attack> heavy,
            Optional<Guard> block,
            double speed,
            double moveSpeed,
            double comboReset,
            Optional<FullCombo> fullCombo) {
        this(light, heavy, block, speed, moveSpeed, comboReset, fullCombo, Optional.empty());
    }

    /**
     * Without a file: the two weapons' own attacks, woven together. Moves aren't: they are made for
     * one weapon.
     */
    public static DualStyle guess(Moveset main, Moveset off) {
        return new DualStyle(
                List.of(
                        new Strike(Hand.MAIN, at(main, 0)),
                        new Strike(Hand.OFF, at(off, 0)),
                        new Strike(Hand.MAIN, at(main, 1)),
                        new Strike(Hand.OFF, at(off, 1)),
                        new Strike(Hand.BOTH, at(main, 2))),
                main.heavy(),
                Optional.empty(),
                1,
                (main.moveSpeed() + off.moveSpeed()) / 2,
                main.comboReset(),
                main.fullCombo());
    }

    private static Attack at(Moveset moveset, int step) {
        return moveset.light().get(step % moveset.light().size());
    }
}
