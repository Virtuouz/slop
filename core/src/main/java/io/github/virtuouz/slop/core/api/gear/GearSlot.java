package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * Where a piece of gear is held or worn. Effect and gem files name the ones they are for in {@code
 * slots}; without it they are for weapons.
 */
public enum GearSlot implements StringRepresentable {
    WEAPON,
    HEAD,
    CHEST,
    LEGS,
    FEET,
    RING,
    NECKLACE,
    TRINKET,
    RANGED,
    MAGIC;

    public static final Codec<GearSlot> CODEC = StringRepresentable.fromEnum(GearSlot::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
