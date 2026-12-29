package io.github.virtuouz.slop.combat.client.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import org.junit.jupiter.api.Test;

class AbilityKeysTest {
    private static final KeyMapping FIRST = new KeyMapping("key.slop_combat.ability.1", 49, "test");
    private static final KeyMapping SECOND =
            new KeyMapping("key.slop_combat.ability.2", 50, "test");
    private static final KeyMapping THIRD = new KeyMapping("key.slop_combat.ability.3", 51, "test");
    private static final List<KeyMapping> KEYS = List.of(FIRST, SECOND, THIRD);

    private static int press(int key, int available) {
        return AbilityKeys.route(
                InputConstants.Type.KEYSYM.getOrCreate(key),
                KEYS,
                false,
                false,
                false,
                false,
                slot -> (available & (1 << (slot - 1))) != 0);
    }

    @Test
    void eachPressUsesTheCurrentHandIncludingHoles() {
        for (int mask = 0; mask < 8; mask++) {
            for (int slot = 1; slot <= 9; slot++) {
                assertEquals((mask & (1 << (slot - 1))) == 0 ? 0 : slot, press(48 + slot, mask));
            }
        }
    }

    @Test
    void vanillaKeepsScreensSpectatorsAndCreativeToolbars() {
        var key = FIRST.getDefaultKey();
        assertEquals(0, AbilityKeys.route(key, KEYS, true, false, false, false, s -> true));
        assertEquals(0, AbilityKeys.route(key, KEYS, false, true, false, false, s -> true));
        assertEquals(0, AbilityKeys.route(key, KEYS, false, false, true, true, s -> true));
        assertEquals(1, AbilityKeys.route(key, KEYS, false, false, true, false, s -> true));
        assertEquals(1, AbilityKeys.route(key, KEYS, false, false, false, true, s -> true));
    }

    @Test
    void sharingAndRebindingPreserveEveryHotbarClick() {
        var hotbar = new KeyMapping("key.hotbar.1", 49, "test");
        var key = hotbar.getDefaultKey();
        try {
            KeyMapping.resetMapping();
            assertFalse(hotbar.same(FIRST));
            assertFalse(FIRST.same(hotbar));
            KeyMapping.click(key);
            KeyMapping.click(key);
            FIRST.setKey(InputConstants.Type.KEYSYM.getOrCreate(80));
            KeyMapping.resetMapping();
            assertEquals(0, press(49, 7));
            assertEquals(1, press(80, 7));
            assertEquals(0, press(80, 0));
            KeyMapping.click(key);
            assertTrue(hotbar.consumeClick());
            assertTrue(hotbar.consumeClick());
            assertTrue(hotbar.consumeClick());
            assertFalse(hotbar.consumeClick());
            assertFalse(FIRST.consumeClick());
        } finally {
            FIRST.setKey(key);
            KeyMapping.resetMapping();
        }
    }
}
