package io.github.virtuouz.slop.core.client.choice;

import io.github.virtuouz.slop.core.api.choice.ChoiceEntry;
import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** What a mod shows of its row in the player's own game, if an item for each entry isn't enough. */
public final class ChoiceLooks {
    private static final Look PLAIN = new Look() {};
    private static final Map<ResourceLocation, Look> LOOKS = new HashMap<>();

    private ChoiceLooks() {}

    public interface Look {
        /** Draws an entry into 16 by 16 pixels. */
        default void icon(GuiGraphics graphics, ChoiceEntry entry, int x, int y) {
            graphics.renderItem(entry.icon(), x, y);
        }

        /** Whether the mod shows the row in its own HUD, so that the core doesn't. */
        default boolean ownHud() {
            return false;
        }

        /** Whether the player may go on just now. The keys do nothing in the meantime. */
        default boolean free() {
            return true;
        }

        /** The player went on, for a sound. */
        default void stepped() {}
    }

    /** Register at client startup, with the ID of the provider. */
    public static void register(ResourceLocation provider, Look look) {
        if (LOOKS.putIfAbsent(provider, look) != null) {
            throw new IllegalStateException("There is already a look for " + provider);
        }
    }

    /** The row as the player sees it, a step ahead of the server. Empty if it isn't theirs now. */
    public static Optional<ChoiceRow> row(ResourceLocation provider) {
        return ChoiceControls.view().filter(v -> v.provider().equals(provider)).map(v -> v.row());
    }

    static Look of(ResourceLocation provider) {
        return LOOKS.getOrDefault(provider, PLAIN);
    }
}
