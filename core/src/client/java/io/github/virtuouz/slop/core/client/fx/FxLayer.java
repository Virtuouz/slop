package io.github.virtuouz.slop.core.client.fx;

/** One layer of one playing effect: what it remembers from picture to picture, and how it draws. */
public interface FxLayer {
    /** Once a tick, before the pictures of that tick. */
    default void tick(FxDraw at) {}

    /** True when the layer handles its own ground sampling. */
    default boolean projectsGround() {
        return false;
    }

    void draw(FxDraw at);

    /** The effect is over. */
    default void close() {}
}
