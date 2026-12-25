package io.github.virtuouz.slop.weapons.impl.data;

/**
 * What a weapon gains and pays for what it is made of. Its score doesn't change: it counts the
 * whole weapon, and the damage a material takes pays for what it gives.
 *
 * @param damage factor on the damage of a hit
 * @param durability factor on the material's durability
 * @param blockLeak factor on the damage a block lets through
 * @param blockCost factor on the stamina a block costs
 * @param armor armor points while the weapon is in the main hand
 * @param knockbackResistance the same way, where 1 is all of it
 * @param spellChance how often such a weapon is found with a lesser spell
 */
public record Trade(
        double damage,
        double durability,
        double blockLeak,
        double blockCost,
        double armor,
        double knockbackResistance,
        double spellChance) {
    /** Neither gains nor pays, as metal and every weapon that isn't ours. */
    public static final Trade NONE = new Trade(1, 1, 1, 1, 0, 0, 0);

    /** A weapon of two materials: the head counts for two thirds, the handle for one. */
    public static Trade of(Trade head, Trade handle) {
        return new Trade(
                mix(head.damage, handle.damage),
                mix(head.durability, handle.durability),
                mix(head.blockLeak, handle.blockLeak),
                mix(head.blockCost, handle.blockCost),
                mix(head.armor, handle.armor),
                mix(head.knockbackResistance, handle.knockbackResistance),
                mix(head.spellChance, handle.spellChance));
    }

    public static double mix(double head, double handle) {
        // Two of the same stay exactly that.
        return head == handle ? head : (head * 2 + handle) / 3;
    }
}
