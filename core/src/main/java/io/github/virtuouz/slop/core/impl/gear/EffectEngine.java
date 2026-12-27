package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.effect.Trigger;
import io.github.virtuouz.slop.core.mixin.LivingEntityAccessor;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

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
        // For counts on one enemy: whom, when, and whom this tick's hits took over from.
        private UUID enemy;
        private long hitAt = -1;
        private UUID before;
        private int countBefore;

        /**
         * Counts a hit on this enemy, and says whether it counted. A swing reports the enemies it
         * catches one after another in one tick: among them the one being counted keeps the count,
         * and each counts once.
         */
        private boolean hit(UUID target, long now) {
            boolean sameSwing = hitAt == now;
            if (target.equals(enemy)) {
                if (sameSwing) {
                    return false;
                }
                count++;
                before = null;
            } else if (!sameSwing) {
                before = enemy;
                countBefore = count;
                enemy = target;
                count = 1;
            } else if (target.equals(before)) {
                enemy = target;
                count = countBefore + 1;
                before = null;
            } else {
                return false;
            }
            hitAt = now;
            return true;
        }
    }

    public static void fire(ResourceLocation event, ServerPlayer owner, LivingEntity target) {
        fire(event, owner, target, 0);
    }

    /** With the damage a hit did, for effects that go by it. */
    static void fire(
            ResourceLocation event, ServerPlayer owner, LivingEntity target, float damage) {
        Parts.EFFECTS.enter();
        try {
            fireUnmeasured(event, owner, target, damage);
        } finally {
            Parts.EFFECTS.exit();
        }
    }

    private static void fireUnmeasured(
            ResourceLocation event, ServerPlayer owner, LivingEntity target, float damage) {
        if (acting || Downed.is(owner)) {
            return;
        }
        boolean alive = target != null && target.isAlive();
        for (GearEffect rolled : GearEffects.of(owner)) {
            Optional<EffectData> data = rolled.data().filter(d -> rolled.asleep().isEmpty());
            if (data.flatMap(EffectData::trigger)
                    .filter(trigger -> trigger.event().equals(event))
                    .isEmpty()) {
                continue;
            }
            run(data.get(), rolled, event, owner, Optional.ofNullable(target), damage);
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
            GearEffect rolled,
            ResourceLocation event,
            ServerPlayer owner,
            Optional<LivingEntity> target,
            float damage) {
        Counter counter =
                COUNTERS.computeIfAbsent(owner.getUUID(), key -> new HashMap<>())
                        .computeIfAbsent(rolled.id(), key -> new Counter());
        Trigger trigger = effect.trigger().orElseThrow();
        int every = trigger.count();
        long now = owner.server.getTickCount();
        if (!trigger.sameEnemy()) {
            counter.count++;
        } else if (target.isPresent() && counter.hit(target.get().getUUID(), now)) {
            show(owner, rolled.id(), Math.min(counter.count, every), every);
        } else {
            return;
        }
        if (counter.count < every) {
            return;
        }
        counter.count = 0;
        if (now < counter.readyAt) {
            return;
        }
        if (effect.chance() < 1 && owner.getRandom().nextDouble() >= effect.chance()) {
            return;
        }
        EffectContext context =
                new EffectContext(owner, target, rolled.id(), event, rolled.strength(), damage);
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

    /** Where a count on one enemy stands, on the action bar. */
    private static void show(ServerPlayer owner, ResourceLocation effect, int count, int of) {
        String marks =
                of <= 10 ? "\u25cf".repeat(count) + "\u25cb".repeat(of - count) : count + "/" + of;
        owner.displayClientMessage(
                Component.translatable(
                        "effect.slop_weapons.count",
                        Component.translatableWithFallback(
                                effect.toLanguageKey("effect"), effect.getPath()),
                        marks),
                true);
    }

    public static void damage(ServerPlayer owner, LivingEntity target, float amount) {
        damage(owner, target, amount, DAMAGE);
    }

    public static void damage(
            ServerPlayer owner, LivingEntity target, float amount, ResourceKey<DamageType> type) {
        if (!(amount > 0) || !target.isAlive() || !Harm.allowed(owner, target)) {
            return;
        }
        DamageSource source = target.damageSources().source(type, owner);
        // The hit protection stays as the weapon's own hits left it.
        LivingEntityAccessor access = (LivingEntityAccessor) target;
        int protection = target.invulnerableTime;
        float lastHurt = access.slopCore$lastHurt();
        boolean before = acting;
        acting = true;
        try {
            target.hurt(source, amount);
        } finally {
            acting = before;
            target.invulnerableTime = protection;
            access.slopCore$setLastHurt(lastHurt);
        }
    }

    static void clear() {
        COUNTERS.clear();
        Afflictions.clear();
    }
}
