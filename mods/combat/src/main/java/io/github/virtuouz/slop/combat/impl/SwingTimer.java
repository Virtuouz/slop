package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * When the next swing may start and which part of the combo it is. The server's decides, the
 * player's game keeps one of its own so that it can play a swing at once.
 *
 * <p>Swings are often not a whole number of ticks long, such as 12.5 for a sword. The end of each
 * is kept as a fraction, so that they alternate between 12 and 13 and the average stays exact.
 */
public final class SwingTimer {
    /** Faster items than this are treated as this fast, in ticks a swing. */
    public static final double SHORTEST = 2;

    private static final double EPSILON = 1.0E-6;

    /**
     * A swing this many ticks after the last one ended still counts from that end. So a message
     * that arrives late doesn't get the next one, on time again, refused. It gains no speed: each
     * swing still moves the end by its whole length.
     */
    private static final double LATE = 3;

    private double freeAt = -1.0E9;
    private double comboUntil = -1.0E9;
    private ResourceLocation moveset;
    private int next;

    /**
     * @param step the attack's place in the light combo, from 0
     * @param way which of the attack's choices it is, if it has any
     * @param attack what the attack is by that choice
     * @param length how long the swing takes, in ticks
     */
    public record Swing(int step, StepWay way, Attack attack, double length) {}

    public static double length(Attack attack, double attackSpeed) {
        return Math.max(SHORTEST, attack.duration() * 20 / Math.max(attackSpeed, 0.01));
    }

    public boolean free(long now, double tolerance) {
        return now >= freeAt - tolerance - EPSILON;
    }

    /** When the last swing's time is over. */
    public double freeAt() {
        return freeAt;
    }

    /** The place in the combo of a light attack that started now. */
    public int nextStep(long now, ResourceLocation id, Moveset weapon) {
        return (id.equals(moveset) && now <= comboUntil + EPSILON ? next : 0)
                % weapon.light().size();
    }

    /** Whether the next light attack would still go on with the combo, not begin it anew. */
    boolean going(long now) {
        return moveset != null && now <= comboUntil + EPSILON;
    }

    /** Starts a light attack without a direction. */
    public Optional<Swing> start(
            long now, double tolerance, ResourceLocation id, Moveset weapon, double attackSpeed) {
        return start(now, tolerance, id, weapon, attackSpeed, Steering.NONE);
    }

    /**
     * Starts a light attack, or returns empty if the last swing hasn't ended.
     *
     * @param tolerance how many ticks too early a swing may start
     * @param held the movement keys held now
     */
    public Optional<Swing> start(
            long now,
            double tolerance,
            ResourceLocation id,
            Moveset weapon,
            double attackSpeed,
            Steering held) {
        if (!free(now, tolerance)) {
            return Optional.empty();
        }
        int step = nextStep(now, id, weapon);
        StepWay way = weapon.light().get(step).choose(held);
        Attack attack = weapon.light().get(step).toward(way);
        double length = length(attack, attackSpeed);
        moveset = id;
        next = step + 1;
        take(now, length);
        comboUntil = freeAt + weapon.comboReset() * 20 / Math.max(attackSpeed, 0.01);
        return Optional.of(new Swing(step, way, attack, length));
    }

    /** Starts the heavy attack without a direction. */
    public Optional<Swing> startHeavy(
            long now, double tolerance, Moveset weapon, double attackSpeed) {
        return startHeavy(now, tolerance, weapon, attackSpeed, Steering.NONE);
    }

    /**
     * Starts the heavy attack, or returns empty if the last swing hasn't ended or there is none. It
     * ends the combo.
     */
    public Optional<Swing> startHeavy(
            long now, double tolerance, Moveset weapon, double attackSpeed, Steering held) {
        if (!free(now, tolerance) || weapon.heavy().isEmpty()) {
            return Optional.empty();
        }
        StepWay way = weapon.heavy().get().choose(held);
        Attack attack = weapon.heavy().get().toward(way);
        double length = length(attack, attackSpeed);
        take(now, length);
        resetCombo();
        return Optional.of(new Swing(0, way, attack, length));
    }

    private void take(long now, double length) {
        freeAt = (now - freeAt <= LATE ? freeAt : now) + length;
    }

    /**
     * Takes the server's word on the last swing: its place in the combo, and that it takes {@code
     * longer} ticks more than this timer thought.
     */
    public void correct(int step, double longer) {
        next = step + 1;
        freeAt += longer;
        comboUntil += longer;
    }

    /** The running swing was called off: the next one may start, and starts the combo anew. */
    public void cancel() {
        freeAt = -1.0E9;
        resetCombo();
    }

    /** The next swing starts the combo anew. The wait for the running swing stays. */
    public void resetCombo() {
        moveset = null;
    }
}
