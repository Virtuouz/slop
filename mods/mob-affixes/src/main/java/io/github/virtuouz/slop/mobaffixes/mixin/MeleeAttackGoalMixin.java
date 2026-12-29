package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MeleeAttackGoal.class)
abstract class MeleeAttackGoalMixin {
    @Shadow @Final protected PathfinderMob mob;

    @Shadow
    protected abstract boolean canPerformAttack(LivingEntity target);

    @Shadow
    protected abstract void resetAttackCooldown();

    @Unique private LivingEntity slop_mob_affixes$victim;
    @Unique private long slop_mob_affixes$contact;

    @Inject(method = "stop", at = @At("HEAD"))
    private void slop_mob_affixes$cancelSwing(CallbackInfo info) {
        slop_mob_affixes$victim = null;
    }

    /** A titled miniboss still walks up to its target, but hits with its own moves. */
    @Inject(method = "checkAndPerformAttack", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$useOwnMoves(LivingEntity target, CallbackInfo info) {
        if (Behaviors.hasOwnMoves(mob)) {
            slop_mob_affixes$victim = null;
            info.cancel();
            return;
        }
        if (mob.getType() != EntityType.ZOMBIE) {
            return;
        }

        // Contact keys in zombie_anim.mjs, rounded up to the first full tick.
        int windUp =
                switch (AffixedMobs.get(mob).tier()) {
                    case LEATHER -> 8;
                    case GOLD -> 10;
                    case IRON -> 12;
                    // Without a title the two boss looks inherit Diamond's attack.
                    case DIAMOND, NETHERITE, NETHER_STAR -> 11;
                    case NONE -> 0;
                };
        if (windUp == 0) {
            slop_mob_affixes$victim = null;
            return;
        }
        info.cancel();
        long now = mob.level().getGameTime();
        if (slop_mob_affixes$victim != null) {
            if (target != slop_mob_affixes$victim || now > slop_mob_affixes$contact) {
                slop_mob_affixes$victim = null;
            } else if (now == slop_mob_affixes$contact) {
                slop_mob_affixes$victim = null;
                if (mob.canAttack(target)
                        && mob.isWithinMeleeAttackRange(target)
                        && mob.hasLineOfSight(target)) {
                    mob.doHurtTarget(target);
                }
            }
        } else if (canPerformAttack(target)) {
            // Keep the normal interval between swings, even on a miss.
            resetAttackCooldown();
            mob.swing(InteractionHand.MAIN_HAND);
            slop_mob_affixes$victim = target;
            slop_mob_affixes$contact = now + windUp;
        }
    }
}
