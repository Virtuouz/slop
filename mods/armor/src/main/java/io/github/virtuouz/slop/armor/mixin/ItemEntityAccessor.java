package io.github.virtuouz.slop.armor.mixin;

import java.util.UUID;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whose an item on the ground is. */
@Mixin(ItemEntity.class)
public interface ItemEntityAccessor {
    /** Who threw it, also if they are gone. */
    @Accessor("thrower")
    UUID slopArmor$thrower();

    /** The only one who may pick it up, or null. */
    @Accessor("target")
    UUID slopArmor$target();
}
