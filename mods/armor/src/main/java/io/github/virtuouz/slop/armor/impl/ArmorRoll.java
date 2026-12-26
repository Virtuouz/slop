package io.github.virtuouz.slop.armor.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.StoredRoll;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What was rolled on a piece of armor; see {@link StoredRoll}.
 *
 * @param tier 4 or 5 on old raised pieces only
 * @param base absent on older pieces, which keep their own numbers
 */
public record ArmorRoll(
        Optional<Integer> tier,
        Optional<ResourceLocation> rarity,
        List<RolledEffect> effects,
        List<ResourceLocation> gems,
        Optional<ArmorBase> base) {
    public ArmorRoll(
            Optional<Integer> tier,
            Optional<ResourceLocation> rarity,
            List<RolledEffect> effects,
            List<ResourceLocation> gems) {
        this(tier, rarity, effects, gems, Optional.empty());
    }

    ArmorRoll withGems(List<ResourceLocation> set) {
        return new ArmorRoll(tier, rarity, effects, List.copyOf(set), base);
    }

    ArmorRoll withBase(ArmorBase found) {
        return new ArmorRoll(tier, rarity, effects, gems, Optional.of(found));
    }

    public static final String KEY = SlopArmor.MOD_ID + ":roll";

    static final ArmorRoll NONE =
            new ArmorRoll(Optional.empty(), Optional.empty(), List.of(), List.of());

    private static final Codec<ArmorRoll> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.intRange(4, 5)
                                            .optionalFieldOf("tier")
                                            .forGetter(ArmorRoll::tier),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("rarity")
                                            .forGetter(ArmorRoll::rarity),
                                    RolledEffect.CODEC
                                            .listOf()
                                            .optionalFieldOf("effects", List.of())
                                            .forGetter(ArmorRoll::effects),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("gems", List.of())
                                            .forGetter(ArmorRoll::gems),
                                    ArmorBase.CODEC
                                            .optionalFieldOf("base")
                                            .forGetter(ArmorRoll::base))
                            .apply(i, ArmorRoll::new));

    private static final StoredRoll<ArmorRoll> STORED = new StoredRoll<>(KEY, CODEC);

    /** Whether the item was rolled, even if what is stored can't be read. */
    public static boolean present(ItemStack stack) {
        return STORED.present(stack);
    }

    public static Optional<ArmorRoll> read(ItemStack stack) {
        return STORED.read(stack);
    }

    public void write(ItemStack stack) {
        STORED.write(stack, this);
    }
}
