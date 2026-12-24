package io.github.virtuouz.slop.tooltips.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * The key that shows details, set under Controls. It is read straight from the keyboard, since key
 * mappings aren't updated while a screen is open.
 *
 * <p>Vanilla lets one key drive only one mapping, and Shift already sneaks. So this mapping is left
 * out of that table (see {@code KeyMappingMixin}) and takes no key from anything.
 */
public final class DetailsKey extends KeyMapping {
    public static final DetailsKey INSTANCE = new DetailsKey();

    private DetailsKey() {
        super(
                "key.slop_tooltips.details",
                GLFW.GLFW_KEY_LEFT_SHIFT,
                "key.categories.slop_tooltips");
    }

    private InputConstants.Key bound() {
        return KeyBindingHelper.getBoundKeyOf(this);
    }

    /** Either Shift, Control or Alt counts, whichever side was bound. */
    boolean held() {
        InputConstants.Key key = bound();
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return switch (key.getValue()) {
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> Screen.hasShiftDown();
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> Screen.hasControlDown();
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> Screen.hasAltDown();
            default -> InputConstants.isKeyDown(window, key.getValue());
        };
    }

    /** The key's name for the hint, without saying which side. */
    Component label() {
        return switch (bound().getValue()) {
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> Component.literal("Shift");
            default -> bound().getDisplayName();
        };
    }
}
