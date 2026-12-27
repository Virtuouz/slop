package io.github.virtuouz.slop.magic.api;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * What a spell's strength changes. Each spell names one or more, and all its numbers of that sort.
 */
public enum Grows implements StringRepresentable {
    DAMAGE("damage"),
    /** How long something lasts. Never a warning or a rest. */
    TIME("time"),
    /** How far something reaches, flies or carries. */
    RANGE("range"),
    /** How wide something is. */
    SIZE("size"),
    /** How much something that stands can take. */
    TOUGHNESS("toughness");

    public static final Codec<Grows> CODEC = StringRepresentable.fromEnum(Grows::values);

    private final String name;

    Grows(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
