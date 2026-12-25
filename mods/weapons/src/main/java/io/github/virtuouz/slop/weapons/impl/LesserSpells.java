package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.impl.data.Trade;
import net.minecraft.core.HolderLookup;

/**
 * The place where the lesser spells of issue #306 meet the materials. There are none yet, so what
 * arcane materials would pay for them doesn't act either.
 */
public final class LesserSpells {
    private LesserSpells() {}

    /** Whether weapons can have a spell. Once this is true, arcane weapons pay for it. */
    public static boolean exist() {
        return false;
    }

    /** How likely a weapon of these materials is found with a spell, from 0 to 1. */
    public static double chance(HolderLookup.Provider registries, WeaponData data) {
        return trade(registries, data).spellChance();
    }

    private static Trade trade(HolderLookup.Provider registries, WeaponData data) {
        // Blocks have no part in it, so it doesn't matter whether Slop Combat is there.
        return Trades.of(registries, data, true, exist());
    }
}
