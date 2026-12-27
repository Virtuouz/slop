package io.github.virtuouz.slop.magic.api;

import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import net.minecraft.resources.ResourceLocation;

/**
 * What a spell is cast with.
 *
 * @param by the kind of source, such as {@code slop_magic:staff}
 * @param strength 1 for a clean trace with crafted items, and all that changes it multiplied: how
 *     well it was cast and the base of the items
 * @param blow the damage of one light hit of a crafted sword of the same material: 6 for iron, 8
 *     for netherite. Spells count their damage in these
 * @param rests whether the spell has to be ready, and rests afterwards
 */
public record Source(ResourceLocation by, double strength, double blow, boolean rests) {
    public static final ResourceLocation BOOK = SlopMagic.id("book");
    public static final ResourceLocation STAFF = SlopMagic.id("staff");
    public static final ResourceLocation COMMAND = SlopMagic.id("command");

    private static final double MOST_STRENGTH = 10;
    private static final double MOST_BLOW = 1000;

    public Source {
        if (!(strength >= 0 && strength <= MOST_STRENGTH) || !(blow >= 0 && blow <= MOST_BLOW)) {
            throw new IllegalArgumentException("Strength " + strength + ", blow " + blow);
        }
    }

    /**
     * From a book.
     *
     * @param trace what the trace was worth, such as 0.7 for a rough one
     * @param base the average of wand and book, where 1 is crafted
     */
    public static Source book(double trace, double base, double blow) {
        return new Source(BOOK, Math.min(trace * base, MOST_STRENGTH), blow, true);
    }

    /** From a staff, which needs no skill and is weaker for it. */
    public static Source staff(double base, double blow) {
        return new Source(
                STAFF,
                Math.min(MagicConfig.get().staffStrength() * base, MOST_STRENGTH),
                blow,
                true);
    }
}
