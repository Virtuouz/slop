package io.github.virtuouz.slop.fortune.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.util.RandomSource;

/** How far a find is from the players' score. Without any steps, finds don't follow it. */
public record FindOdds(List<Step> steps) {
    static final FindOdds NONE = new FindOdds(List.of());

    /** With this chance next to the others', a find is this much better, evenly in between. */
    public record Step(double from, double to, double chance) {
        static final Codec<Step> CODEC =
                RecordCodecBuilder.<Step>create(i ->
                                i.group(
                                                Codec.doubleRange(-1000, 1000)
                                                        .fieldOf("from")
                                                        .forGetter(Step::from),
                                                Codec.doubleRange(-1000, 1000)
                                                        .fieldOf("to")
                                                        .forGetter(Step::to),
                                                Codec.doubleRange(0, 1_000_000)
                                                        .fieldOf("chance")
                                                        .forGetter(Step::chance))
                                        .apply(i, Step::new))
                        .validate(step ->
                                step.from <= step.to
                                        ? DataResult.success(step)
                                        : DataResult.error(() -> "from is above to: " + step));
    }

    static final Codec<FindOdds> CODEC =
            Step.CODEC.listOf().fieldOf("finds").xmap(FindOdds::new, FindOdds::steps).codec();

    /** How much better or worse than the score one find is. */
    public double draw(RandomSource random) {
        double roll = random.nextDouble() * steps.stream().mapToDouble(Step::chance).sum();
        Step last = new Step(0, 0, 0);
        for (Step step : steps) {
            if (step.chance > 0) {
                last = step;
                roll -= step.chance;
                if (roll < 0) {
                    break;
                }
            }
        }
        return last.from + random.nextDouble() * (last.to - last.from);
    }
}
