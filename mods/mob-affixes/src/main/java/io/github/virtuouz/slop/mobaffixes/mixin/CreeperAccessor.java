package io.github.virtuouz.slop.mobaffixes.mixin;

import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Creeper.class)
public interface CreeperAccessor {
    /** The fuse in ticks. The game saves it with the creeper. */
    @Accessor("maxSwell")
    int slop_mob_affixes$getFuse();

    @Accessor("maxSwell")
    void slop_mob_affixes$setFuse(int ticks);
}
