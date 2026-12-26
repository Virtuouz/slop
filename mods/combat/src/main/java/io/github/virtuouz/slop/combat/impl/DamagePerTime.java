package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Attack;
import java.util.Collections;
import java.util.List;

/**
 * What a combo does over its time. Where the player can direct an attack, the combo is as strong as
 * what they choose.
 */
public record DamagePerTime(double damage, double time) {
    public double ratio() {
        return time <= 0 ? 0 : damage / time;
    }

    /** The combo with the choices that do most. */
    public static DamagePerTime most(List<Attack> combo) {
        return most(combo, Collections.nCopies(combo.size(), 1.0));
    }

    /**
     * @param shares the part of each attack that counts, such as one hand's
     */
    public static DamagePerTime most(List<Attack> combo, List<Double> shares) {
        return extreme(combo, shares, 1);
    }

    /** The combo with the choices that do least. */
    public static DamagePerTime least(List<Attack> combo) {
        return extreme(combo, Collections.nCopies(combo.size(), 1.0), -1);
    }

    // The best choices depend on each other: a strong but long one may be worse than a short one.
    // Each round takes what is best at the last round's ratio, and soon nothing gets better.
    private static DamagePerTime extreme(List<Attack> combo, List<Double> shares, int sign) {
        DamagePerTime best = null;
        while (true) {
            double damage = 0;
            double time = 0;
            for (int i = 0; i < combo.size(); i++) {
                Attack chosen = null;
                double most = Double.NEGATIVE_INFINITY;
                for (Attack one : combo.get(i).variants()) {
                    double gain =
                            best == null
                                    ? 0
                                    : sign * (one.damage() - best.ratio() * one.duration());
                    if (gain > most) {
                        most = gain;
                        chosen = one;
                    }
                }
                damage += shares.get(i) * chosen.damage();
                time += shares.get(i) * chosen.duration();
            }
            DamagePerTime now = new DamagePerTime(damage, time);
            if (best != null && sign * (now.ratio() - best.ratio()) <= 1.0E-12) {
                return best;
            }
            best = now;
        }
    }
}
