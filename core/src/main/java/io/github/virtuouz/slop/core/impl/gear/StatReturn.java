package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Vanilla cuts health down to the new most when a health boost goes. Changing gear for a moment
 * mustn't cost health, so what was cut is given back if the boost returns soon.
 */
final class StatReturn {
    private static final int TICKS = 60;
    // By the entity, so a new one after death starts over.
    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();

    private StatReturn() {}

    private static final class State {
        private double bonus;
        private float health;
        private float cut;
        private int until;
    }

    static void tick(ServerPlayer player) {
        double bonus = bonus(player);
        State state = STATES.get(player);
        if (state == null) {
            if (bonus == 0) {
                return;
            }
            state = new State();
            STATES.put(player, state);
        }
        int now = player.server.getTickCount();
        if (now >= state.until) {
            state.cut = 0;
        }
        if (!player.isAlive()) {
            state.cut = 0;
        } else if (Downed.is(player)) {
            // Health of its own, which has nothing to do with what gear gives.
            state.cut = 0;
        } else if (bonus < state.bonus && state.health > player.getMaxHealth()) {
            if (state.cut == 0) {
                state.until = now + TICKS;
            }
            state.cut += state.health - player.getMaxHealth();
        } else if (bonus > state.bonus && state.cut > 0) {
            float back = Math.min(state.cut, player.getMaxHealth() - player.getHealth());
            if (back > 0) {
                player.setHealth(player.getHealth() + back);
                state.cut -= back;
            }
        }
        state.bonus = bonus;
        state.health = player.getHealth();
    }

    /** The health that gear gives the player now. */
    private static double bonus(ServerPlayer player) {
        AttributeInstance health = player.getAttribute(Attributes.MAX_HEALTH);
        double sum = 0;
        if (health != null) {
            for (AttributeModifier modifier : health.getModifiers()) {
                if (modifier.id().getNamespace().equals(EffectTypes.NAMESPACE)) {
                    sum += modifier.amount();
                }
            }
        }
        return sum;
    }
}
