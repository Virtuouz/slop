package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Presses keys for {@link BossShots}, as a player's hands would: {@code press <key> <ticks>}, such
 * as {@code press key.attack 1}. The names are those of the controls in the options.
 */
final class Keys {
    private static final Logger LOGGER = LoggerFactory.getLogger("keys");
    private static final Map<KeyMapping, Integer> HELD = new HashMap<>();

    private Keys() {}

    /** Whether the step was one of this class's. */
    static boolean run(Minecraft game, String line) {
        if (line.startsWith("bind ")) {
            String[] binding = line.split(" ");
            Arrays.stream(game.options.keyMappings)
                    .filter(key -> key.getName().equals(binding[1]))
                    .findFirst()
                    .orElseThrow()
                    .setKey(InputConstants.getKey(binding[2]));
            KeyMapping.resetMapping();
            return true;
        }
        if (!line.startsWith("press ")) {
            return false;
        }
        String[] parts = line.split(" ");
        Arrays.stream(game.options.keyMappings)
                .filter(key -> key.getName().equals(parts[1]))
                .findFirst()
                .ifPresentOrElse(
                        key -> {
                            key.setDown(true);
                            KeyMapping.click(KeyBindingHelper.getBoundKeyOf(key));
                            HELD.put(key, Integer.valueOf(parts[2]));
                        },
                        () -> LOGGER.warn("error: there is no key {}", parts[1]));
        return true;
    }

    /** Lets go of those that were held long enough. */
    static void tick() {
        HELD.replaceAll((key, left) -> left - 1);
        HELD.entrySet()
                .removeIf(held -> {
                    if (held.getValue() < 0) {
                        held.getKey().setDown(false);
                        return true;
                    }
                    // The game lets go of all keys when its window loses the focus.
                    held.getKey().setDown(true);
                    return false;
                });
    }
}
