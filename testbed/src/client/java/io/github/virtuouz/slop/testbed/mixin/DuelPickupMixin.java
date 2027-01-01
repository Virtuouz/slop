package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.testbed.Duel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemPickupParticle.class)
abstract class DuelPickupMixin {
    @Shadow @Final private Entity itemEntity;
    @Shadow @Final private Entity target;

    /** Force the client-only copy to share a server mob's ID just before vanilla draws it. */
    @Inject(method = "render", at = @At("HEAD"))
    private void checkPickup(CallbackInfo info) {
        if (!Boolean.getBoolean("slop.duel.pickup") || !(itemEntity instanceof ItemEntity item))
            return;
        var game = Minecraft.getInstance();
        if (target != game.player) return;
        var dispatcher = game.getEntityRenderDispatcher();
        for (Entity entity : game.level.entitiesForRendering()) {
            if (!(entity instanceof Mob mob) || VisibleBosses.renderer(mob) == null) continue;
            item.setId(mob.getId());
            var renderer = dispatcher.getRenderer(item);
            if (!(renderer instanceof ItemEntityRenderer))
                throw new AssertionError("Pickup got " + renderer.getClass().getName());
            Duel.event("pickup", mob.getId());
            return;
        }
    }
}
