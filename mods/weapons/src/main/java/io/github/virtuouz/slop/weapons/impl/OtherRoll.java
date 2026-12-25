package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The roll of vanilla's or another mod's weapon. It lives in vanilla's custom data and nothing else
 * of the item changes, so the item is still there, as it was, without this mod.
 */
record OtherRoll(
        Optional<ResourceLocation> rarity,
        List<RolledEffect> effects,
        List<ResourceLocation> gems) {
    private static final String KEY = SlopWeapons.MOD_ID + ":roll";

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
                                            .forGetter(OtherRoll::gems))
                            .apply(i, OtherRoll::new));

    /** Whether the item was rolled, even if what is stored can't be read. */
    static boolean present(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(KEY);
    }

    static Optional<OtherRoll> read(ItemStack stack) {
        if (!present(stack)) {
            return Optional.empty();
        }
        Tag tag = stack.get(DataComponents.CUSTOM_DATA).copyTag().get(KEY);
        return CODEC.parse(NbtOps.INSTANCE, tag).result();
    }

    void write(ItemStack stack) {
        Tag tag = CODEC.encodeStart(NbtOps.INSTANCE, this).getOrThrow();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.put(KEY, tag));
    }
}
