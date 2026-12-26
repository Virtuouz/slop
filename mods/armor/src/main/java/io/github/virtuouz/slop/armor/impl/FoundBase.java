package io.github.virtuouz.slop.armor.impl;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.score.Range;
import net.minecraft.core.HolderLookup;

/** One percentage for the whole piece. A missing file leaves it as good as crafted. */
public record FoundBase(Range level) {
    static final Codec<FoundBase> CODEC =
            DataCodecs.strict(
                    Range.codec("level", 0.1, 10)
                            .fieldOf("level")
                            .xmap(FoundBase::new, FoundBase::level)
                            .codec(),
                    "level");

    public static Range of(HolderLookup.Provider registries, GearSource source) {
        return source == GearSource.CRAFTED
                ? Range.ONE
                : Loaded.get(
                                registries,
                                ArmorRegistries.FOUND_BASES,
                                SlopArmor.id(source.getSerializedName()))
                        .map(FoundBase::level)
                        .orElse(Range.ONE);
    }
}
