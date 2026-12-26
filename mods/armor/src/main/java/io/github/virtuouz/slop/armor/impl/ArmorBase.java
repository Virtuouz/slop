package io.github.virtuouz.slop.armor.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.impl.shell.ShellMaterial;
import io.github.virtuouz.slop.core.api.gear.score.GearScore;

/**
 * The material's level times the find, before effects, gems and material trades. Keep the factor
 * too, so a smithing upgrade can apply the same find to another material.
 */
public record ArmorBase(double score, double factor) {
    static final Codec<ArmorBase> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.doubleRange(0, Double.MAX_VALUE)
                                            .fieldOf("score")
                                            .forGetter(ArmorBase::score),
                                    Codec.doubleRange(0.1, 10)
                                            .fieldOf("factor")
                                            .forGetter(ArmorBase::factor))
                            .apply(i, ArmorBase::new));

    // The same material levels in every slot.
    public static final double IRON = 1;
    public static final double DIAMOND = 2;
    public static final double NETHERITE = 3;

    public static ArmorBase of(double level, double factor) {
        return new ArmorBase(level * factor, factor);
    }

    /** One point per piece at 110% of netherite, half at 105%, in every slot. */
    double armor() {
        // Vanilla floors the suit's total. Don't lose a point to rounding at an endpoint.
        return Math.rint((score - score / factor) * 10 / NETHERITE * 1e9) / 1e9;
    }

    static double crafted(double level) {
        // One sixth of iron separates iron, diamond and netherite swords.
        return level <= IRON ? level : 1 + (level - IRON) / 6;
    }

    /**
     * The same anchors as old loot tables. Above netherite a small gain in protection is worth as
     * much to loot as a much larger gain in damage.
     */
    double strength() {
        // A stronger modded material keeps its own worth. Only the gain is a find.
        double start = Math.max(NETHERITE, score / factor);
        if (score <= start) {
            return crafted(score);
        }
        double steps = (score - start) / (NETHERITE * 0.05);
        double raised = Armor.RAISED / GearScore.IRON;
        double best = Armor.BEST / GearScore.IRON;
        return crafted(start)
                + (raised - crafted(NETHERITE)) * Math.min(1, steps)
                + (best - raised) * Math.max(0, steps - 1);
    }

    static double worth(
            double strength, double durability, ShellMaterial.Trade trade, ArmorRoll roll) {
        return GearScore.of(
                strength * trade.damage(),
                new GearScore.Extras(
                        1,
                        durability * trade.durability(),
                        1 / Math.sqrt(trade.blockLeak() * trade.blockCost()),
                        trade.armor()),
                roll.effects().size(),
                roll.gems().size());
    }

    double worth(ShellMaterial.Trade trade, ArmorRoll roll) {
        return worth(strength(), factor, trade, roll);
    }
}
