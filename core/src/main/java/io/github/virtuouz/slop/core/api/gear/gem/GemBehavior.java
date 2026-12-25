package io.github.virtuouz.slop.core.api.gear.gem;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * What a gem does, with its numbers. It is only asked while its gem is at work, on the server.
 * State that has to outlast that, such as a debt, is the behavior's to keep, per player.
 */
public interface GemBehavior {
    /** The ID it was registered with. */
    ResourceLocation type();

    /** What it does, for tooltips: one component per line. */
    List<Component> describe();

    /**
     * Whether its weapon can be held in one hand. Asked on the server and in the player's game,
     * also of a gem that is not at work for anyone.
     */
    default boolean oneHanded() {
        return false;
    }

    /** The owner's own attack did damage. Damage of effects and gems doesn't count. */
    default void hit(GemContext gem, LivingEntity target, float damage) {}

    /** The owner pressed the weapon skill key. */
    default void skill(GemContext gem) {}

    /**
     * The owner is about to lose health, after armor and absorption.
     *
     * @return how much of it they lose now
     */
    default float damaged(GemContext gem, DamageSource source, float amount) {
        return amount;
    }
}
