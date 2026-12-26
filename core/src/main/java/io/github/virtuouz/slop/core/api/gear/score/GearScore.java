package io.github.virtuouz.slop.core.api.gear.score;

import io.github.virtuouz.slop.core.api.gear.GearSource;

/**
 * How good a piece of gear is as a whole, as one number for loot: tables and drops ask for a {@link
 * ScoreRange} of it. Players never see it. 100 is a crafted piece of iron.
 *
 * <p>A score is the material's level, times what the piece rolled on top, times what the material
 * gains and pays, plus something for each effect and gem. All numbers of it are here, so weapons
 * and armor stand on one scale. Enchantments don't count, nor does the rarity itself.
 */
public final class GearScore {
    /** A crafted piece of iron. Diamond is 117 and netherite 133, as vanilla's swords are. */
    public static final double IRON = 100;

    // Damage and speed count in full, as together they are what a weapon does each second.
    // More reach is worth having, but less than as much more damage.
    private static final double REACH = 0.5;
    // Nobody wins a fight by these, and what is worn out can be repaired.
    private static final double DURABILITY = 0.1;
    private static final double BLOCK = 0.1;
    // A netherite suit has 20 points and lets a player live about five times as long. One point in
    // the hand is a small part of that.
    private static final double ARMOR = 0.015;

    // An effect is paid for with damage or armor already. This is for the choice it gives.
    private static final double EFFECT = 3;
    // A gem costs the piece nothing, so it counts for more.
    private static final double GEM = 4;

    private GearScore() {}

    /**
     * What a piece has besides its damage and speed, as factors on a crafted one.
     *
     * @param armor points it gives that its kind doesn't have, such as a weapon of bone
     */
    public record Extras(double reach, double durability, double block, double armor) {
        public static final Extras NONE = new Extras(1, 1, 1, 0);

        private double worth() {
            return Math.pow(reach, REACH)
                    * Math.pow(durability, DURABILITY)
                    * Math.pow(block, BLOCK)
                    * (1 + armor * ARMOR);
        }
    }

    /**
     * @param strength what it does, as a factor on a crafted piece of iron
     * @param effects how many it has
     * @param gems how many are set in it
     */
    public static double of(double strength, Extras extras, int effects, int gems) {
        return IRON * strength * extras.worth() + effects * EFFECT + gems * GEM;
    }

    /** The strength that gives this score, the opposite of {@link #of}. */
    public static double strength(double score, Extras extras, int effects, int gems) {
        return Math.max(0, score - effects * EFFECT - gems * GEM) / (IRON * extras.worth());
    }

    /**
     * What is asked for from a place that doesn't say. They overlap on purpose: a good find of a
     * chest is worth more than a poor one of a boss.
     */
    public static ScoreRange usual(GearSource source) {
        return switch (source) {
            // From worn copper to the best netherite a chest can hold.
            case CHEST, FISHING, TRADE, MOB, CRAFTED -> new ScoreRange(85, 165);
            // Never the poorest, and at its best what a boss gives in the middle.
            case STRONG_MOB -> new ScoreRange(100, 190);
            // Above every crafted piece. Nothing scores more than the upper end.
            case BOSS -> new ScoreRange(145, 265);
        };
    }
}
