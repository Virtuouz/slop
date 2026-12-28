package io.github.virtuouz.slop.combat.impl.move;

/** A blow's way within one tick, looked at for whoever it may meet. */
public record Swept(Run run, Graph.Blow blow, Footing footing, double from, double until) {}
