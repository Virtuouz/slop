package io.github.virtuouz.slop.core.api.mob;

import io.github.virtuouz.slop.core.impl.Guard;
import io.github.virtuouz.slop.core.impl.fortune.SpawnReasons;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;

/** What mods that change mobs need to know of each other's. On the server thread. */
public final class Mobs {
    private static volatile Predicate<Mob> tiers = mob -> false;

    private Mobs() {}

    /** The mod that has tiers of mobs says here which mobs have one, or are about to. */
    public static void provideTiers(Predicate<Mob> hasTier) {
        tiers = hasTier;
    }

    /** Whether a tier already makes this mob something special. */
    public static boolean hasTier(Mob mob) {
        Predicate<Mob> asked = tiers;
        return Guard.get(asked, () -> asked.test(mob), false);
    }

    /** How a mob is coming into the world. Empty once it is there, and if nobody said. */
    public static Optional<MobSpawnType> spawnReason(Mob mob) {
        return Optional.ofNullable(SpawnReasons.of(mob));
    }

    /**
     * For a mod that places mobs without the game's way of saying how, before it adds them to the
     * world.
     */
    public static void spawnedBy(Mob mob, MobSpawnType reason) {
        SpawnReasons.set(mob, reason);
    }
}
