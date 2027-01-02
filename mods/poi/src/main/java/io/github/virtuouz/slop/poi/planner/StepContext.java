package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/** What one step can see and write. It can only touch what the step said it would. */
public final class StepContext {
    private final Recipe recipe;
    private final Site site;
    private final long seed;
    private final int attempt;
    private final Step step;
    private final Map<Key<?>, Object> values;

    StepContext(
            Recipe recipe,
            Site site,
            long seed,
            int attempt,
            Step step,
            Map<Key<?>, Object> values) {
        this.recipe = recipe;
        this.site = site;
        this.seed = seed;
        this.attempt = attempt;
        this.step = step;
        this.values = new HashMap<>(values);
    }

    public Recipe recipe() {
        return recipe;
    }

    public Site site() {
        return site;
    }

    /** The yards and walls between the buildings, if a step before this one made any. */
    @SuppressWarnings("unchecked") // put stores only the key's type
    public Optional<Grounds> grounds() {
        return (Optional<Grounds>) values.getOrDefault(Key.GROUNDS, Optional.empty());
    }

    /** How often this place was tried before. */
    public int attempt() {
        return attempt;
    }

    /** New random numbers for this step and attempt. Ask once and keep it. */
    public Random random() {
        return new Random(mix(mix(mix(seed) ^ step.name().hashCode()) ^ attempt));
    }

    /** Like {@link #random}, but the same in every attempt. */
    public Random steadyRandom() {
        return new Random(mix(mix(seed) ^ step.name().hashCode()));
    }

    @SuppressWarnings("unchecked") // put stores only the key's type
    public <T> T get(Key<T> key) {
        if (!step.inputs().contains(key)) {
            throw new IllegalStateException(step.name() + " doesn't list the input " + key.name());
        }
        return (T) values.get(key);
    }

    public <T> void put(Key<T> key, T value) {
        if (!step.outputs().contains(key)) {
            throw new IllegalStateException(step.name() + " doesn't list the output " + key.name());
        }
        values.put(key, value);
    }

    Map<Key<?>, Object> values() {
        return values;
    }

    /** SplitMix64's mixing, so that seeds next to each other give unrelated numbers. */
    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
