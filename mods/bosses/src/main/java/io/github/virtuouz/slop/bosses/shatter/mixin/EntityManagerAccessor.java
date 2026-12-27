package io.github.virtuouz.slop.bosses.shatter.mixin;

import java.util.function.Consumer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PersistentEntitySectionManager.class)
public interface EntityManagerAccessor {
    @Accessor("permanentStorage")
    EntityPersistentStorage<?> slopBosses$permanentStorage();

    @Invoker("storeChunkSections")
    boolean slopBosses$store(long chunk, Consumer<EntityAccess> done);
}
