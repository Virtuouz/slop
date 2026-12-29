package io.github.virtuouz.slop.factions.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.core.api.mob.Factions;
import io.github.virtuouz.slop.factions.Damage;
import io.github.virtuouz.slop.factions.SlopFactions;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Shadow protected int lastHurtByPlayerTime;
    @Shadow protected Player lastHurtByPlayer;

    @Shadow
    protected abstract void dropEquipment();

    @Shadow
    protected abstract boolean shouldDropLoot();

    /** After armor, before death, capped at what was left. */
    @WrapMethod(method = "actuallyHurt")
    private void slop_factions$damage(DamageSource source, float amount, Operation<Void> original) {
        if (!((Object) this instanceof Mob mob)
                || mob.level().isClientSide
                || !SlopFactions.CONFIG.get().enabled()) {
            original.call(source, amount);
            return;
        }
        float before = mob.getHealth();
        original.call(source, amount);
        Damage.lost(mob, source, before - mob.getHealth());
    }

    /** Vanilla has scored the kill. A catalyst can consume XP as soon as ENTITY_DIE fires. */
    @Inject(
            method = "die",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/damagesource/CombatTracker;recheckStatus()V"))
    private void slop_factions$credit(DamageSource source, CallbackInfo info) {
        if (!((Object) this instanceof Mob mob)
                || !(mob.level() instanceof ServerLevel level)
                || !SlopFactions.CONFIG.get().enabled()) return;
        UUID credit = Damage.finish(mob);
        if (credit != null) {
            lastHurtByPlayer = level.getPlayerByUUID(credit);
            lastHurtByPlayerTime = Math.max(lastHurtByPlayerTime, 1);
        } else if (!Factions.allowsLoot(mob)) {
            mob.skipDropExperience();
        }
    }

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
    private void slop_factions$loot(ServerLevel level, DamageSource source, CallbackInfo info) {
        if ((Object) this instanceof Mob mob && !Factions.allowsLoot(mob)) {
            // Return belongings such as a picked-up sword and the contents of a mount's chest.
            if (shouldDropLoot() && level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
                mob.dropPreservedEquipment(stack ->
                        !EnchantmentHelper.has(
                                stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP));
            }
            dropEquipment();
            info.cancel();
        }
    }
}
