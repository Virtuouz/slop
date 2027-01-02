package io.github.virtuouz.slop.weapons.impl;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class WeaponGripTest {
    @Test
    void visibilityAndGripAreOptIn() {
        var row =
                JsonParser.parseString(
                                """
                                {"parts":["head","haft"],"damage":2,"speed":1}
                                """)
                        .getAsJsonObject();
        var plain = WeaponEntries.parts(row);
        assertFalse(plain.combatTab());
        assertFalse(plain.twoHanded());
        assertFalse(plain.shield());
        row.addProperty("combat_tab", true);
        row.addProperty("two_handed", true);
        row.addProperty("shield", true);
        var enabled = WeaponEntries.parts(row);
        assertTrue(enabled.combatTab());
        assertTrue(enabled.twoHanded());
        assertTrue(enabled.shield());
    }
}
