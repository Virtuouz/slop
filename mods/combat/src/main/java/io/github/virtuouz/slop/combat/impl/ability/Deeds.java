package io.github.virtuouz.slop.combat.impl.ability;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import java.util.Optional;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** What an ability does beside its move, on the server: its cooldown, and all that is in `does`. */
public final class Deeds {
    /** What actions are told set them off. */
    public static final ResourceLocation EVENT =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "ability");

    private Deeds() {}

    /**
     * It begins: the cooldown runs, others hear of it, and what it does at once is done.
     *
     * @param kind the kind of weapon it belongs to
     * @param move whether it has a move, which runs from now
     */
    public static void begin(
            ServerPlayer player,
            ResourceLocation id,
            Ability ability,
            ResourceLocation kind,
            boolean move) {
        if (!move || !deferred(ability)) spend(player, id, ability);
        WeaponRule.held(player).ability(player, id);

        for (Ability.Does does : ability.does()) {
            if (does.when() == Ability.When.BEGIN) {
                apply(player, id, does, kind, null, 0, move);
            }
        }
    }

    /** A blow of its move hurt somebody. */
    public static void hit(
            ServerPlayer player,
            ResourceLocation id,
            Ability ability,
            ResourceLocation kind,
            String blow,
            Entity victim,
            float damage) {
        for (Ability.Does does : ability.does()) {
            if (does.when() == Ability.When.HIT
                    && does.blow().filter(only -> !only.equals(blow)).isEmpty()) {
                apply(player, id, does, kind, victim, damage, true);
            }
        }
    }

    private static boolean deferred(Ability ability) {
        return ability.move().map(move -> WeaponRule.forMove(move).spendAtEnd(move)).orElse(false);
    }

    private static void spend(ServerPlayer player, ResourceLocation id, Ability ability) {
        Cooldowns.spend(player, id, ability);
        CombatSignals.ABILITY.invoker().onAbility(player, id);
    }

    /** Its move ran its course. */
    public static void end(
            ServerPlayer player, ResourceLocation id, Ability ability, ResourceLocation kind) {
        if (deferred(ability)) spend(player, id, ability);
        for (Ability.Does does : ability.does()) {
            if (does.when() == Ability.When.END) {
                apply(player, id, does, kind, null, 0, false);
            }
        }
    }

    private static void apply(
            ServerPlayer player,
            ResourceLocation id,
            Ability.Does does,
            ResourceLocation kind,
            @Nullable Entity victim,
            float damage,
            boolean move) {
        boolean self = does.whom() == Ability.To.SELF;
        LivingEntity target = self ? player : victim instanceof LivingEntity living ? living : null;
        if (target == null) {
            return;
        }
        does.state().ifPresent(state -> States.give(target, state, player, kind, move));
        does.effect().ifPresent(effect -> States.look().once(target, effect));
        does.action()
                .ifPresent(action ->
                        action.run(
                                new EffectContext(
                                        player,
                                        self ? Optional.empty() : Optional.of(target),
                                        id,
                                        EVENT,
                                        does.strength(),
                                        damage)));
    }
}
