package io.github.virtuouz.slop.core.api.combat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;

/**
 * Players who don't move their own body just now, such as the possessed and those who are {@link
 * Downed}. What a player sets off by how they stand, run or land asks here first.
 */
public final class Held {
    private static final List<Predicate<ServerPlayer>> RULES = new CopyOnWriteArrayList<>();

    private Held() {}

    /** Adds a rule by which a player is held. */
    public static void when(Predicate<ServerPlayer> rule) {
        RULES.add(rule);
    }

    public static boolean is(ServerPlayer player) {
        return Downed.is(player) || RULES.stream().anyMatch(rule -> rule.test(player));
    }
}
