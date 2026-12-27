package io.github.virtuouz.slop.magic.impl.spell;

import io.github.virtuouz.slop.magic.SlopMagic;
import java.util.List;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What mobs go for in {@link Skin}: they can only be after something alive. It shows nothing by
 * itself, is in nobody's way and is never saved.
 */
public final class SkinEntity extends LivingEntity {
    public static final EntityType<SkinEntity> TYPE =
            EntityType.Builder.of(SkinEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .eyeHeight(1.62F)
                    .noSave()
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .build("skin");

    SkinEntity(EntityType<? extends SkinEntity> type, Level level) {
        super(type, level);
        setSilent(true);
        setNoGravity(true);
    }

    static void register() {
        Registry.register(BuiltInRegistries.ENTITY_TYPE, SlopMagic.id("skin"), TYPE);
        FabricDefaultAttributeRegistry.register(TYPE, createLivingAttributes());
    }

    /** Blows go through it. Its time ends it, and nothing else. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    /** For players and shots it isn't there. */
    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity other) {}

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return List.of();
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {}

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {}
}
