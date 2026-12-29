package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword.Kind;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword.Trait;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** The dice. Knows nothing about the world, so it can be tested on its own. */
public final class AffixRoller {
    private final AffixConfig config;
    private final RandomSource random;

    public AffixRoller(AffixConfig config, RandomSource random) {
        this.config = config;
        this.random = random;
    }

    /** Rolls a tier. One above {@code highest} becomes {@code highest}. */
    public Tier rollTier(Tier highest) {
        return rollTier(highest, 1);
    }

    /** Keep the tiers in proportion even when the biome makes every mob an elite. */
    public Tier rollTier(Tier highest, double factor) {
        return rollTier(highest, factor, tier -> 1);
    }

    /**
     * The same with a further factor on each tier's chance, such as for well-equipped players
     * nearby. Factors rather than chances, so that a server's own settings keep their proportions.
     */
    public Tier rollTier(Tier highest, double factor, ToDoubleFunction<Tier> each) {
        return draw(highest, factor, each, false, 0, DoubleUnaryOperator.identity()).tier();
    }

    public record Draw(Tier tier, boolean occupied) {}

    /** Keep the tier that was rolled. Above half, thin every tier in the same proportion. */
    public Draw draw(
            Tier highest,
            double factor,
            ToDoubleFunction<Tier> each,
            boolean paired,
            double placeShare,
            DoubleUnaryOperator spread) {
        if (factor == 0)
            return new Draw(
                    Tier.NONE,
                    paired && placeShare > 0 && random.nextDouble() < Math.min(0.5, placeShare));
        double total = 0;
        for (Tier tier : Tier.values()) {
            total += config.tiers().chance(tier) * each.applyAsDouble(tier);
        }
        double range = Math.max(100 / factor, total);
        double roll = spread.applyAsDouble(random.nextDouble()) * range;
        if (paired) {
            if (total > range / 2) {
                if (roll >= total || random.nextDouble() * total >= range / 2)
                    return new Draw(Tier.NONE, true);
            } else if (roll >= total) {
                // Keep at least the old share of trades in a place, up to half of all spawns.
                double trades = Math.max(total, (range - total) * placeShare);
                return new Draw(Tier.NONE, roll < total + Math.min(range / 2, trades));
            }
        }
        for (Tier tier : Tier.values()) {
            roll -= config.tiers().chance(tier) * each.applyAsDouble(tier);
            if (roll < 0) {
                return new Draw(tier.compareTo(highest) > 0 ? highest : tier, false);
            }
        }
        return new Draw(Tier.NONE, false);
    }

    public List<Keyword> rollKeywords(Tier tier, ResourceLocation mob, boolean summoned) {
        List<Keyword> chosen = new ArrayList<>();
        if (tier.isMiniboss()) {
            pick(Kind.MINIBOSS_PREFIX, mob, chosen).ifPresent(chosen::add);
            rollEnding(mob, chosen).ifPresent(chosen::add);
        }
        int slots = abilitySlots(tier);
        int abilities = 0;
        // Called and split mobs never have abilities.
        while (!summoned && abilities < slots) {
            Optional<Keyword> ability = pickAbility(tier, mob, chosen);
            if (ability.isEmpty()) {
                break;
            }
            chosen.add(ability.get());
            abilities++;
        }
        // A slot that no ability fills gets one more keyword instead.
        int count = rollCount(tier) + slots - abilities;
        for (int slot = 0; slot < count; slot++) {
            List<Keyword> specific = new ArrayList<>();
            List<Keyword> universal = new ArrayList<>();
            for (Keyword keyword : Keywords.all()) {
                if ((keyword.kind() == Kind.PREFIX || keyword.kind() == Kind.SUFFIX)
                        && canRoll(keyword, mob, tier, summoned)
                        && fits(keyword, chosen)) {
                    (keyword.isSpecific() ? specific : universal).add(keyword);
                }
            }
            boolean useSpecific =
                    !specific.isEmpty() && random.nextDouble() < config.specificKeywordChance();
            pick(useSpecific || universal.isEmpty() ? specific : universal).ifPresent(chosen::add);
        }
        return chosen;
    }

    private Optional<Keyword> pickAbility(Tier tier, ResourceLocation mob, List<Keyword> others) {
        return pick(
                Keywords.all().stream()
                        .filter(k -> k.kind() == Kind.ABILITY && k.abilityTier() == tier)
                        .filter(k -> k.worksOn(mob) && enabled(k) && fits(k, others))
                        .toList());
    }

    /** The mob's own title if it has one, otherwise a universal miniboss suffix. */
    public Optional<Keyword> rollEnding(ResourceLocation mob, List<Keyword> others) {
        List<Keyword> titles =
                Keywords.all().stream()
                        .filter(k -> k.kind() == Kind.MINIBOSS_ENDING && k.isSpecific())
                        .filter(k -> k.worksOn(mob) && enabled(k) && fits(k, others))
                        .toList();
        return titles.isEmpty() ? pick(Kind.MINIBOSS_ENDING, mob, others) : pick(titles);
    }

    private int abilitySlots(Tier tier) {
        return tier == Tier.NONE || tier.isMiniboss()
                ? 0
                : config.tiers().normal(tier).abilitySlots();
    }

    private int rollCount(Tier tier) {
        if (tier == Tier.NONE) {
            return 0;
        }
        if (!tier.isMiniboss()) {
            return config.tiers().normal(tier).keywords();
        }
        List<Double> weights = config.tiers().miniboss(tier).keywordWeights();
        return pickIndex(weights);
    }

    private Optional<Keyword> pick(Kind kind, ResourceLocation mob, List<Keyword> others) {
        return pick(
                Keywords.all().stream()
                        .filter(k -> k.kind() == kind && !k.isSpecific())
                        .filter(k -> k.worksOn(mob) && enabled(k) && fits(k, others))
                        .toList());
    }

    private Optional<Keyword> pick(List<Keyword> from) {
        if (from.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(
                from.get(pickIndex(from.stream().map(k -> config.keyword(k).weight()).toList())));
    }

    private int pickIndex(List<Double> weights) {
        double roll = random.nextDouble() * weights.stream().mapToDouble(d -> d).sum();
        int last = 0;
        for (int index = 0; index < weights.size(); index++) {
            if (weights.get(index) <= 0) {
                continue;
            }
            last = index;
            roll -= weights.get(index);
            if (roll < 0) {
                break;
            }
        }
        return last;
    }

    private boolean enabled(Keyword keyword) {
        return config.keyword(keyword).enabled();
    }

    private boolean canRoll(Keyword keyword, ResourceLocation mob, Tier tier, boolean summoned) {
        return enabled(keyword)
                && keyword.worksOn(mob)
                && !(summoned && (keyword.has(Trait.SUMMONS) || keyword.has(Trait.ON_DEATH)))
                && !(tier.isMiniboss() && keyword.has(Trait.ONLY_FIXED_STATS));
    }

    private static boolean fits(Keyword keyword, List<Keyword> others) {
        return others.stream().noneMatch(other -> Keywords.conflict(keyword, other));
    }
}
