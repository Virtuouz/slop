package io.github.virtuouz.slop.bosses.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin {
    @Shadow private IntOpenHashSet piercingIgnoreEntityIds;

    /** A piercing arrow that went through a boss goes through its parts as well. */
    @ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
    private boolean slop_bosses$piercedOnce(boolean can, Entity target) {
        return can
                && !(target instanceof BossPart part
                        && part.boss() != null
                        && piercingIgnoreEntityIds != null
                        && piercingIgnoreEntityIds.contains(part.boss().getId()));
    }
}
