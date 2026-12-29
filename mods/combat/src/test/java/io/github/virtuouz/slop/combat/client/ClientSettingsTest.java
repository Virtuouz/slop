package io.github.virtuouz.slop.combat.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class ClientSettingsTest {
    @Test
    void cameraNeedsAnExplicitChoice() {
        assertFalse(ClientSettings.get().combatCamera());
        ClientSettings old = read("{\"drawn_animations\":false,\"shake\":0.25}");
        assertFalse(old.combatCamera());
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
