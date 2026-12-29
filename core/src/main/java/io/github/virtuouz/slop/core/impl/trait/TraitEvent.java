package io.github.virtuouz.slop.core.impl.trait;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What a trait may react to. */
public enum TraitEvent implements StringRepresentable {
    ROLL,
    /** A hit of the player's own. It counts by its share of a whole swing. */
    HIT,
    /** The player lost health to somebody. */
    HURT,
    FULL_COMBO,
    BROKEN_COMBO,
    /** A while without a hit. For traits without Slop Combat, where nobody rolls. */
    REST;

    public static final Codec<TraitEvent> CODEC = StringRepresentable.fromEnum(TraitEvent::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
