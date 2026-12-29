package io.github.virtuouz.slop.core.impl.trait;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The traits of what a player holds, or of what they wear. Changing it takes away what was built
 * up. For a while after that nothing new is gained, and the price of what was put away goes on, so
 * that jumping between weapons is never better than staying with one.
 */
final class Worn {
    /** As long as abilities wait after a change of weapons. */
    static final int WAIT = 60;

    /** One metal. */
    static final class Active {
        final ResourceLocation id;
        final Trait trait;
        final Rule rule;
        // Of the main hand's weapon or the armor, and of the off hand's in a pair.
        final double main;
        final double off;
        // For what isn't one weapon's hit: both weapons of a pair together are one whole.
        final double share;
        final TraitState state = new TraitState();

        private Active(
                ResourceLocation id,
                Trait trait,
                Rule rule,
                double main,
                double off,
                double share) {
            this.id = id;
            this.trait = trait;
            this.rule = rule;
            this.main = main;
            this.off = off;
            this.share = share;
        }

        double of(boolean offHand) {
            return offHand ? off : main;
        }
    }

    /** Changes of the factors on damage dealt, damage taken, healing and a roll's cost. */
    record Sum(double dealt, double taken, double healing, double rollCost) {
        static final Sum NONE = new Sum(0, 0, 0, 0);

        Sum plus(Sum other) {
            return new Sum(
                    dealt + other.dealt,
                    taken + other.taken,
                    healing + other.healing,
                    rollCost + other.rollCost);
        }

        /** Only what is bad for the player. */
        Sum price() {
            return new Sum(
                    Math.min(0, dealt),
                    Math.max(0, taken),
                    Math.min(0, healing),
                    Math.max(0, rollCost));
        }

        /** The worse of both in everything. */
        Sum worse(Sum other) {
            return new Sum(
                    Math.min(dealt, other.dealt),
                    Math.max(taken, other.taken),
                    Math.min(healing, other.healing),
                    Math.max(rollCost, other.rollCost));
        }
    }

    private List<Active> metals = List.of();
    // What it is, to tell a change: where it is held, which items, and of what.
    private Object what;
    private Sum before = Sum.NONE;
    private long gainsAt;

    List<Active> metals() {
        return metals;
    }

    /** Whether there is anything to do here at all. */
    boolean idle(long now) {
        return metals.isEmpty() && now >= gainsAt;
    }

    boolean gains(long now) {
        return now >= gainsAt;
    }

    /**
     * @param is equal as long as it is the same weapon or armor
     * @param off the off hand's metals in a pair, else null
     */
    void change(
            Object is,
            Map<ResourceLocation, Double> main,
            Map<ResourceLocation, Double> off,
            double part,
            Function<ResourceLocation, Optional<Trait>> traits,
            Function<Trait, Rule> rules,
            double healthLost,
            long now) {
        if (is.equals(what)) {
            return;
        }
        if (what != null) {
            Sum price = prices(false, healthLost, now).worse(prices(true, healthLost, now));
            before = gains(now) ? price : before.worse(price);
            gainsAt = now + WAIT;
        }
        what = is;
        List<Active> next = new ArrayList<>();
        List<ResourceLocation> ids = new ArrayList<>(main.keySet());
        if (off != null) {
            off.keySet().stream().filter(id -> !main.containsKey(id)).forEach(ids::add);
        }
        ids.sort(null);
        for (ResourceLocation id : ids) {
            Trait trait = traits.apply(id).orElse(null);
            if (trait != null) {
                double ofMain = main.getOrDefault(id, 0.0) * part;
                double ofOff = off == null ? 0 : off.getOrDefault(id, 0.0) * part;
                double share = off == null ? ofMain : (ofMain + ofOff) / 2;
                next.add(new Active(id, trait, rules.apply(trait), ofMain, ofOff, share));
            }
        }
        metals = List.copyOf(next);
    }

    /** For everything but a hit of one weapon of a pair. */
    Sum sum(double healthLost, long now) {
        return sum(null, healthLost, now);
    }

    /** For a hit with this hand. */
    Sum sum(boolean offHand, double healthLost, long now) {
        return sum((Boolean) offHand, healthLost, now);
    }

    private Sum sum(@Nullable Boolean offHand, double healthLost, long now) {
        if (!gains(now)) {
            return prices(offHand, healthLost, now).worse(before);
        }
        Sum sum = Sum.NONE;
        for (Active metal : metals) {
            double level = metal.state.level(metal.rule, now);
            sum = sum.plus(one(metal, offHand, level, healthLost, healthLost, level));
        }
        return sum;
    }

    /** What it costs without anything that it gains. */
    private Sum prices(@Nullable Boolean offHand, double healthLost, long now) {
        Sum sum = Sum.NONE;
        for (Active metal : metals) {
            double level = metal.state.level(metal.rule, now);
            sum = sum.plus(one(metal, offHand, 0, 0, healthLost, level).price());
        }
        return sum;
    }

    private static Sum one(
            Active metal,
            @Nullable Boolean offHand,
            double levelDealt,
            double lostDealt,
            double lostTaken,
            double levelTaken) {
        Rule rule = metal.rule;
        double kept = rule.store().map(Rule.Store::part).orElse(0.0);
        return new Sum(
                (offHand == null ? metal.share : metal.of(offHand))
                        * (rule.dealt().at(levelDealt, lostDealt) - kept),
                metal.share * rule.taken().at(levelTaken, lostTaken),
                metal.share * rule.healing(),
                metal.share * rule.rollCost());
    }

    double moreRolls(long now) {
        double rolls = 0;
        if (gains(now)) {
            for (Active metal : metals) {
                rolls += metal.share * metal.rule.moreRolls();
            }
        }
        return rolls;
    }
}
