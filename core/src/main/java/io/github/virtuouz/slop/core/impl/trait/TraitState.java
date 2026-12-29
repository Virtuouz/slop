package io.github.virtuouz.slop.core.impl.trait;

import org.jetbrains.annotations.Nullable;

/**
 * What one trait has built up for one player. It knows no player and no world: times are ticks that
 * it is told, and hits count by their share of a whole swing.
 */
final class TraitState {
    // Shares such as thirds don't add up exactly.
    private static final double TINY = 1e-6;

    private double charge;
    private long until;
    private double stored;
    private double hardest;
    // The last blow that kept something, and how much.
    @Nullable private Object blow;
    private double ofBlow;

    /**
     * Something happened. Spending comes before growing, so that an event which does both starts
     * anew.
     *
     * @param counts 1, or a hit's share
     */
    void on(Rule rule, TraitEvent event, double counts, long now) {
        if (rule.store().filter(store -> store.lost().contains(event)).isPresent()) {
            dropStored();
        }
        if (rule.charge().isEmpty()) {
            return;
        }
        Rule.Charge what = rule.charge().get();
        if (now >= until || what.lost().contains(event)) {
            charge = 0;
        }
        if (what.spent().contains(event)) {
            charge = charge - counts > TINY ? charge - counts : 0;
        }
        if (what.on().contains(event)) {
            charge = Math.min(what.most(), charge + counts);
            until = now + what.ticks();
        }
    }

    /** How full it is, from 0 to 1. */
    double level(Rule rule, long now) {
        return now >= until ? 0 : rule.charge().map(what -> charge / what.most()).orElse(0.0);
    }

    /**
     * Keeps back a part of a blow. A blow through a crowd keeps only its largest part.
     *
     * @param of equal for all hits of one blow
     * @param kept the damage that the blow did less
     * @param whole what it would have done
     */
    void keep(Rule.Store store, Object of, double kept, double whole) {
        double before = of.equals(blow) ? ofBlow : 0;
        blow = of;
        ofBlow = Math.max(before, kept);
        hardest = Math.max(hardest, whole);
        stored = Math.min(stored + ofBlow - before, store.most() * hardest);
    }

    double stored() {
        return stored;
    }

    /** How much of the most is stored, from 0 to 1. */
    double filled(Rule.Store store) {
        return hardest <= 0 ? 0 : stored / (store.most() * hardest);
    }

    /** Everything that was kept, with what the trait adds. */
    double release(Rule.Store store) {
        double released = stored * store.returns();
        dropStored();
        return released;
    }

    private void dropStored() {
        stored = 0;
        hardest = 0;
        blow = null;
        ofBlow = 0;
    }
}
