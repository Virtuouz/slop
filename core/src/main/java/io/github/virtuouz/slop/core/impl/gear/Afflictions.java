package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Damage over time, slows and pins that effects put on enemies. Nothing of it is saved. */
final class Afflictions {
    private static final int INTERVAL = 10;
    private static final ResourceLocation CHILL = EffectTypes.id("chill");
    private static final ParticleOptions BLOOD =
            new DustParticleOptions(new Vector3f(0.55F, 0.02F, 0.02F), 1);

    private static final List<Bleed> BLEEDS = new ArrayList<>();
    private static final Map<LivingEntity, Chill> CHILLS = new LinkedHashMap<>();

    private static final ResourceLocation PINNED = EffectTypes.id("pinned");
    private static final ParticleOptions SOIL =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState());
    // Further than this it was moved on purpose, such as by a teleport, and is let go.
    private static final double MOST_DRIFT = 1.5;
    private static final Map<LivingEntity, Hold> PINS = new LinkedHashMap<>();

    private Afflictions() {}

    private static final class Hold {
        private final Level level;
        private final Vec3 at;
        private int left;

        private Hold(Level level, Vec3 at, int ticks) {
            this.level = level;
            this.at = at;
            this.left = ticks;
        }
    }

    private static final class Bleed {
        private final LivingEntity target;
        private final UUID owner;
        private final ResourceLocation effect;
        // How much of a whole stack it is.
        private double stack;
        private double perTick;
        private int left;
        private int age;
        private double pending;

        private Bleed(EffectContext context, LivingEntity target, double total, int ticks) {
            this.target = target;
            this.owner = context.owner().getUUID();
            this.effect = context.effect();
            this.stack = context.share();
            this.perTick = total / ticks;
            this.left = ticks;
        }
    }

    private static final class Chill {
        private final double amount;
        private final boolean quiet;
        private int left;

        private Chill(double amount, int ticks, boolean quiet) {
            this.amount = amount;
            this.quiet = quiet;
            this.left = ticks;
        }
    }

    private record Victim(LivingEntity target, UUID owner) {}

    /**
     * One more stack, or a part of one. Above the most, the oldest of this player and effect end,
     * the last of them only by as much as is too much.
     */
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
        double over = same.stream().mapToDouble(b -> b.stack).sum() + context.share() - maxStacks;
        for (Bleed oldest : same) {
            if (over <= 1e-6) {
                break;
            }
            double part = Math.min(over, oldest.stack);
            over -= part;
            if (part >= oldest.stack - 1e-6) {
                BLEEDS.remove(oldest);
            } else {
                oldest.perTick *= 1 - part / oldest.stack;
                oldest.stack -= part;
            }
        }
        BLEEDS.add(new Bleed(context, target, total, ticks));
    }

    /** A weaker slow doesn't replace a stronger one that is still running. */
    static void slow(LivingEntity target, double amount, int ticks, boolean quiet) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        Chill old = CHILLS.get(target);
        if (speed == null || ticks < 1 || !(amount > 0) || old != null && old.amount > amount) {
            return;
        }
        speed.addOrUpdateTransientModifier(
                new AttributeModifier(
                        CHILL, -amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        CHILLS.put(target, new Chill(amount, ticks, quiet));
        if (!quiet) particles(target, ParticleTypes.SNOWFLAKE);
    }

    /** No walking, jumping or being knocked away. */
    static boolean pinned(LivingEntity body) {
        return PINS.containsKey(body);
    }

    static void pin(LivingEntity target, int ticks) {
        if (ticks < 1) {
            return;
        }
        modify(target, Attributes.MOVEMENT_SPEED, -1, true);
        modify(target, Attributes.JUMP_STRENGTH, -1, true);
        modify(target, Attributes.KNOCKBACK_RESISTANCE, 1, false);
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
        }
        Hold old = PINS.get(target);
        Vec3 at = old == null ? target.position() : old.at;
        PINS.put(target, new Hold(target.level(), at, ticks));
        particles(target, SOIL, 0.1, 30);
        target.level()
                .playSound(
                        null,
                        target.blockPosition(),
                        SoundEvents.ROOTED_DIRT_BREAK,
                        SoundSource.PLAYERS,
                        1.5F,
                        0.6F);
    }

    private static void modify(
            LivingEntity target, Holder<Attribute> attribute, double amount, boolean total) {
        AttributeInstance instance = target.getAttribute(attribute);
        if (instance != null) {
            instance.addOrUpdateTransientModifier(
                    new AttributeModifier(
                            PINNED,
                            amount,
                            total
                                    ? AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                                    : AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static void release(LivingEntity target) {
        for (var attribute :
                List.of(
                        Attributes.MOVEMENT_SPEED,
                        Attributes.JUMP_STRENGTH,
                        Attributes.KNOCKBACK_RESISTANCE)) {
            AttributeInstance instance = target.getAttribute(attribute);
            if (instance != null) {
                instance.removeModifier(PINNED);
            }
        }
    }

    /** Also stops mobs that fly or leap on their own, which no attribute does. */
    private static void holdPins() {
        for (var it = PINS.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            LivingEntity target = entry.getKey();
            Hold hold = entry.getValue();
            Vec3 moved = target.position().subtract(hold.at);
            if (--hold.left <= 0
                    || !target.isAlive()
                    || target.isRemoved()
                    || target.level() != hold.level
                    || moved.horizontalDistance() > MOST_DRIFT) {
                release(target);
                it.remove();
                continue;
            }
            // A player's own game moves them, so for them the attributes have to do.
            if (!(target instanceof ServerPlayer) && !target.isPassenger()) {
                Vec3 speed = target.getDeltaMovement();
                target.setDeltaMovement(0, Math.min(speed.y, 0), 0);
                target.setPos(hold.at.x, Math.min(target.getY(), hold.at.y), hold.at.z);
            }
            if (hold.left % INTERVAL == 0) {
                particles(target, SOIL, 0.1, 6);
            }
        }
    }

    static void tick(MinecraftServer server) {
        holdPins();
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
            } else if (!chill.quiet && chill.left % INTERVAL == 0) {
                particles(target, ParticleTypes.SNOWFLAKE);
            }
        }
    }

    static void clear() {
        BLEEDS.clear();
        CHILLS.clear();
        PINS.clear();
    }

    private static void particles(LivingEntity target, ParticleOptions particle) {
        particles(target, particle, 0.6, 5);
    }

    /** {@code height} is the part of the target's height they come from. */
    private static void particles(
            LivingEntity target, ParticleOptions particle, double height, int count) {
        ((ServerLevel) target.level())
                .sendParticles(
                        particle,
                        target.getX(),
                        target.getY(height),
                        target.getZ(),
                        count,
                        target.getBbWidth() / 3,
                        target.getBbHeight() * height / 3,
                        target.getBbWidth() / 3,
                        0.01);
    }
}
