package io.github.virtuouz.slop.combat.impl.move;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Whoever does a move, on the server. The engine asks and tells here and knows nothing else. */
public interface Fighter {
    LivingEntity body();

    /** Whether the move goes on. Asked every tick and again before every contact. */
    boolean able(Run run);

    /** Whether a blade may strike this at all. */
    boolean aims(Entity target);

    /**
     * A blade met somebody. Do the damage, or not: a guard and a roll are looked at here.
     *
     * @return whether it hurt
     */
    boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim);

    /** Called once, however it ended. */
    default void over(Run run, End end) {}
}
