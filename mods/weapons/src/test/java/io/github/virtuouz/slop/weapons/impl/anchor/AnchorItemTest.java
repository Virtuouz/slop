package io.github.virtuouz.slop.weapons.impl.anchor;

import static org.junit.jupiter.api.Assertions.*;

import io.github.virtuouz.slop.weapons.impl.WeaponEntries;
import org.junit.jupiter.api.Test;

final class AnchorItemTest {
    @Test
    void ironPartsAndTab() {
        var entry = WeaponEntries.ITEMS.get("anchor_chain");
        assertTrue(entry.combatTab());
        assertEquals("bill_anchor", entry.blade());
        assertEquals("bar_chain", entry.handle());
    }
}
