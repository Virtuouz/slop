package io.github.virtuouz.slop.graves.mixin;

import java.util.function.Consumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** To save the entities of one chunk at once. */
@Mixin(PersistentEntitySectionManager.class)
public interface EntityManagerAccessor {
    @Accessor("permanentStorage")
    EntityPersistentStorage<Entity> slopGraves$storage();

    @Invoker("storeChunkSections")
    boolean slopGraves$store(long chunk, Consumer<Entity> stored);
}
