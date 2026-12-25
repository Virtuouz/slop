package io.github.virtuouz.slop.core.api.gear;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** The parts of rolling that every kind of gear shares. The same random source gives the same. */
public final class GearRolls {
    private GearRolls() {}

    /** An entry of a data pack registry. */
    public record Entry<T>(ResourceLocation id, T value) {}

    /**
     * An effect a piece may get.
     *
     * @param minShare least part of the budget it takes
     * @param maxShare most part of the budget it takes
     */
    public record EffectChoice(ResourceLocation id, double minShare, double maxShare, int weight) {}

    /** Every entry that could be read, sorted so that a roll doesn't depend on loading order. */
    public static <T> List<Entry<T>> all(
            HolderLookup.Provider registries, ResourceKey<Registry<Loaded<T>>> registry) {
        return registries.lookup(registry).stream()
                .flatMap(lookup -> lookup.listElements())
                .flatMap(holder ->
                        holder.value().value().stream()
                                .map(value -> new Entry<>(holder.key().location(), value)))
                .sorted(Comparator.comparing(Entry::id))
                .toList();
    }

    /** One by weight, or none if no weight is above 0. */
    public static <T> Optional<T> pick(
            List<T> choices, ToIntFunction<T> weight, RandomSource random) {
        // Within int for any pack that isn't absurd; weights are at most a million each.
        int total = choices.stream().mapToInt(weight).sum();
        if (total <= 0) {
            return Optional.empty();
        }
        int roll = random.nextInt(total);
        for (T choice : choices) {
            roll -= weight.applyAsInt(choice);
            if (roll < 0) {
                return Optional.of(choice);
            }
        }
        return Optional.empty();
    }

    /**
     * Up to {@code count} different effects, their shares shrunk by one factor if they are over the
     * room left.
     */
    public static List<RolledEffect> effects(
            List<EffectChoice> choices, int count, double room, RandomSource random) {
        List<EffectChoice> left = new ArrayList<>(choices);
        left.sort(Comparator.comparing(EffectChoice::id));
        List<RolledEffect> rolled = new ArrayList<>();
        double sum = 0;
        while (rolled.size() < count) {
            Optional<EffectChoice> choice = pick(left, EffectChoice::weight, random);
            if (choice.isEmpty()) {
                break;
            }
            EffectChoice effect = choice.get();
            left.remove(effect);
            double share =
                    effect.minShare()
                            + random.nextDouble() * (effect.maxShare() - effect.minShare());
            sum += share;
            rolled.add(new RolledEffect(effect.id(), share));
        }
        if (sum <= room) {
            return rolled;
        }
        double factor = Math.max(0, room) / sum;
        return rolled.stream().map(e -> new RolledEffect(e.id(), e.share() * factor)).toList();
    }
}
