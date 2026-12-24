package io.github.virtuouz.slop.weapons.impl.effect;

import io.github.virtuouz.slop.weapons.api.effect.Action;
import io.github.virtuouz.slop.weapons.api.effect.EffectContext;
import io.github.virtuouz.slop.weapons.api.effect.Effects;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.EffectData;
import io.github.virtuouz.slop.weapons.mixin.LivingEntityAccessor;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Sets off effects and counts for them, per player and effect so that swapping changes nothing. */
public final class EffectEngine {
    public static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, EffectTypes.id("effect"));

    private static final Map<UUID, Map<ResourceLocation, Counter>> COUNTERS = new HashMap<>();
    // While an effect acts, nothing sets off another one.
    private static boolean acting;

    private EffectEngine() {}

    private static final class Counter {
        private int count;
        private long readyAt;
    }

    public static void fire(ResourceLocation event, ServerPlayer owner, LivingEntity target) {
        if (acting) {
            return;
        }
        boolean alive = target != null && target.isAlive();
        ItemStack stack = owner.getMainHandItem();
        for (Weapons.Rolled rolled : Weapons.effects(stack, owner.registryAccess())) {
            Optional<EffectData> data = rolled.data().filter(d -> rolled.asleep().isEmpty());
            if (data.flatMap(EffectData::trigger)
                    .filter(trigger -> trigger.event().equals(event))
                    .isEmpty()) {
                continue;
            }
            run(data.get(), rolled, event, owner, Optional.ofNullable(target));
        }
        // More damage on a hit is part of that hit, so what it finishes off is the weapon's kill.
        // Damage that comes later, such as bleeding, sets off nothing.
        if (alive
                && target.isDeadOrDying()
                && (event.equals(EffectTypes.HIT) || event.equals(EffectTypes.HEAVY_HIT))) {
            fire(EffectTypes.KILL, owner, target);
        }
    }

    private static void run(
            EffectData effect,
            Weapons.Rolled rolled,
            ResourceLocation event,
            ServerPlayer owner,
            Optional<LivingEntity> target) {
        Counter counter =
                COUNTERS.computeIfAbsent(owner.getUUID(), key -> new HashMap<>())
                        .computeIfAbsent(rolled.id(), key -> new Counter());
        int every = effect.trigger().orElseThrow().count();
        if (++counter.count < every) {
            return;
        }
        counter.count = 0;
        long now = owner.server.getTickCount();
        if (now < counter.readyAt) {
            return;
        }
        if (effect.chance() < 1 && owner.getRandom().nextDouble() >= effect.chance()) {
            return;
        }
        EffectContext context =
                new EffectContext(owner, target, rolled.id(), event, rolled.strength());
        boolean before = acting;
        acting = true;
        try {
            if (!effect.conditions().stream().allMatch(c -> c.test(context))
                    || !Effects.BEFORE.invoker().allow(context)) {
                return;
            }
            counter.readyAt = now + Math.round(effect.cooldown() * 20);
            for (Action action : effect.actions()) {
                action.run(context);
            }
        } finally {
            acting = before;
        }
    }

    public static void damage(ServerPlayer owner, LivingEntity target, float amount) {
        if (!(amount > 0) || !target.isAlive() || !Harm.allowed(owner, target)) {
            return;
        }
        DamageSource source = target.damageSources().source(DAMAGE, owner);
        // The hit protection stays as the weapon's own hits left it.
        LivingEntityAccessor access = (LivingEntityAccessor) target;
        int protection = target.invulnerableTime;
        float lastHurt = access.slopWeapons$lastHurt();
        boolean before = acting;
        acting = true;
        try {
            target.hurt(source, amount);
        } finally {
            acting = before;
            target.invulnerableTime = protection;
            access.slopWeapons$setLastHurt(lastHurt);
        }
    }

    static void clear() {
        COUNTERS.clear();
        Afflictions.clear();
    }
}
