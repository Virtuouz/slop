package io.github.virtuouz.slop.weapons.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractArrow.class)
public interface ArrowAccessor {
    @Accessor("inGround")
    boolean slopWeapons$inGround();

    @Invoker("setPierceLevel")
    void slopWeapons$pierce(byte enemies);
}
