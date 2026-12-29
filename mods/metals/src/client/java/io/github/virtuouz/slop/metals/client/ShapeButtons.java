package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.metals.impl.MetalsSettings;
import io.github.virtuouz.slop.metals.impl.anvil.Anvils;
import io.github.virtuouz.slop.metals.impl.anvil.ShapingMenu;
import io.github.virtuouz.slop.metals.impl.anvil.Smithing;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;

/** The shapes beside an anvil's screen that can be made of what lies in its slots. */
final class ShapeButtons {
    private static final int COLUMNS = 3;
    private static final int ROWS = 7;
    private static final int WIDTH = 18;
    private static final int HEIGHT = 20;
    private static final int GAP = 3;
    // Of the game's own screens.
    private static final int SCREEN_WIDTH = 176;
    private static final int SCREEN_HEIGHT = 166;
    private static final int FRAME = 5;
    private static final int TITLE = 12;

    private static final ResourceLocation PLAIN =
            ResourceLocation.withDefaultNamespace("container/stonecutter/recipe");
    private static final ResourceLocation POINTED =
            ResourceLocation.withDefaultNamespace("container/stonecutter/recipe_highlighted");
    private static final ResourceLocation REFUSED =
            ResourceLocation.withDefaultNamespace("container/stonecutter/recipe_selected");

    private final AnvilMenu menu;
    private final int left;
    private final int top;
    private final List<Shape> buttons = new ArrayList<>();
    private List<Smithing.Choice> choices = List.of();
    // What the choices were worked out from.
    private ItemStack first = ItemStack.EMPTY;
    private ItemStack second = ItemStack.EMPTY;
    private int place = -1;

    static void register() {
        ScreenEvents.AFTER_INIT.register((game, screen, width, height) -> {
            if (screen instanceof AnvilScreen anvil) {
                ShapeButtons shapes = new ShapeButtons(anvil, width, height);
                ScreenEvents.afterTick(screen).register(any -> shapes.tick());
                shapes.tick();
            }
        });
    }

    private ShapeButtons(AnvilScreen screen, int width, int height) {
        this.menu = screen.getMenu();
        left = (width + SCREEN_WIDTH) / 2 + GAP;
        top = (height - SCREEN_HEIGHT) / 2;
        // First, so that the buttons lie on it.
        Screens.getButtons(screen).add(new Frame());
        for (int i = 0; i < COLUMNS * ROWS; i++) {
            Shape shape =
                    new Shape(
                            left + FRAME + i % COLUMNS * WIDTH,
                            top + FRAME + TITLE + i / COLUMNS * HEIGHT);
            buttons.add(shape);
            Screens.getButtons(screen).add(shape);
        }
    }

