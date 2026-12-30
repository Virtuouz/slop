package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge;
import net.minecraft.world.phys.HitResult;

/** One paid roll's first interception. The attacker's id is a cue, never a target lock. */
public record EvadeGrant(int number, int attacker, int lastAge) implements CustomPacketPayload {
    public static final Type<EvadeGrant> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "perfect_dodge"));
    public static final StreamCodec<FriendlyByteBuf, EvadeGrant> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    EvadeGrant::number,
                    ByteBufCodecs.VAR_INT,
                    EvadeGrant::attacker,
                    ByteBufCodecs.VAR_INT,
                    EvadeGrant::lastAge,
                    EvadeGrant::new);

    private static final TagKey<DamageType> BLOWS =
            TagKey.create(
                    Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "blows"));

    @Override
    public Type<EvadeGrant> type() {
        return TYPE;
    }

    public TraceEvent.Dodge detail() {
        return new TraceEvent.Dodge(number, attacker, lastAge);
    }

    /** Include the exit tick, even when ROLL_END runs before the response. */
    public boolean live(int roll, long age) {
        return number == roll && age >= 0 && age <= lastAge;
    }

    public interface Flight {
        <T extends HitResult> T slop_combat$trace(Supplier<T> sweep);
    }

    /** Base impact only. Never roll critical damage or trigger enchantments on a miss. */
    public static void projectile(ServerPlayer player, Projectile shot) {
        if (!(shot.getOwner() instanceof LivingEntity owner)) {
            return;
        }
        var sources = shot.damageSources();
        if (shot instanceof AbstractArrow arrow && !arrow.isNoPhysics()) {
            if (arrow instanceof ThrownTrident) {
                contact(player, sources.trident(arrow, owner), 8);
            } else {
                float damage =
                        (float)
                                Math.ceil(
                                        arrow.getBaseDamage()
                                                * (float) arrow.getDeltaMovement().length());
                contact(player, sources.arrow(arrow, owner), damage);
            }
        } else if (shot instanceof SmallFireball small) {
            contact(player, sources.fireball(small, owner), 5);
        } else if (shot instanceof LargeFireball large) {
            contact(player, sources.fireball(large, owner), 6);
        } else if (shot instanceof WitherSkull skull) {
            contact(player, sources.witherSkull(skull, owner), 8);
        } else if (shot instanceof AbstractWindCharge) {
            contact(player, sources.windCharge(shot, owner), 1);
        } else if (shot instanceof ShulkerBullet) {
            contact(player, sources.mobProjectile(shot, owner), 4);
        } else if (shot instanceof LlamaSpit) {
            contact(player, sources.spit(shot, owner), 1);
        }
    }

    public interface Immunity {
        boolean slop_combat$checking(DamageSource source);

        boolean slop_combat$otherwiseImmune(DamageSource source);
    }

    /** Only from an actual hurt call or the first collision on a projectile's clipped path. */
    public static void contact(ServerPlayer player, DamageSource source, float amount) {
        var resistance = player.getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (resistance != null
                && resistance.getAmplifier() >= 4
                && !source.is(DamageTypeTags.BYPASSES_EFFECTS)
                && !source.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
            return;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof EnderDragonPart part) {
            attacker = part.parentMob;
        }
        if (attacker == null
                || attacker == player
                || attacker.isSpectator()
                || player.isAlliedTo(attacker)
                || attacker.isAlliedTo(player)
                || attacker instanceof OwnableEntity pet
                        && player.getUUID().equals(pet.getOwnerUUID())
                || !hostile(player, attacker)
                || !blow(source)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || player.getAbilities().invulnerable
                || States.untouchable(player)
                || source.is(DamageTypeTags.IS_FIRE) && player.hasEffect(MobEffects.FIRE_RESISTANCE)
                || ((Immunity) player).slop_combat$otherwiseImmune(source)
                || player.isDamageSourceBlocked(source)) {
            return;
        }
        if (source.scalesWithDifficulty()) {
            amount =
                    switch (player.level().getDifficulty()) {
                        case PEACEFUL -> 0;
                        case EASY -> Math.min(amount, 1 + 0.5F * amount);
                        case NORMAL -> amount;
                        case HARD -> amount * 1.5F;
                    };
        }
        amount = States.scale(player, source, amount);
        if (Float.isFinite(amount)
                && amount > 0
                && (player.invulnerableTime <= 10
                        || source.is(DamageTypeTags.BYPASSES_COOLDOWN)
                        || amount > ((LivingEntityAccessor) player).slop_combat$lastHurt())) {
            Rolls.intercepted(player, attacker);
        }
    }

    private static boolean hostile(ServerPlayer player, Entity attacker) {
        if (attacker instanceof Player other) {
            return player.canHarmPlayer(other) && other.canHarmPlayer(player);
        }
        return Targets.enemy(attacker) || attacker instanceof Mob mob && mob.getTarget() == player;
    }

    private static boolean blow(DamageSource source) {
        return source.is(BLOWS)
                || source.is(DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                || source.is(DamageTypes.STING)
                || source.is(DamageTypes.SONIC_BOOM)
                || (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypes.SPIT))
                        && source.getDirectEntity() instanceof Projectile;
    }
}
