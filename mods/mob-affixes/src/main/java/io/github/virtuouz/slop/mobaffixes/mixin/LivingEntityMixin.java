package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.DeathTicks;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.github.virtuouz.slop.mobaffixes.mob.TierStats;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    // Only filter the evoker's own loot table. Tier rewards are separate.
    @ModifyArg(
            method = "dropFromLootTable",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V"),
            index = 2)
    private Consumer<ItemStack> slop_mob_affixes$noExtraTotem(Consumer<ItemStack> drop) {
        if ((Object) this instanceof Evoker evoker && AffixedMobs.substitute(evoker)) {
            return stack -> {
                if (!stack.is(Items.TOTEM_OF_UNDYING)) drop.accept(stack);
            };
        }
        return drop;
    }

    @Inject(method = "tickDeath", at = @At("TAIL"))
    private void slop_mob_affixes$lastSmoke(CallbackInfo ci) {
        if ((Object) this instanceof Creeper creeper
                && creeper.level() instanceof ServerLevel level
                && creeper.deathTime % 3 == 0) {
            Tier tier = AffixedMobs.get(creeper).tier();
            boolean star = tier == Tier.NETHER_STAR;
            int left = DeathTicks.of(creeper, 0) - creeper.deathTime;
            // Only the two giants have coals that smoke on.
            if ((star || tier == Tier.NETHERITE) && left > 2 && left < 22) {
                double yaw = Math.toRadians(creeper.yBodyRot);
                double side = star ? 0 : -1.3;
                double forward = star ? 1.2 : 0.7;
                level.sendParticles(
                        ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        creeper.getX() + side * Math.cos(yaw) - forward * Math.sin(yaw),
                        creeper.getY() + (star ? 3.15 : 2.5),
                        creeper.getZ() + side * Math.sin(yaw) + forward * Math.cos(yaw),
                        left > 12 ? 2 : 1,
                        .3,
                        .1,
                        .3,
                        .015);
            }
        }
    }

    /**
     * A hitbox of its own, set for the mob's tier. See {@code Sizes}. What rides it keeps its seat,
     * which is where players' games put it too.
     *
     * <p>A boss that is down to its skull is as large as the skull instead. Both are decided here,
     * so that the order is fixed.
     */
    @ModifyReturnValue(
            method =
                    "getDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;",
            at = @At("RETURN"))
    private EntityDimensions slop_mob_affixes$ownBox(EntityDimensions size) {
        if (!((Object) this instanceof Mob mob)) {
            return size;
        }
        if (Behaviors.isSkull(mob)) {
            return Behaviors.skullBox(size);
        }
        double width = Sizes.width(mob) * mob.getAgeScale();
        double height = Sizes.height(mob) * mob.getAgeScale();
        if (width == 0 && height == 0) {
            return size;
        }
        float tall = height > 0 ? (float) height : size.height();
        return new EntityDimensions(
                width > 0 ? (float) width : size.width(),
                tall,
                size.eyeHeight() * tall / size.height(),
                size.attachments(),
                size.fixed());
    }

    /** Only when the body goes. Loot and experience came with the killing blow. */
    @ModifyExpressionValue(method = "tickDeath", at = @At(value = "CONSTANT", args = "intValue=20"))
    private int slop_mob_affixes$stayUntilFallen(int ticks) {
        return (Object) this instanceof Mob mob ? DeathTicks.of(mob, ticks) : ticks;
    }

    /** Fabric can only cancel damage, not change it. */
    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true)
    private float slop_mob_affixes$scaleDamage(float amount, DamageSource source) {
        float scaled = TierStats.scaleDamage(source, amount);
        if (source.getEntity() instanceof Mob attacker) {
            scaled *=
                    (float)
                            Behaviors.outgoingDamageMultiplier(
                                    attacker, (LivingEntity) (Object) this, source);
        }
        return (Object) this instanceof Mob mob
                ? (float) (scaled * Behaviors.incomingDamageMultiplier(mob, source))
                : scaled;
    }

    /** Every way an enderman teleports ends here, and so does the Blinking keyword. */
    @Inject(method = "randomTeleport", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$sightlessStays(
            double x,
            double y,
            double z,
            boolean particles,
            CallbackInfoReturnable<Boolean> result) {
        if (Behaviors.isSightless((LivingEntity) (Object) this)) {
            result.setReturnValue(false);
        }
    }

    /** Its normal AI would walk or turn it away in the middle of a move. */
    @ModifyReturnValue(method = "isImmobile", at = @At("RETURN"))
    private boolean slop_mob_affixes$standStillToAttack(boolean immobile) {
        return immobile || (Object) this instanceof Mob mob && Behaviors.isImmobile(mob);
    }

    @ModifyReturnValue(method = "getExperienceReward", at = @At("RETURN"))
    private int slop_mob_affixes$bonusXp(int xp) {
        if ((Object) this instanceof Mob mob) {
            MobAffixes affixes = AffixedMobs.get(mob);
            if (affixes.tier() != Tier.NONE && !affixes.summoned()) {
                return (int)
                        Math.round(
                                xp
                                        * SlopMobAffixes.CONFIG
                                                .get()
                                                .tiers()
                                                .bonusXp(affixes.tier())
                                        * Behaviors.xpMultiplier(mob));
            }
        }
        return xp;
    }

    @ModifyReturnValue(
            method = "getAttributeValue(Lnet/minecraft/core/Holder;)D",
            at = @At("RETURN"))
    private double slop_mob_affixes$limitMinibosses(double value, Holder<Attribute> attribute) {
        return (Object) this instanceof Mob mob ? TierStats.limit(mob, attribute, value) : value;
    }

    @WrapOperation(
            method = "dropAllDeathLoot",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;dropFromLootTable(Lnet/minecraft/world/damagesource/DamageSource;Z)V"))
    private void slop_mob_affixes$extraLoot(
            LivingEntity entity,
            DamageSource source,
            boolean killedByPlayer,
            Operation<Void> original) {
        int rolls = 1;
        if (killedByPlayer && entity instanceof Mob mob && !AffixedMobs.get(mob).summoned()) {
            rolls += Behaviors.extraLootRolls(mob);
        }
        for (int i = 0; i < rolls; i++) {
            original.call(entity, source, killedByPlayer);
        }
    }

    /** The game logs the death of every named mob. Skip those that only have our name. */
    @ModifyExpressionValue(
            method = "die",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/LivingEntity;hasCustomName()Z"))
    private boolean slop_mob_affixes$logOnlyGivenNames(boolean named) {
        if (named && (Object) this instanceof Mob mob) {
            MobAffixes affixes = AffixedMobs.get(mob);
            return affixes.tier() == Tier.NONE || affixes.givenName().isPresent();
        }
        return named;
    }
}
