package io.github.virtuouz.slop.combat.impl.weapon.hatchet;

import net.minecraft.core.Rotations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The marker renders the normal equipment layer, including material and trim. Its lifetime belongs
 * entirely to Torn's display.
 */
final class Worn extends ArmorStand {
    private final Display.ItemDisplay anchor;
    private final EquipmentSlot piece;

    static Worn attach(Display.ItemDisplay image, EquipmentSlot slot) {
        if (!slot.isArmor()) {
            var tag = image.saveWithoutId(new CompoundTag());
            tag.putString("item_display", "fixed");
            image.load(tag);
            return null;
        }
        var shell = new Worn(image, slot);
        if (!image.level().addFreshEntity(shell)) return null;
        image.getSlot(0).set(ItemStack.EMPTY);
        return shell;
    }

    private Worn(Display.ItemDisplay image, EquipmentSlot slot) {
        super(EntityType.ARMOR_STAND, image.level());
        anchor = image;
        piece = slot;
        var tag = saveWithoutId(new CompoundTag());
        tag.putBoolean("Marker", true);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("NoGravity", true);
        tag.putBoolean("Invulnerable", true);
        tag.putBoolean("NoBasePlate", true);
        load(tag);
        setItemSlot(slot, image.getSlot(0).get().copy());
        pose(0, false);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void tick() {
        if (anchor.isRemoved()) discard();
        else super.tick();
    }

    void pose(int age, boolean landed) {
        float pitch = landed ? 90 : 0;
        var rot = new Rotations(pitch, 0, 0);
        setHeadPose(rot);
        setBodyPose(rot);
        setLeftArmPose(rot);
        setRightArmPose(rot);
        setLeftLegPose(rot);
        setRightLegPose(rot);
        double pivot = piece == EquipmentSlot.HEAD || piece == EquipmentSlot.CHEST ? 1.44 : .73;
        double lever =
                switch (piece) {
                    case HEAD -> .22;
                    case CHEST -> -.36;
                    case LEGS -> -.22;
                    default -> -.59;
                };
        double angle = Math.toRadians(pitch);
        Vec3 pos =
                anchor.position()
                        .add(0, -pivot - lever * Math.cos(angle), -lever * Math.sin(angle));
        setPos(pos);
    }
}
