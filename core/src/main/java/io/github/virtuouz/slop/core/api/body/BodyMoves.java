package io.github.virtuouz.slop.core.api.body;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * What a player's whole body does beyond the game's own poses, such as lying down hurt, kneeling
 * beside somebody or being held. A mod says so here, and one that can draw it asks, in players'
 * games only. Without the one nothing is drawn, without the other nobody asks: neither needs the
 * other.
 *
 * <p>It is only for looks. Slop Combat draws a movement from {@code
 * assets/<namespace>/slop_combat/body/<path>.json} of its ID; its README explains these files.
 */
public final class BodyMoves {
    /**
     * A movement.
     *
     * @param id which one
     * @param ticks how long ago it began
     * @param gone how far something runs out meanwhile, from 0 to 1. What it is, the movement knows
     * @param other who else is part of it, or null
     */
    public record Move(ResourceLocation id, double ticks, double gone, @Nullable Entity other) {
        public Move(ResourceLocation id, double ticks) {
            this(id, ticks, 0, null);
        }
    }

    /** Asked once a tick for every player in sight, so it has to be quick. */
    @FunctionalInterface
    public interface Rule {
        /** What this player's body does now, or null if this rule has nothing to say. */
        @Nullable
        Move of(Player player);
    }

    private record Ranked(ResourceLocation id, int rank, Rule rule) {}

    private static volatile List<Ranked> rules = List.of();

    private BodyMoves() {}

    /**
     * Adds a rule. If several have an answer for the same player, the highest rank wins, and among
     * equal ones the ID that comes first in the alphabet.
     *
     * @param id the rule's own. One with the same ID takes its place
     * @param rank 0 for what a player does by themselves, 100 for a state such as being down, 200
     *     for what somebody else does to them, such as a boss's grab
     */
    public static synchronized void when(ResourceLocation id, int rank, Rule rule) {
        rules =
                Stream.concat(
                                rules.stream().filter(other -> !other.id.equals(id)),
                                Stream.of(new Ranked(id, rank, rule)))
                        .sorted(
                                Comparator.comparingInt((Ranked one) -> -one.rank)
                                        .thenComparing(one -> one.id.toString()))
                        .toList();
    }

    /** What the player's body does now, or null for nothing but the game's own poses. */
    @Nullable
    public static Move of(Player player) {
        for (Ranked one : rules) {
            Move move = Guard.get(one.rule, () -> one.rule.of(player), null);
            if (move != null) {
                return move;
            }
        }
        return null;
    }
}
