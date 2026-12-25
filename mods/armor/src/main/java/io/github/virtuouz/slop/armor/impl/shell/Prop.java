package io.github.virtuouz.slop.armor.impl.shell;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Something to look at that lies in the world for a while. It goes by itself after its time, even
 * if everyone forgot it, and is never saved.
 */
final class Prop extends Display.ItemDisplay {
    private int left;

    Prop(Level level, Vec3 at, ItemStack stack, ItemDisplayContext as, int ticks) {
        super(EntityType.ITEM_DISPLAY, level);
        setPos(at);
        setItemStack(stack);
        setItemTransform(as);
        left = ticks;
    }

    @Override
    public void tick() {
        super.tick();
        if (--left <= 0) {
            discard();
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}
}
