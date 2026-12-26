package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.StoredRoll;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The roll of vanilla's or another mod's weapon, see {@link StoredRoll}.
 *
 * @param base what was rolled on the item's own numbers. Without one they are as the item has them
 */
record OtherRoll(
        Optional<ResourceLocation> rarity,
        List<RolledEffect> effects,
        List<ResourceLocation> gems,
        Optional<Base> base) {

    static final String KEY = SlopWeapons.MOD_ID + ":roll";

    private static final Codec<OtherRoll> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("rarity")
                                            .forGetter(OtherRoll::rarity),
                                    RolledEffect.CODEC
                                            .listOf()
                                            .optionalFieldOf("effects", List.of())
                                            .forGetter(OtherRoll::effects),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("gems", List.of())
                                            .forGetter(OtherRoll::gems),
                                    Base.CODEC.optionalFieldOf("base").forGetter(OtherRoll::base))
                            .apply(i, OtherRoll::new));

    private static final StoredRoll<OtherRoll> STORED = new StoredRoll<>(KEY, CODEC);

    /** Whether the item was rolled, even if what is stored can't be read. */
    static boolean present(ItemStack stack) {
        return STORED.present(stack);
    }

    static Optional<OtherRoll> read(ItemStack stack) {
        return STORED.read(stack);
    }

    void write(ItemStack stack) {
        STORED.write(stack, this);
    }
}
