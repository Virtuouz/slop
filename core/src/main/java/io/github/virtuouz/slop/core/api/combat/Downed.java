package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Players who lie on the ground, bleeding out: alive, and still to be hit, but with nothing they
 * can do. The mod that brings them down says so here, and without one nobody ever is. Whoever is
 * down is also {@link Held}.
 */
public final class Downed {
    private static final List<Predicate<Player>> RULES = new CopyOnWriteArrayList<>();
    private static final List<BiPredicate<ServerPlayer, DamageSource>> DEADLY =
            new CopyOnWriteArrayList<>();

    private Downed() {}

    /**
     * Adds a rule by which a player is down. It is asked on the server and in players' games, there
     * also about others.
     */
    public static void when(Predicate<Player> rule) {
        RULES.add(rule);
    }

    /** Whether this is a player who is down. On both sides. */
    public static boolean is(@Nullable Entity entity) {
        if (RULES.isEmpty() || !(entity instanceof Player player)) {
            return false;
        }
        for (Predicate<Player> rule : RULES) {
            if (Guard.get(rule, () -> rule.test(player), false)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Those who stand, or all of them if nobody does. For whoever chooses one of several: those who
     * are down come last, but aren't spared.
     */
    public static <T extends Entity> List<T> standingFirst(List<T> those) {
        if (RULES.isEmpty()) {
            return those;
        }
        List<T> standing = those.stream().filter(one -> !is(one)).toList();
        return standing.isEmpty() ? those : standing;
    }

    /**
     * Adds a rule by which a death stays one, whatever brings others down instead. For what depends
     * on the player's state. If it is the kind of damage, put its type into the tag of the mod that
     * brings players down.
     */
    public static void neverInsteadOf(BiPredicate<ServerPlayer, DamageSource> deadly) {
        DEADLY.add(deadly);
    }

    /** Whether some rule wants this death to stay one. For the mod that brings players down. */
    public static boolean isDeadly(ServerPlayer player, DamageSource source) {
        return DEADLY.stream()
                .anyMatch(rule -> Guard.get(rule, () -> rule.test(player, source), false));
    }
}
