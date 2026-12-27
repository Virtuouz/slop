package io.github.virtuouz.slop.combat.impl.move;

/**
 * What the server accepted as the movement of one tick. In between the body moves straight.
 *
 * @param tick the server's tick at whose end it stands at {@code to}
 * @param ground whether it stands on something then
 */
public record Footing(long tick, Stand from, Stand to, boolean ground) {
    /** Where it was at a moment of this tick, in the server's ticks. */
    public Stand at(double time) {
        return from.toward(to, Math.clamp(time - (tick - 1), 0.0, 1.0));
    }
}
