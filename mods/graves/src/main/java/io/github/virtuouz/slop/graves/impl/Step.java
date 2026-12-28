package io.github.virtuouz.slop.graves.impl;

import java.util.function.Consumer;

/** The points between two writes to disk. Tests let the server crash at each of them. */
enum Step {
    DEATH_WRITTEN,
    DEATH_ON_PLAYER,
    DEATH_DONE,
    TAKE_WRITTEN,
    TAKE_ON_PLAYER,
    TAKE_PLAYER_SAVED,
    TAKE_DONE,
    POP_WRITTEN,
    POP_IN_WORLD,
    POP_WORLD_SAVED,
    POP_DONE,
    SAVE_WRITTEN;

    static Consumer<Step> test = step -> {};

    void reached() {
        test.accept(this);
    }
}
