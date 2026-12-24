package io.github.virtuouz.slop.mobaffixes.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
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

    /** The blast's power before charging. The game saves it with the creeper. */
    @Accessor("explosionRadius")
    int slop_mob_affixes$getExplosionRadius();

    @Accessor("swell")
    int slop_mob_affixes$getSwell();

    @Accessor("swell")
    void slop_mob_affixes$setSwell(int ticks);

    /** The swell at the start of this tick. */
    @Accessor("oldSwell")
    int slop_mob_affixes$getOldSwell();

    @Accessor("oldSwell")
    void slop_mob_affixes$setOldSwell(int ticks);

    @Accessor("DATA_IS_IGNITED")
    static EntityDataAccessor<Boolean> slop_mob_affixes$ignitedData() {
        throw new AssertionError();
    }
}
