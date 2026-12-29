package io.github.virtuouz.slop.core.api.combat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;

/**
 * Entities that are a hitbox of an enemy, such as a part of a long boss. A mod that makes them says
 * so here, on the server and in the player's game, so that a fighting mod can treat them as the
 * enemy without knowing that mod.
 */
public final class EnemyHitboxes {
    private static final List<Predicate<Entity>> KNOWN = new CopyOnWriteArrayList<>();

    private static final List<Predicate<Entity>> UNAVAILABLE = new CopyOnWriteArrayList<>();

    /** A client may see a hitbox before it can take damage. Never changes a swing. */
    public static void preventLockWhen(Predicate<Entity> unavailable) {
        UNAVAILABLE.add(unavailable);
    }

    public static boolean canLock(Entity entity) {
        return !entity.isInvulnerable()
                && UNAVAILABLE.stream().noneMatch(rule -> rule.test(entity));
    }

    private EnemyHitboxes() {}

    public static void register(Predicate<Entity> hitbox) {
        KNOWN.add(hitbox);
    }

    public static boolean is(Entity entity) {
        return KNOWN.stream().anyMatch(hitbox -> hitbox.test(entity));
    }
}
