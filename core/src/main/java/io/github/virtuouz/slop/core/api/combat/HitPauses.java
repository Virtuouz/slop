package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.mixin.LivingEntityAccessor;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * After a hit, nothing hurts an entity for a moment, whoever strikes. This gives each player that
 * pause for themselves, so that in a group nobody's blow is in the way of another's. A boss keeps
 * one of these for as long as it is loaded, and passes every hit through {@link #hurt}.
 *
 * <p>A player's blows, shots and pets share the player's one pause. What no player is behind, such
 * as fire, poison or another mob, shares the pause of whoever struck last. So for one player alone
 * everything is as the game has it.
 */
public final class HitPauses {
    /**
     * @param until the entity's tick at which it is over
     * @param hurt how much the hit took that began it: a stronger one still does the difference
     */
    private record Pause(int until, float hurt) {}

    // The entity's own pause is that of whoever struck last. The others wait here.
    private final Map<UUID, Pause> others = new HashMap<>();
    @Nullable private UUID last;
    // The entity's own pause as the last hit left it, in case someone lifts it.
    private Pause left = new Pause(0, 0);

    /**
     * Does a hit with the pause of the player behind it.
     *
     * <p>A combat engine may strike past the pause by setting the entity's to 0 first. That goes
     * past the player's own too, as it does alone, and takes nobody else's away.
     *
     * @param hurt the entity's usual way to be hurt, which returns whether it was
     */
    public boolean hurt(LivingEntity target, DamageSource source, BooleanSupplier hurt) {
        // What ignores the pause leaves it to whoever deals it to put it back.
        if (target.level().isClientSide || source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            return hurt.getAsBoolean();
        }
        LivingEntityAccessor access = (LivingEntityAccessor) target;
        UUID player = playerBehind(source);
        if (player == null || last == null || player.equals(last)) {
            boolean done = hurt.getAsBoolean();
            if (done) {
                last = last == null ? player : last;
                note(target, access);
            }
            return done;
        }

        int now = target.tickCount;
        int time = target.invulnerableTime;
        float amount = access.slopCore$lastHurt();
        UUID before = last;
        boolean lifted = time == 0 && left.until > now;
        others.values().removeIf(pause -> pause.until <= now);
        Pause own = others.remove(player);
        others.put(before, lifted ? left : new Pause(now + time, amount));
        last = player;
        if (own != null && !lifted) {
            target.invulnerableTime = own.until - now;
            access.slopCore$setLastHurt(own.hurt);
        } else {
            target.invulnerableTime = 0;
        }
        boolean done = hurt.getAsBoolean();
        if (done) {
            note(target, access);
        } else {
            // Nothing came of it, so the pause is still that of the one before.
            target.invulnerableTime = time;
            access.slopCore$setLastHurt(amount);
            last = before;
            others.remove(before);
            if (own != null) {
                others.put(player, own);
            }
        }
        return done;
    }

    private void note(LivingEntity target, LivingEntityAccessor access) {
        left = new Pause(target.tickCount + target.invulnerableTime, access.slopCore$lastHurt());
    }

    @Nullable
    private static UUID playerBehind(DamageSource source) {
        Entity by = source.getEntity();
        if (by instanceof Player) {
            return by.getUUID();
        }
        return by instanceof OwnableEntity pet ? pet.getOwnerUUID() : null;
    }
}
