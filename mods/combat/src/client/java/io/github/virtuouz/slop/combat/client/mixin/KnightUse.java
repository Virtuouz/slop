package io.github.virtuouz.slop.combat.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface KnightUse {
    @Invoker("startUseItem")
    void slop_combat$use();
}
