package io.github.virtuouz.slop.bosses.attack;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

/**
 * Something about the situation that can be told as a number, such as how many players are near. A
 * boss's file says what that number does to the weight of an attack. Hand it to {@link
 * Measures#register}.
 *
 * @param <S> its own settings
 */
public final class Measure<S> {
    /** Reads the number off. */
    @FunctionalInterface
    public interface Reading<S> {
        /**
         * It must change nothing and draw no random number.
         *
         * @return NaN if there is nothing to measure, which then speaks neither for nor against
         */
        double of(Surroundings around, S settings);
    }

    private final ResourceLocation id;
    private final Codec<S> settings;
    private final Reading<S> reading;
    private boolean watches;

    /**
     * @param settings reads its settings, which stand beside {@code from}, {@code to} and {@code
     *     weight}. Every one has to have a default
     */
    public Measure(ResourceLocation id, Codec<S> settings, Reading<S> reading) {
        this.id = id;
        this.settings = settings;
        this.reading = reading;
    }

    /** It asks what players did lately, so the boss has to keep an eye on them. */
    public Measure<S> watches() {
        watches = true;
        return this;
    }

    public ResourceLocation id() {
        return id;
    }

    Codec<S> settings() {
        return settings;
    }

    boolean isWatching() {
        return watches;
    }

    // The settings of a consideration were read by this measure's own codec.
    @SuppressWarnings("unchecked")
    double of(Surroundings around, Object own) {
        return reading.of(around, (S) own);
    }
}
