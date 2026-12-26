package io.github.virtuouz.slop.downed.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Somebody who is down. It is on the player and saved with them. */
final class DownState {
    static final Codec<DownState> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Cause.CODEC.fieldOf("cause").forGetter(state -> state.cause),
                                    Codec.DOUBLE.fieldOf("bleeds").forGetter(state -> state.bleeds),
                                    Codec.FLOAT.fieldOf("health").forGetter(state -> state.health),
                                    Codec.LONG.fieldOf("bled").forGetter(state -> state.bled))
                            .apply(i, DownState::new));

    /**
     * When somebody last went down, in the server's time, and how many times in a row before that.
     */
    record Before(long at, int times) {
        static final Codec<Before> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.LONG.fieldOf("at").forGetter(Before::at),
                                        Codec.INT.fieldOf("times").forGetter(Before::times))
                                .apply(i, Before::new));
    }

    /** Somebody getting them up. */
    static final class Try {
        final ResourceLocation way;
        // Everyone who does it now, and when each last said so. Together they are no faster.
        final Map<UUID, Integer> helpers = new LinkedHashMap<>();
        final Map<UUID, ItemStack> with = new LinkedHashMap<>();
        int ticks;
        int whole;

        /**
         * Until when somebody else has surely helped, in the server's time, or below 0 if nobody
         * else does. The bleeding stands still until then. What comes after counts as bleeding
         * unless they go on, so that tapping the key gains nothing.
         */
        long helpedUntil = -1;

        Try(ResourceLocation way) {
            this.way = way;
        }
    }

    final Cause cause;

    /** Points of health a second. */
    final double bleeds;

    /** What they had left at the end of the last tick, for the file. */
    float health;

    /** When they last bled, in the server's time, which stands still while the server does. */
    long bled;

    @Nullable Try now;

    DownState(Cause cause, double bleeds, float health, long bled) {
        this.cause = cause;
        this.bleeds = bleeds;
        this.health = health;
        this.bled = bled;
    }
}
