package io.github.virtuouz.slop.occupations.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import java.util.List;
import net.minecraft.util.RandomSource;

/**
 * The part of the settings about what mobs with an occupation carry.
 *
 * @param dropPercent how often a piece falls from a mob that a player killed, worn. Looting adds to
 *     it as in vanilla
 * @param barePercent how many places for armor stay empty
 * @param bestScore optional ceiling on equipment scores, zero for no limit
 * @param trimPercent chance of a trim at iron score
 * @param gemPercent chance per free socket at iron score
 * @param odds how good a piece is while nobody makes finds follow the players
 */
public record GearRules(
        double dropPercent,
        double barePercent,
        double bestScore,
        List<Step> odds,
        double trimPercent,
        double gemPercent) {
    public GearRules(double dropPercent, double barePercent, double bestScore, List<Step> odds) {
        this(dropPercent, barePercent, bestScore, odds, 10, 25);
    }

    /** With this chance next to the others', a piece has a score in between. */
    public record Step(double from, double to, double chance) {
        static final Codec<Step> CODEC =
                RecordCodecBuilder.<Step>create(i ->
                                i.group(
                                                score("from").forGetter(Step::from),
                                                score("to").forGetter(Step::to),
                                                Codec.doubleRange(0, 1_000_000)
                                                        .fieldOf("chance")
                                                        .forGetter(Step::chance))
                                        .apply(i, Step::new))
                        .validate(step ->
                                step.from <= step.to
                                        ? DataResult.success(step)
                                        : DataResult.error(() -> "from is above to: " + step));

        private static MapCodec<Double> score(String name) {
            return Codec.doubleRange(0, ScoreRange.MOST).fieldOf(name);
        }
    }

    // Mostly what such mobs had before: stone, gold and iron, and seldom diamond.
    public static final GearRules DEFAULT =
            new GearRules(
                    5,
                    35,
                    0,
                    List.of(new Step(60, 90, 45), new Step(90, 108, 45), new Step(108, 120, 10)));

    static final Codec<GearRules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting(
                                                    "drop_percent",
                                                    Codec.doubleRange(0, 100),
                                                    DEFAULT.dropPercent)
                                            .forGetter(GearRules::dropPercent),
                                    Settings.setting(
                                                    "bare_percent",
                                                    Codec.doubleRange(0, 100),
                                                    DEFAULT.barePercent)
                                            .forGetter(GearRules::barePercent),
                                    Settings.setting(
                                                    "best_score",
                                                    Codec.doubleRange(0, ScoreRange.MOST),
                                                    DEFAULT.bestScore)
                                            .forGetter(GearRules::bestScore),
                                    Settings.setting(
                                                    "usual_odds",
                                                    Step.CODEC.listOf(1, 64),
                                                    DEFAULT.odds)
                                            .forGetter(GearRules::odds),
                                    Settings.setting(
                                                    "trim_percent",
                                                    Codec.doubleRange(0, 100),
                                                    DEFAULT.trimPercent)
                                            .forGetter(GearRules::trimPercent),
                                    Settings.setting(
                                                    "gem_percent",
                                                    Codec.doubleRange(0, 100),
                                                    DEFAULT.gemPercent)
                                            .forGetter(GearRules::gemPercent))
                            .apply(i, GearRules::new));

    double ceiling() {
        return bestScore == 0 ? ScoreRange.MOST : bestScore;
    }

    /** A score by the fixed odds. */
    double usual(RandomSource random) {
        double roll = random.nextDouble() * odds.stream().mapToDouble(Step::chance).sum();
        Step drawn = odds.getFirst();
        for (Step step : odds) {
            if (step.chance > 0) {
                drawn = step;
                roll -= step.chance;
                if (roll < 0) {
                    break;
                }
            }
        }
        return drawn.from + random.nextDouble() * (drawn.to - drawn.from);
    }
}
