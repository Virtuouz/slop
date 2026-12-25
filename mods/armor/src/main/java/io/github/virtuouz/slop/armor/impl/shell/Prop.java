package io.github.virtuouz.slop.armor.impl.shell;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Something to look at that lies in the world for a while. It is never saved. */
final class Prop extends Display.ItemDisplay {
    Prop(Level level, Vec3 at, ItemStack stack, ItemDisplayContext as) {
        super(EntityType.ITEM_DISPLAY, level);
        setPos(at);
        setItemStack(stack);
        setItemTransform(as);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}
}
