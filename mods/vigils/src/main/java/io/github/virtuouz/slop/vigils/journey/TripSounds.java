package io.github.virtuouz.slop.vigils.journey;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * What is heard of a {@link Trip}.
 *
 * @param step once a second, a little higher each time
 * @param hit a blow set it back
 * @param stopped broken off
 * @param left where they were
 * @param came where they come out
 */
public record TripSounds(One step, One hit, One stopped, One left, One came) {
    public record One(SoundEvent what, float volume, float pitch) {}

    public static final TripSounds STONE =
            new TripSounds(
                    new One(SoundEvents.POINTED_DRIPSTONE_LAND, 0.35F, 0.5F),
                    new One(SoundEvents.DEEPSLATE_BREAK, 1, 0.7F),
                    new One(SoundEvents.STONE_BREAK, 0.8F, 0.7F),
                    new One(SoundEvents.FIRE_EXTINGUISH, 0.6F, 0.6F),
                    new One(SoundEvents.FIRECHARGE_USE, 0.4F, 0.6F));

    public static final TripSounds WATER =
            new TripSounds(
                    new One(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON, 0.9F, 0.5F),
                    new One(SoundEvents.PLAYER_SPLASH, 0.7F, 0.6F),
                    new One(SoundEvents.AMBIENT_UNDERWATER_EXIT, 0.5F, 0.7F),
                    new One(SoundEvents.AMBIENT_UNDERWATER_ENTER, 0.8F, 0.6F),
                    new One(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.5F, 0.6F));
}
