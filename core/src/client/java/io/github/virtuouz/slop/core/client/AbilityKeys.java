package io.github.virtuouz.slop.core.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.lwjgl.glfw.GLFW;

public final class AbilityKeys {
    private static final List<KeyMapping> KEYS = new ArrayList<>();
    private static final String PREFIX = "key.slop_combat.ability.";

    private AbilityKeys() {}

    private static IntPredicate press = slot -> false;

    public static MutableComponent label(int slot) {
        var binding = key(slot);
        var label = Component.literal("[" + slot);
        if (!binding.isDefault()) label.append(" · ").append(binding.getTranslatedKeyMessage());
        return label.append("] ");
    }

    public static KeyMapping key(int slot) {
        return KEYS.get(slot - 1);
    }

    /** The handler returns false to leave this key to the hotbar. */
    public static void register(String category, IntPredicate handler) {
        press = handler;
        for (int slot = 1; slot <= Abilities.SLOTS; slot++) {
            KEYS.add(
                    KeyBindingHelper.registerKeyBinding(
                            new KeyMapping(PREFIX + slot, GLFW.GLFW_KEY_0 + slot, category)));
        }
        // The constructors also put themselves in the single-key lookup.
        KeyMapping.resetMapping();
    }

    public static boolean ability(KeyMapping key) {
        return key.getName().startsWith(PREFIX);
    }

    public static boolean shared(KeyMapping a, KeyMapping b) {
        return ability(a) && b.getName().startsWith("key.hotbar.")
                || ability(b) && a.getName().startsWith("key.hotbar.");
    }

    public static boolean click(InputConstants.Key key) {
        Minecraft game = Minecraft.getInstance();
        if (game == null) return false;
        var player = game.player;
        if (player == null || game.gameMode == null || key.equals(InputConstants.UNKNOWN))
            return false;
        var options = game.options;
        return route(
                        key,
                        KEYS,
                        game.screen != null || game.getOverlay() != null,
                        player.isSpectator(),
                        player.isCreative(),
                        options.keySaveHotbarActivator.isDown()
                                || options.keyLoadHotbarActivator.isDown(),
                        press)
                != 0;
    }

    /** Zero leaves this click in vanilla's hands, including its click count. */
    public static int route(
            InputConstants.Key key,
            List<KeyMapping> bindings,
            boolean screen,
            boolean spectator,
            boolean creative,
            boolean toolbarModifier,
            IntPredicate present) {
        if (screen || spectator || creative && toolbarModifier) return 0;
        for (int i = 0; i < bindings.size(); i++) {
            if (key.equals(KeyBindingHelper.getBoundKeyOf(bindings.get(i))) && present.test(i + 1))
                return i + 1;
        }
        return 0;
    }
}
