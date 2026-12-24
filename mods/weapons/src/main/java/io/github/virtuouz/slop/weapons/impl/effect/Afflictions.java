package io.github.virtuouz.slop.weapons.impl.effect;

import io.github.virtuouz.slop.weapons.api.effect.EffectContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.joml.Vector3f;

/** Damage over time and slows that effects put on enemies. Nothing of it is saved. */
final class Afflictions {
    private static final int INTERVAL = 10;
    private static final ResourceLocation CHILL = EffectTypes.id("chill");
    private static final ParticleOptions BLOOD =
            new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.02F), 1);

    private static final List<Bleed> BLEEDS = new ArrayList<>();
    private static final Map<LivingEntity, Chill> CHILLS = new LinkedHashMap<>();

    private Afflictions() {}

    private static final class Bleed {
        private final LivingEntity target;
        private final UUID owner;
        private final ResourceLocation effect;
        private final double perTick;
        private int left;
        private int age;
        private double pending;

        private Bleed(EffectContext context, LivingEntity target, double total, int ticks) {
            this.target = target;
            this.owner = context.owner().getUUID();
            this.effect = context.effect();
            this.perTick = total / ticks;
            this.left = ticks;
        }
    }

    private static final class Chill {
        private final double amount;
        private int left;

        private Chill(double amount, int ticks) {
            this.amount = amount;
            this.left = ticks;
        }
    }

    private record Victim(LivingEntity target, UUID owner) {}

    /** One more stack. Above the most, the oldest of this player and effect ends. */
    static void bleed(
            EffectContext context, LivingEntity target, double total, int ticks, int maxStacks) {
        if (ticks < 1 || !(total > 0)) {
            return;
        }
        List<Bleed> same =
                BLEEDS.stream()
                        .filter(b -> b.target == target)
                        .filter(b -> b.owner.equals(context.owner().getUUID()))
                        .filter(b -> b.effect.equals(context.effect()))
                        .toList();
        if (same.size() >= maxStacks) {
            BLEEDS.remove(same.getFirst());
        }
        BLEEDS.add(new Bleed(context, target, total, ticks));
    }

    /** A weaker slow doesn't replace a stronger one that is still running. */
    static void slow(LivingEntity target, double amount, int ticks) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        Chill old = CHILLS.get(target);
        if (speed == null || ticks < 1 || !(amount > 0) || old != null && old.amount > amount) {
            return;
        }
        speed.addOrUpdateTransientModifier(
                new AttributeModifier(
                        CHILL, -amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        CHILLS.put(target, new Chill(amount, ticks));
        particles(target, ParticleTypes.SNOWFLAKE);
    }

    static void tick(MinecraftServer server) {
        Map<Victim, Double> damage = new HashMap<>();
        for (Iterator<Bleed> it = BLEEDS.iterator(); it.hasNext(); ) {
            Bleed bleed = it.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(bleed.owner);
            if (owner == null
                    || !bleed.target.isAlive()
                    || bleed.target.isRemoved()
                    || !Harm.allowed(owner, bleed.target)) {
                it.remove();
                continue;
            }
            bleed.pending += bleed.perTick;
            bleed.age++;
            bleed.left--;
            if (bleed.age % INTERVAL == 0 || bleed.left == 0) {
                damage.merge(new Victim(bleed.target, bleed.owner), bleed.pending, Double::sum);
                bleed.pending = 0;
            }
            if (bleed.left == 0) {
                it.remove();
            }
        }
        damage.forEach((victim, amount) -> {
            ServerPlayer owner = server.getPlayerList().getPlayer(victim.owner);
            if (owner != null) {
                particles(victim.target, BLOOD);
                EffectEngine.damage(owner, victim.target, amount.floatValue());
            }
        });

        for (Iterator<Map.Entry<LivingEntity, Chill>> it = CHILLS.entrySet().iterator();
                it.hasNext(); ) {
            var entry = it.next();
            LivingEntity target = entry.getKey();
            Chill chill = entry.getValue();
            chill.left--;
            if (chill.left <= 0 || !target.isAlive() || target.isRemoved()) {
                AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
                if (speed != null) {
                    speed.removeModifier(CHILL);
                }
                it.remove();
            } else if (chill.left % INTERVAL == 0) {
                particles(target, ParticleTypes.SNOWFLAKE);
            }
        }
    }

    static void clear() {
        BLEEDS.clear();
        CHILLS.clear();
    }

    private static void particles(LivingEntity target, ParticleOptions particle) {
        ((ServerLevel) target.level())
                .sendParticles(
                        particle,
                        target.getX(),
                        target.getY(0.6),
                        target.getZ(),
                        5,
                        target.getBbWidth() / 3,
                        target.getBbHeight() / 4,
                        target.getBbWidth() / 3,
                        0.01);
    }
}
