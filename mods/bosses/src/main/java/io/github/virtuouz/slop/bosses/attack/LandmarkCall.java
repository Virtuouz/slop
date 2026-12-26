package io.github.virtuouz.slop.bosses.attack;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

/**
 * What a landmark of a boss's file can start besides an attack. Hand it to {@link
 * LandmarkCalls#register}.
 *
 * @param settings reads its own settings
 * @param <S> its own settings
 */
public record LandmarkCall<S>(ResourceLocation id, Codec<S> settings, Start<S> start) {
    /** It happens now. */
    @FunctionalInterface
    public interface Start<S> {
        /**
         * No attack has hold of the boss, which is alive and neither weak nor gone.
         *
         * @return false if there was no way to, so that it is asked again a little later
         */
        boolean start(Attacks attacks, S settings);
    }

    // The settings of a landmark were read by this call's own codec.
    @SuppressWarnings("unchecked")
    boolean begin(Attacks attacks, Object own) {
        return start.start(attacks, (S) own);
    }
}
