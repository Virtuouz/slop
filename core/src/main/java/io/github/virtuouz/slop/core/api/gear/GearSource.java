package io.github.virtuouz.slop.core.api.gear;

/** Where an item that may get a roll comes from. See {@link GearDraw}. */
public enum GearSource {
    /** Chests and vaults, and what a brush digs up. */
    CHEST,
    FISHING,
    TRADE,
    /** From a mob: its loot, or what it came with. Never what a player gave it. */
    MOB,
    BOSS,
    CRAFTED
}
