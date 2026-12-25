package io.github.virtuouz.slop.bosses.entity;

import java.util.Set;

/** What the drawing asks of a boss, and of the further models in its arena. */
public interface Animated {
    /** Which of the kind's looks it wears. */
    String look();

    /** Which of its model's stages shows. */
    int stage();

    /** The animation playing once now, or empty. */
    String animation();

    /** Goes up each time one starts, so that the same one twice in a row plays twice. */
    int animationSerial();

    /** How fast it plays, 1 as made. */
    default float animationPace() {
        return 1;
    }

    /** An animation repeated instead of standing and walking, or empty. */
    String loop();

    /** Bones that aren't drawn now, with all on them. */
    Set<String> hiddenBones();

    default String idleAnimation() {
        return "idle";
    }

    default String walkAnimation() {
        return "walk";
    }

    default boolean isWeak() {
        return false;
    }

    default boolean isDying() {
        return false;
    }

    /** It was just hurt. */
    default boolean isFlinching() {
        return false;
    }

    /** How far the change to its second worn state is, from 0 to 1. See {@code Bula}. */
    default float wear(float partialTick) {
        return 0;
    }

    /** The instruments that are awake, a bit for each. */
    default int awake() {
        return 0;
    }

    /** How far its body has come apart into pieces that drift away, from 0 to 1. */
    default float scattered(float partialTick) {
        return 0;
    }
}
