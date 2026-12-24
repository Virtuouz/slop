package io.github.virtuouz.slop.tooltips.client.api;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.tooltips.client.style.Styles;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Styles from another mod's code. Call these from its client code, when the client starts. To keep
 * Slop Tooltips optional, do it from a class that is only loaded if the mod is there.
 */
public final class TooltipStyles {
    private TooltipStyles() {}

    /**
     * Adds a style, written like a style file. A file with the same id in a resource pack or mod
     * takes its place.
     */
    public static void register(ResourceLocation id, JsonObject style) {
        Styles.register(id, style);
    }

    /**
     * Whether a style with this id was loaded, so that a chooser can prefer it and do without it.
     * Ask while choosing: resource packs add and remove styles while the game runs.
     */
    public static boolean exists(ResourceLocation id) {
        return Styles.exists(id);
    }

    /**
     * Chooses the style of single stacks, ahead of what the styles' own matches say. Return null to
     * leave a stack to them.
     */
    public static void choose(Function<ItemStack, ResourceLocation> chooser) {
        Styles.addChooser(chooser);
    }

    /**
     * Adds drawn parts below the text of item tooltips. Add nothing for stacks that need none.
     * Styles have to be on for this, which they are unless the player turned them off.
     */
    public static void addParts(BiConsumer<ItemStack, List<ClientTooltipComponent>> parts) {
        Styles.addParts(parts);
    }
}
