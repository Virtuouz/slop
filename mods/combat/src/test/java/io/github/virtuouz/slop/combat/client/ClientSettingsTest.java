package io.github.virtuouz.slop.combat.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class ClientSettingsTest {
    @Test
    void openSignSwitch() {
        assertTrue(read("{}").showOpen());
        assertFalse(read("{\"show_open\":false}").showOpen());
    }

    @Test
    void cameraNeedsAnExplicitChoice() {
        assertFalse(ClientSettings.get().combatCamera());
        ClientSettings old = read("{\"drawn_animations\":false,\"shake\":0.25}");
        assertFalse(old.combatCamera());
        assertTrue(old.turnLook());
        assertTrue(old.showAbilities());
        assertEquals(18, old.abilitySize());
        ClientSettings custom =
                read(
                        """
                        {"combat_camera":true,"turn_look":false,"ability_size":15,"show_abilities":false}
                        """);
        assertTrue(custom.combatCamera());
        assertFalse(custom.turnLook());
        assertFalse(custom.showAbilities());
        assertEquals(15, custom.abilitySize());
        assertFalse(old.drawnAnimations());
        assertEquals(.25, old.shake());
        assertTrue(read("{\"combat_camera\":true}").combatCamera());
    }

    private static ClientSettings read(String json) {
        return ClientSettings.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .getOrThrow();
    }
}
