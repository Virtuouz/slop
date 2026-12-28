package io.github.virtuouz.slop.fortune.impl;

import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import io.github.virtuouz.slop.fortune.SlopFortune;
import java.util.OptionalDouble;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * What one piece is worth here: the core's {@link GearWorth}, with what the config gives its
 * enchantments, which by itself is nothing.
 */
public final class Worth {
    private static final TagKey<Enchantment> STRONG =
            TagKey.create(Registries.ENCHANTMENT, SlopFortune.id("strong"));

    private Worth() {}

    /** The piece with its enchantments, or empty if it is neither weapon nor armor. */
    public static OptionalDouble of(ItemStack stack, HolderLookup.Provider registries) {
        return GearWorth.of(stack, registries, points());
    }

    /** The piece in the slot it belongs in, its enchantments left out. */
    public static OptionalDouble bare(ItemStack stack, HolderLookup.Provider registries) {
        return GearWorth.of(stack, registries);
    }

    static GearWorth.Enchantments points() {
        FortuneConfig config = SlopFortune.CONFIG.get();
        return new GearWorth.Enchantments(
                config.strongEnchantment(),
                config.otherEnchantment(),
                config.mostEnchantment(),
                STRONG);
    }
}
