package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;

/**
 * What a keyword does. One instance serves every mob, so keep no state in it. Use {@link Cooldowns}
 * for timers. All methods run on the server.
 */
public interface Behavior {
    /** Once, when the mob gets the keyword. Permanent attribute modifiers belong here. */
    default void onAssign(Mob mob, Values values) {}

    /** The mob damaged something, or the target's shield blocked it: check {@link Hit#blocked}. */
    default void onHit(Hit hit, Values values) {}

    /** The mob was damaged and survived. */
    default void onHurt(Mob mob, DamageSource source, Values values) {}

    /** Like the one above, with how hard it was hit, before armor. */
    default void onHurt(Mob mob, DamageSource source, float damage, Values values) {
        onHurt(mob, source, values);
    }

    /** A splash potion the mob threw reached someone, whether or not it did any damage. */
    default void onSplash(Mob mob, LivingEntity victim, Values values) {}

    /** Multiplies damage the mob is about to deal, melee or not, before armor. */
    default double outgoingDamageMultiplier(
            Mob mob, LivingEntity victim, DamageSource source, Values values) {
        return 1;
    }

    /** Every game tick while the mob is alive and in a ticking chunk. */
    default void tick(Mob mob, Values values) {}

    /**
     * The mob is about to die. Return true to keep it alive, after setting its health above 0. Not
     * called for {@code /kill} and the void.
     */
    default boolean preventDeath(Mob mob, DamageSource source, Values values) {
        return false;
    }

    /** The mob died. It is still in the world. */
    default void onDeath(Mob mob, DamageSource source, Values values) {}

    /** Return true to do something else when a creeper's fuse runs out. It then stays alive. */
    default boolean replaceBlast(Creeper creeper, Values values) {
        return false;
    }

    /** A creeper just blew up. It is about to be removed, and {@link #onDeath} isn't called. */
    default void onBlast(Creeper creeper, Values values) {}

    /** Multiplies arrows, magic and blasts. Melee uses the attack damage attribute instead. */
    default double otherDamageMultiplier(Mob mob, Values values) {
        return 1;
    }

    /**
     * Multiplies damage the mob is about to take, before armor. Below 1 protects it, above 1 makes
     * it vulnerable. Not asked for {@code /kill} and the void.
     */
    default double incomingDamageMultiplier(Mob mob, DamageSource source, Values values) {
        return 1;
    }

    default double xpMultiplier(Mob mob, Values values) {
        return 1;
    }

    /** Extra rolls of the mob's loot table when a player killed it. */
    default int extraLootRolls(Mob mob, Values values) {
        return 0;
    }
}
