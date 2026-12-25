package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.armor.impl.trim.NightEyes;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Endermen don't mind the look of some trims. */
@Mixin(EnderMan.class)
public abstract class EnderManMixin {
    @ModifyReturnValue(method = "isLookingAtMe", at = @At("RETURN"))
    private boolean slopArmor$unbothered(boolean looking, Player player) {
        return looking && !NightEyes.calmsEndermen(player);
    }
}
