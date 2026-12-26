package io.github.virtuouz.slop.bosses.entity;

/** The boss for trying things out. Its attacks are those that every boss can use. */
final class PlaceholderBehavior extends BossBehavior {
    @Override
    public boolean hasFightFile() {
        return true;
    }
}
