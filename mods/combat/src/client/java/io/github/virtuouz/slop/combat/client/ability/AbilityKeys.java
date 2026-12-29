package io.github.virtuouz.slop.combat.client.ability;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class AbilityKeys {
    static final List<KeyMapping> KEYS = new ArrayList<>();
    private static final String PREFIX = "key.slop_combat.ability.";

    private AbilityKeys() {}

    public static void register() {
        for (int slot = 1; slot <= 3; slot++) {
            KEYS.add(
                    KeyBindingHelper.registerKeyBinding(
                            new KeyMapping(
                                    PREFIX + slot,
                                    GLFW.GLFW_KEY_0 + slot,
                                    "key.categories.slop_combat")));
        }
        // The constructors also put themselves in the single-key lookup.
        KeyMapping.resetMapping();
        AbilitySigns.register();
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
        int slot =
                route(
                        key,
                        KEYS,
                        game.screen != null || game.getOverlay() != null,
                        player.isSpectator(),
                        player.isCreative(),
                        options.keySaveHotbarActivator.isDown()
                                || options.keyLoadHotbarActivator.isDown(),
                        number -> AbilityData.slot(player, number).isPresent());
        if (slot == 0) return false;
        if (!OwnMove.ability(
                slot, Steering.of(player.input.forwardImpulse, player.input.leftImpulse))) {
            AbilitySigns.refused(slot);
        }
        return true;
    }

    /** Zero leaves this click in vanilla's hands, including its click count. */
    static int route(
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
