package io.github.virtuouz.slop.bosses.bolt;

/**
 * A bolt that strikes from the sky where a ring warned of it.
 *
 * @param look its textures, {@code textures/effect/<look>_bolt.png}, {@code _ring}, {@code _close},
 *     {@code _rim}, {@code _glow}, {@code _spark} and {@code _scorch}, and the damage type {@code
 *     slop_bosses:<look>}, which names the death
 * @param width of the ring and of what it hurts, in blocks
 * @param warnSeconds how long the ring is there before the strike
 * @param damage what it does to each inside the ring
 */
public record BoltSpec(String look, double width, double warnSeconds, double damage) {}
