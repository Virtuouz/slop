package io.github.virtuouz.slop.core.api.gear.gem;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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

    /**
     * The owner attacks, whether it hits or not: swings, strikes or shoots. For one swing it may
     * come more than once, as it starts and for each enemy it strikes. Damage of effects and gems
     * is no attack.
     */
    default void attacked(GemContext gem) {}

    /** The owner pressed this gem’s numbered key or the armor skill key. */
    default void skill(GemContext gem) {}

    /**
     * Whether this gem's skill is set off by sneaking and pressing the key. While such a gem is at
     * work, that press reaches nothing else, and a press without sneaking doesn't reach it.
     */
    default boolean sneakSkill() {
        return false;
    }

    /**
     * The owner is about to lose health, after armor and absorption.
     *
     * @return how much of it they lose now
     */
    default float damaged(GemContext gem, DamageSource source, float amount) {
        return amount;
    }

    /**
     * A friend of the owner, anywhere in the same world, is about to lose health, after their own
     * armor and gems. Friends are in the same team, or both in none and haven't hurt each other for
     * a minute. While a gem answers this, no other one is asked, so what it does to its owner is
     * never passed on again.
     *
     * @return how much of it the friend loses now
     */
    default float friendDamaged(
            GemContext gem, ServerPlayer friend, DamageSource source, float amount) {
        return amount;
    }
}
