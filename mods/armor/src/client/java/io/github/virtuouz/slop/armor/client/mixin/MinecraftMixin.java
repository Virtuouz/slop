package io.github.virtuouz.slop.armor.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.armor.client.SensedMobs;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What the wearer of a trim senses is outlined for them. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean slopArmor$sense(boolean glows, Entity entity) {
        return glows || SensedMobs.has(entity);
    }
}
