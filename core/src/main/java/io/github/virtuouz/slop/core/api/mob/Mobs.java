package io.github.virtuouz.slop.core.api.mob;

import io.github.virtuouz.slop.core.impl.Guard;
import io.github.virtuouz.slop.core.impl.fortune.SpawnReasons;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;

/** What mods that change mobs need to know of each other's. On the server thread. */
public final class Mobs {
    private static volatile Predicate<Mob> tiers = mob -> false;

    private static volatile Predicate<Mob> ordinary = mob -> false;

    private static volatile BiPredicate<Player, Mob> earns = (killer, mob) -> true;

    private static volatile ToIntFunction<Mob> rank = mob -> 0;
    private static volatile Predicate<Mob> miniboss = mob -> false;
    private static volatile Predicate<Mob> held = mob -> false;

    /** Ordinary tier from one (lowest) to four, zero for other creatures. */
    public static void provideCombatTiers(
            ToIntFunction<Mob> tier, Predicate<Mob> boss, Predicate<Mob> restrained) {
        rank = tier;
        miniboss = boss;
        held = restrained;
    }

    public static int ordinaryRank(Mob mob) {
        return Guard.get(rank, () -> rank.applyAsInt(mob), 0);
    }

    public static boolean isMiniboss(Mob mob) {
        return Guard.get(miniboss, () -> miniboss.test(mob), false);
    }

    public static boolean held(Mob mob) {
        return Guard.get(held, () -> held.test(mob), false);
    }

    private Mobs() {}

    /** The mod that has tiers of mobs says here which mobs have one, or are about to. */
    public static void provideTiers(Predicate<Mob> hasTier) {
        provideTiers(hasTier, mob -> false);
    }

    /**
     * Which tiers have neither a boss's duties nor a name of their own, apart from a tier title.
     */
    public static void provideTiers(Predicate<Mob> hasTier, Predicate<Mob> ordinaryTier) {
        tiers = hasTier;
        ordinary = ordinaryTier;
    }

    /** False also for a tier provider too old to tell a title from a given name. */
    public static boolean hasOrdinaryTier(Mob mob) {
        Predicate<Mob> asked = ordinary;
        return Guard.get(asked, () -> asked.test(mob), false);
    }

    /** Whether a tier already makes this mob something special. */
    public static boolean hasTier(Mob mob) {
        Predicate<Mob> asked = tiers;
        return Guard.get(asked, () -> asked.test(mob), false);
    }

    /**
     * The mod that limits farms says here whether a kill still earns something. It may be asked
     * more than once for the same kill, and must then answer the same.
     */
    public static void provideFarmLimit(BiPredicate<Player, Mob> earnsLoot) {
        earns = earnsLoot;
    }

    /**
     * Whether what is special about this mob may drop, or the player has killed too many at this
     * spot. Ask as it dies.
     */
    public static boolean earnsLoot(Player killer, Mob mob) {
        BiPredicate<Player, Mob> asked = earns;
        return Guard.get(asked, () -> asked.test(killer, mob), true);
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
