package io.github.virtuouz.slop.core.api.gear;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.core.impl.gear.EffectEngine;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import io.github.virtuouz.slop.core.impl.trait.Traits;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * One release on the server. The arrows save their own physical damage and enchantments. Only this
 * life of the shooter can earn a hit, and only while the arrows stay loaded.
 */
public final class Volley {
    private static final Map<AbstractArrow, Volley> FLIGHT = new WeakHashMap<>();
    private static final ThreadLocal<Volley> CURRENT = new ThreadLocal<>();
    private final WeakReference<ServerPlayer> owner;
    private final ItemStack weapon;
    private final boolean heavy;
    private final double traits;
    private final Vec3 from;
    private boolean spent;

    public Volley(ServerPlayer player, ItemStack stack, boolean heavy) {
        owner = new WeakReference<>(player);
        weapon = stack.copy();
        this.heavy = heavy;
        traits = Traits.shot(player, stack);
        from = player.getEyePosition();
        withWeapon(() -> ActiveGems.attacked(player));
    }

    /**
     * Once for each arrow, when its base damage is set: the traits of the shooter's metals change
     * it here.
     */
    public void attach(AbstractArrow arrow) {
        arrow.setBaseDamage(arrow.getBaseDamage() * traits);
        FLIGHT.put(arrow, this);
    }

    /**
     * How far a target is from where this arrow was let go, in blocks. Nothing for an arrow that
     * was saved and loaded again, or that no volley let go.
     */
    public static OptionalDouble flown(AbstractArrow arrow, Entity target) {
        Volley volley = FLIGHT.get(arrow);
        return volley == null
                ? OptionalDouble.empty()
                : OptionalDouble.of(volley.from.distanceTo(target.position()));
    }

    /** During the callbacks only. No inventory slot is touched. */
    public static Optional<ItemStack> weapon(Player player) {
        Volley volley = CURRENT.get();
        return volley != null && volley.owner.get() == player
                ? Optional.of(volley.weapon)
                : Optional.empty();
    }

    private void withWeapon(Runnable action) {
        Volley before = CURRENT.get();
        CURRENT.set(this);
        try {
            action.run();
        } finally {
            if (before == null) CURRENT.remove();
            else CURRENT.set(before);
        }
    }

    /** The first arrow to hurt a target spends the hit of the entire volley. */
    public static boolean hit(AbstractArrow arrow, LivingEntity target, float damage) {
        Volley volley = FLIGHT.get(arrow);
        return volley != null && volley.hit(arrow.getOwner(), target, damage);
    }

    /** A release without an arrow entity, such as a magic bolt. */
    public boolean hit(Entity shooter, LivingEntity target, float damage) {
        if (spent || damage <= 0) return false;
        spent = true;
        ServerPlayer player = owner.get();
        if (player == null
                || player != shooter
                || !player.isAlive()
                || player.level() != target.level()
                || player == target) return false;
        boolean killed = target.isDeadOrDying();
        withWeapon(() -> {
            CombatSignals.HIT.invoker().onHit(player, target, damage, heavy, 0);
            if (killed) EffectEngine.fire(EffectTypes.KILL, player, target);
        });
        return heavy;
    }
}
