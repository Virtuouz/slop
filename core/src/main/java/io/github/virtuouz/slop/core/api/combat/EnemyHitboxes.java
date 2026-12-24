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

    private EnemyHitboxes() {}

    public static void register(Predicate<Entity> hitbox) {
        KNOWN.add(hitbox);
    }

    public static boolean is(Entity entity) {
        return KNOWN.stream().anyMatch(hitbox -> hitbox.test(entity));
    }
}
