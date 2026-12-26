package io.github.virtuouz.slop.armor.impl.shell;

/**
 * The place where the lesser spells of armor (issue #316) meet the materials. A piece has room for
 * one, {@link Fit#spell}. There are none yet, so what arcane pieces would pay for them doesn't act
 * either. Weapons have a switch of their own, as their spells come sooner.
 */
public final class ArmorSpells {
    private ArmorSpells() {}

    /** Whether armor can have a spell. Once this is true, arcane pieces pay for it. */
    public static boolean exist() {
        return false;
    }
}