    private void tick() {
        ItemStack nowFirst = menu.getSlot(AnvilMenu.INPUT_SLOT).getItem();
        ItemStack nowSecond = menu.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem();
        int nowPlace = ((ShapingMenu) menu).slop_metals$anvil();
        if (nowPlace == place
                && ItemStack.matches(nowFirst, first)
                && ItemStack.matches(nowSecond, second)) {
            return;
        }
        place = nowPlace;
        first = nowFirst.copy();
        second = nowSecond.copy();
        choices =
                Smithing.choices(
                        menu,
                        Minecraft.getInstance().level,
                        MetalsSettings.synced().shown().config());
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).show(i < choices.size() ? choices.get(i) : null);
        }
    }

    private void choose(Smithing.Choice choice) {
        ClientPlayNetworking.send(
                new Smithing.Choose(
                        menu.containerId, choice.id(), ClientSettings.get().hammerByItself()));
    }

    /** What the buttons lie on. */
    private final class Frame extends AbstractWidget {
        private Frame() {
            super(left, top, 0, 0, Component.empty());
            active = false;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
            if (choices.isEmpty()) {
                return;
            }
            int rows = (Math.min(choices.size(), buttons.size()) + COLUMNS - 1) / COLUMNS;
            int right = left + 2 * FRAME + COLUMNS * WIDTH;
            int bottom = top + 2 * FRAME + TITLE + rows * HEIGHT;
            // The game's own grey, with its light from the upper left.
            graphics.fill(left, top, right, bottom, 0xFF000000);
            graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xFF555555);
            graphics.fill(left + 1, top + 1, right - 2, bottom - 2, 0xFFFFFFFF);
            graphics.fill(left + 2, top + 2, right - 2, bottom - 2, 0xFFC6C6C6);
            var font = Minecraft.getInstance().font;
            Component title = Component.translatable("container.slop_metals.shapes");
            float scale = Math.min(1, (float) (COLUMNS * WIDTH) / font.width(title));
            graphics.pose().pushPose();
            graphics.pose().translate(left + FRAME, top + FRAME + 1, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, title, 0, 0, 0xFF404040, false);
            graphics.pose().popPose();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            // Only a background.
        }
    }

    /** One shape. What can't be made here is shown too, darker and with the reason. */
    private final class Shape extends AbstractButton {
        private Smithing.Choice choice;

        private Shape(int x, int y) {
            super(x, y, WIDTH, HEIGHT, Component.empty());
            visible = false;
        }

        private void show(Smithing.Choice now) {
            choice = now;
            visible = now != null;
            active = now != null && now.refusal().isEmpty();
            if (now == null) {
                return;
            }
            Minecraft game = Minecraft.getInstance();
            MutableComponent says = Component.empty();
            List<Component> lines = Screen.getTooltipFromItem(game, now.shaping().result());
            for (int i = 0; i < lines.size(); i++) {
                says.append(i == 0 ? "" : "\n").append(lines.get(i));
            }
            now.shaping()
                    .ingredients()
                    .forEach(part ->
                            says.append("\n")
                                    .append(
                                            Component.translatable(
                                                            "tooltip.slop_metals.takes",
                                                            part.count(),
                                                            name(part.ingredient().getItems()))
                                                    .withStyle(ChatFormatting.GRAY)));
            var config = MetalsSettings.synced().shown().config();
            var anvil = Anvils.minimum(now.shaping().metal(), config, game.level.registryAccess());
            says.append("\n")
                    .append(
                            Component.translatable(
                                            "tooltip.slop_metals.shaping",
                                            anvil.getName(),
                                            now.shaping().blows())
                                    .withStyle(ChatFormatting.GOLD));
            if (config.anvilHeat() && now.refusal().isEmpty()) {
                says.append("\n")
                        .append(
                                Component.translatable("tooltip.slop_metals.heat")
                                        .withStyle(ChatFormatting.GRAY));
            }
            now.refusal()
                    .ifPresent(why ->
                            says.append("\n").append(why.copy().withStyle(ChatFormatting.RED)));
            setMessage(now.shaping().result().getHoverName());
            setTooltip(Tooltip.create(says));
        }

        /** What of it the player has in the slots, or else the first there is. */
        private Component name(ItemStack[] items) {
            for (ItemStack item : items) {
                if (item.is(first.getItem()) || item.is(second.getItem())) {
                    return item.getHoverName();
                }
            }
            return items.length == 0 ? Component.empty() : items[0].getHoverName();
        }

        @Override
        public void onPress() {
            choose(choice);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
            if (choice == null) {
                return;
            }
            graphics.blitSprite(
                    !active ? REFUSED : isHoveredOrFocused() ? POINTED : PLAIN,
                    getX(),
                    getY(),
                    WIDTH,
                    HEIGHT);
            graphics.renderItem(choice.shaping().result(), getX() + 1, getY() + 2);
            if (!active) {
                graphics.fill(
                        getX() + 1,
                        getY() + 1,
                        getX() + WIDTH - 1,
                        getY() + HEIGHT - 1,
                        300,
                        0x90585858);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
