package io.github.virtuouz.slop.core.api.gear.effect;

import io.github.virtuouz.slop.core.impl.gear.EffectEngine;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** For mods with their own triggers and actions. Everything here happens on the server. */
public final class Effects {
    /** Before an effect acts. If a listener returns false, it doesn't. */
    public static final Event<Before> BEFORE =
            EventFactory.createArrayBacked(
                    Before.class,
                    listeners ->
                            context -> {
                                for (Before listener : listeners) {
                                    if (!listener.allow(context)) {
                                        return false;
                                    }
                                }
                                return true;
                            });

    private Effects() {}

    /**
     * Sets off the effects of the weapon in the player's main hand that wait for this event. Does
     * nothing while an effect acts, so effects never set off effects.
     *
     * @param target the enemy, or null
     */
    public static void fire(ResourceLocation event, ServerPlayer owner, LivingEntity target) {
        EffectEngine.fire(event, owner, target);
    }

    /**
     * Whether an effect of this player may harm the target: never villagers or the owner's pets,
     * and other players only where PvP allows it.
     */
    public static boolean mayHarm(ServerPlayer owner, LivingEntity target) {
        return Harm.allowed(owner, target);
    }

    /** Whether this is a boss: a vanilla one, or a mob that a mod gave a stagger bar. */
    public static boolean isBoss(LivingEntity target) {
        return Harm.isBoss(target);
    }

    /**
     * Damage of an effect. It counts as the owner's, ignores armor and hit protection, doesn't push
     * and sets off no effect. Does nothing to targets that may not be harmed.
     */
    public static void damage(ServerPlayer owner, LivingEntity target, float amount) {
        EffectEngine.damage(owner, target, amount);
    }

    @FunctionalInterface
    public interface Before {
        boolean allow(EffectContext context);
    }
}
