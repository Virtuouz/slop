package io.github.virtuouz.slop.magic.api;

/**
 * What a spell leaves running, such as a shot in flight. It ends by itself when the caster dies,
 * leaves the game or the dimension, or when the server stops. Start one with {@link Spells#start}.
 */
@FunctionalInterface
public interface Running {
    /** Once a tick. Returns whether it goes on. */
    boolean tick();

    /** It is over, for whatever reason. Not called when the server stops. */
    default void end() {}
}
