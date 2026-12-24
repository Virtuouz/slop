package io.github.virtuouz.slop.bosses.entity;

/**
 * A further hitbox of a boss, for what its own box doesn't cover. Distances are in blocks at scale
 * 1: to the boss's right, up from its feet and ahead as it faces, to the middle of the part's
 * underside.
 */
public record PartSpec(
        String name, double right, double up, double ahead, float width, float height) {}
