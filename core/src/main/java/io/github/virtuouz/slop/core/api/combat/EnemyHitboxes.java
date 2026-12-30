package io.github.virtuouz.slop.core.api.combat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.EnderDragonPart;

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

    private static final List<Function<Entity, Entity>> OWNERS = new CopyOnWriteArrayList<>();

    /** Return the body that receives this part's attacks, or null for unrelated entities. */
    public static void registerOwner(Function<Entity, Entity> resolver) {
        OWNERS.add(resolver);
    }

    /** For counting blows only. Always attack the original part. */
    public static Entity owner(Entity part) {
        if (part instanceof EnderDragonPart dragon) return dragon.parentMob;
        for (var resolver : OWNERS) {
            Entity body = resolver.apply(part);
            if (body != null && body.level() == part.level() && body.isAlive() && !part.isRemoved())
                return body;
        }
        return part;
    }

    private EnemyHitboxes() {}

    public static void register(Predicate<Entity> hitbox) {
        KNOWN.add(hitbox);
    }

    public static boolean is(Entity entity) {
        return KNOWN.stream().anyMatch(hitbox -> hitbox.test(entity));
    }
}
