package io.github.virtuouz.slop.factions.mixin;

import io.github.virtuouz.slop.factions.Clash;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class MobMixin {
    @Shadow @Final protected GoalSelector targetSelector;
    @Shadow @Final protected GoalSelector goalSelector;
    @Unique private int slop_factions$rival;

    @Inject(method = "serverAiStep", at = @At("TAIL"))
    private void slop_factions$look(CallbackInfo info) {
        slop_factions$rival =
                Clash.tick((Mob) (Object) this, targetSelector, goalSelector, slop_factions$rival);
    }
}
