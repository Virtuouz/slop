package io.github.virtuouz.slop.weapons.impl;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RapierEntryTest {
    @Test
    void rapierIsInTheCombatTab() {
        assertTrue(WeaponEntries.ITEMS.get("rapier").combatTab());
    }
}
