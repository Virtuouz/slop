package io.github.virtuouz.slop.combat.impl.move;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.core.api.combat.MoveDriver.Entry;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * A wish for a move, by a player's weapon, a boss or a creature. All the engine knows about them.
 *
 * @param move the ID of the graph
 * @param speed swings a second
 * @param mainLength how long the main hand's edge is, 1 as the file has it
 * @param offLength the same for the off hand
 * @param mirrored whether the main hand is the left one
 * @param from what is true of the body as the move begins, which decides the way in
 * @param held the movement keys then
 * @param entry how a creature gets into the move out of its last one
 */
public record Ask(
        ResourceLocation move,
        double speed,
        double mainLength,
        double offLength,
        boolean mirrored,
        Set<Graph.From> from,
        Steering held,
        Entry entry,
        double tempo) {
    public Ask(
            ResourceLocation move,
            double speed,
            double mainLength,
            double offLength,
            boolean mirrored,
            Set<Graph.From> from,
            Steering held,
            Entry entry) {
        this(move, speed, mainLength, offLength, mirrored, from, held, entry, 1);
    }

    public Ask(
            ResourceLocation move,
            double speed,
            double mainLength,
            double offLength,
            boolean mirrored,
            Set<Graph.From> from,
            Steering held) {
        this(move, speed, mainLength, offLength, mirrored, from, held, Entry.NONE);
    }

    public Ask {
        speed = Math.clamp(speed, 0.05, 20);
        mainLength = Math.clamp(mainLength, 0.1, 4);
        offLength = Math.clamp(offLength, 0.1, 4);
        from = Set.copyOf(from);
    }

    public double length(Graph.Side side) {
        return side == Graph.Side.OFF ? offLength : mainLength;
    }
}
