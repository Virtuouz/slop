package io.github.virtuouz.slop.magic.api;

import io.github.virtuouz.slop.core.api.effect.Shape;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One building block of spells. Some find whom or where and run the actions inside them, others do
 * something. All but {@link #run} says what the action is like, for the checks when a file is read,
 * the preview and the balance.
 */
public interface SpellAction {
    /** The ID it was registered with. */
    ResourceLocation type();

    /** Does it, on the server. */
    void run(Cast cast);

    /** Whether it does nothing without {@link Cast#target}, so that it has to be inside another. */
    default boolean needsTarget() {
        return false;
    }

    /** Which sorts of its own numbers it asks {@link Cast#grown} about. */
    default Set<Grows> grows() {
        return Set.of();
    }

    /** The actions inside this one. */
    default List<SpellAction> inside() {
        return List.of();
    }

    /** On how many at once it runs those, at most. */
    default int targets() {
        return 1;
    }

    /**
     * How many blows it does to one enemy if all goes well, for the balance check.
     *
     * @param shots blows a second of the basic shots, for what changes those
     */
    default double blows(Grown grown, double shots) {
        return 0;
    }

    /** Seconds the casting hand stays busy after release, for the balance check. */
    default double channelSeconds(Grown grown) {
        return 0;
    }

    /**
     * What keeps it from working at the place the caster aims at, for them to read. If anything
     * does, the spell stays in the hand. Asked by the server and in the player's game.
     */
    default Optional<Component> obstacle(Level level, Vec3 place) {
        return Optional.empty();
    }

    /** What the caster sees of it on the ground while they aim. In the player's game. */
    default List<Shape> outline(Vec3 place, Vec3 ahead, Grown grown) {
        return List.of();
    }

    /** All of them, one after the other. */
    static void runAll(List<SpellAction> actions, Cast cast) {
        for (SpellAction action : actions) {
            action.run(cast);
        }
    }

    static double blows(List<SpellAction> actions, Grown grown, double shots) {
        return actions.stream().mapToDouble(action -> action.blows(grown, shots)).sum();
    }
}
