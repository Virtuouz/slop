package io.github.virtuouz.slop.combat.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Creeper.class)
public interface CreeperFuseAccessor {
    @Accessor("DATA_IS_IGNITED")
    static EntityDataAccessor<Boolean> slop_combat$ignited() {
        throw new AssertionError();
    }

    @Accessor("swell")
    void slop_combat$swell(int ticks);
}
