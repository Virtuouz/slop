package io.github.virtuouz.slop.magic.api;

import net.minecraft.world.phys.Vec3;

/**
 * Something that a spell puts into the world for a while, with an owner, an end and perhaps health.
 * It is no block, so nothing is left of it in the saved world. A player has one of each spell and
 * {@value #MOST} in all: the oldest goes. Start it as any other {@link Running}.
 */
public abstract class Standing implements Running {
    public static final int MOST = 3;

    protected final Cast cast;
    protected final Vec3 at;
    private final int ticks;
    private final double toughness;
    private double health;
    private int age;

    /**
     * @param toughness the damage it can take, or 0 if none ends it
     */
    protected Standing(Cast cast, Vec3 at, int ticks, double toughness) {
        this.cast = cast;
        this.at = at;
        this.ticks = ticks;
        this.toughness = toughness;
        health = toughness;
    }

    public final Cast cast() {
        return cast;
    }

    /** Ticks since it was put there. */
    protected final int age() {
        return age;
    }

    /** From 1, unhurt, to 0. */
    protected final double wholeness() {
        return toughness > 0 ? Math.max(0, health / toughness) : 1;
    }

    /** Something struck it. */
    public final void strike(double damage) {
        if (toughness > 0 && damage > 0) {
            health -= damage;
        }
    }

    @Override
    public final boolean tick() {
        if (age >= ticks || toughness > 0 && health <= 0) {
            return false;
        }
        stand();
        age++;
        return true;
    }

    /** Once a tick, as long as it stands. */
    protected abstract void stand();
}
