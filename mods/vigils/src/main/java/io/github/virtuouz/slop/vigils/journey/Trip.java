package io.github.virtuouz.slop.vigils.journey;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Something that a player does with their whole body until it is done or broken off, such as
 * leaving as ash. {@link Journeys} counts the time and takes care of everything that can come in
 * between; this says what it is for. One instance serves one player once.
 */
public interface Trip {
    /** Players' games draw what is registered under this name in {@code JourneyPictures}. */
    ResourceLocation picture();

    /** How long it takes, in seconds. */
    double seconds(boolean fighting);

    /** What the picture turns to, such as the fire. In the level where it begins. */
    Vec3 focus();

    /**
     * Why it can't be, or no longer, for the player to read. Asked before it begins, several times
     * a second while it lasts, and once more right before the end.
     */
    Optional<Component> hindrance(ServerPlayer player);

    /** It has begun. */
    default void begin(ServerPlayer player) {}

    /** Whether it could end now. While it can't, the player waits just before the end. */
    default boolean isReady(ServerPlayer player) {
        return true;
    }

    /** What to tell somebody who waited for that in vain. */
    default Component waited() {
        return Component.translatable("slop_vigils.why.no_land");
    }

    /** What is heard of it. */
    default TripSounds sounds() {
        return TripSounds.STONE;
    }

    /** The time is over: do what it was for. Returns why not if it came to nothing. */
    Optional<Component> end(ServerPlayer player);

    /** Whether the player comes out somewhere else, as the picture then runs backwards there. */
    default boolean leads() {
        return true;
    }

    /** What they come out of at the other end. Asked after {@link #end}. */
    default Vec3 source(ServerPlayer player) {
        return player.position();
    }

    /** However it ended. Called once if {@link #begin} was. */
    default void close(ServerPlayer player) {}
}
