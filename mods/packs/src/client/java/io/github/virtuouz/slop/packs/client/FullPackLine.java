package io.github.virtuouz.slop.packs.client;

import io.github.virtuouz.slop.packs.impl.PackContents;
import io.github.virtuouz.slop.packs.impl.PackItem;
import io.github.virtuouz.slop.packs.impl.PackUpgrade;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Says at the crafting table why a pack with something in it can't be made into the next one. */
final class FullPackLine {
    private static final int GRID = 3;
    private static final int WIDTH = 176;
    private static final int COLOR = 0xFF9A7A;
    private static final int BEHIND = 0xE0120C0A;

    private FullPackLine() {}

    static void register() {
        ScreenEvents.AFTER_INIT.register((game, screen, width, height) -> {
            if (screen instanceof CraftingScreen table) {
                ScreenEvents.afterRender(screen)
                        .register((shown, graphics, x, y, partial) -> draw(game, table, graphics));
            }
        });
    }

    private static void draw(Minecraft game, CraftingScreen table, GuiGraphics graphics) {
        // The first slot is the result.
        List<ItemStack> grid =
                table.getMenu().slots.subList(1, 1 + GRID * GRID).stream()
                        .map(Slot::getItem)
                        .toList();
        ItemStack full =
                grid.stream()
                        .filter(item ->
                                item.getItem() instanceof PackItem
                                        && !PackContents.of(item).isEmpty())
                        .findFirst()
                        .orElse(ItemStack.EMPTY);
        if (full.isEmpty() || game.level == null || !refused(game, grid)) {
            return;
        }
        List<FormattedCharSequence> lines =
                game.font.split(
                        Component.translatable(
                                "message.slop_packs.not_empty", full.getHoverName()),
                        WIDTH - 8);
        // Above the table, wherever the recipe book has moved it.
        int left = (table.width - WIDTH) / 2;
        if (table.getRecipeBookComponent().isVisible() && table.width >= 379) {
            left = 177 + (table.width - WIDTH - 200) / 2;
        }
        int height = lines.size() * 10 + 6;
        int top = (table.height - 166) / 2 - height - 2;
        graphics.fill(left, top, left + WIDTH, top + height, BEHIND);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawCenteredString(
                    game.font, lines.get(i), left + WIDTH / 2, top + 4 + i * 10, COLOR);
        }
    }

    private static boolean refused(Minecraft game, List<ItemStack> grid) {
        CraftingInput input = CraftingInput.of(GRID, GRID, grid);
        return game.level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .anyMatch(recipe ->
                        recipe.value() instanceof PackUpgrade upgrade && upgrade.refuses(input));
    }
}
