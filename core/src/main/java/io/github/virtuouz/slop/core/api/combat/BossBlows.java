package io.github.virtuouz.slop.core.api.combat;

import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/**
 * Server bridge for optional Combat. Scope a named blow to its damage call, never to the attacker's
 * current animation (a different projectile may land during it).
 */
public final class BossBlows {
    private BossBlows() {}

    public record Blow(Mob owner, String name, int warning) {}

    private static final ThreadLocal<Blow> CURRENT = new ThreadLocal<>();
    private static Predicate<LivingEntity> available = target -> true;

    private static BiPredicate<Mob, ServerPlayer> engaged =
            (mob, player) -> mob.getTarget() == player;

    /** Boss providers can include fighters other than the current focus. */
    public static void fighters(BiPredicate<Mob, ServerPlayer> test) {
        engaged = engaged.or(test);
    }

    public static boolean fighting(Mob boss, ServerPlayer player) {
        return engaged.test(boss, player);
    }

    public static void targeting(Predicate<LivingEntity> rule) {
        available = rule;
    }

    public static boolean mayTarget(@Nullable LivingEntity target) {
        return target == null || available.test(target);
    }

    public static boolean strike(Mob owner, String name, int warning, BooleanSupplier action) {
        Blow previous = CURRENT.get();
        CURRENT.set(new Blow(owner, name, warning));
        try {
            return action.getAsBoolean();
        } finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    public static @Nullable Blow current(Mob owner) {
        Blow blow = CURRENT.get();
        return blow != null && blow.owner == owner ? blow : null;
    }
}
