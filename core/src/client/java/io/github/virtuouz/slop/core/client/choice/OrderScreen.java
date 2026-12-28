package io.github.virtuouz.slop.core.client.choice;

import io.github.virtuouz.slop.core.impl.choice.ChoiceUpdate.View;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Show all places, including those beyond the limit. A fight can begin while this is open. */
final class OrderScreen extends Screen {
    private View view;

    OrderScreen(View view) {
        super(Component.translatable("slop_core.choices.order"));
        this.view = view;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Closer together where many don't fit. */
    private int step() {
        return Math.clamp((width - 16) / view.row().entries().size(), 18, 32);
    }

    private int center(int index) {
        return width / 2 + step() * index - step() * (view.row().entries().size() - 1) / 2;
    }

    @Override
    protected void init() {
        var entries = view.row().entries();
        int arrows = Math.min(22, step() - 2);
        for (int i = 0; i < entries.size() - 1; i++) {
            var left = entries.get(i);
            var right = entries.get(i + 1);
            var swap =
                    Component.translatable(
                            "slop_core.choices.swap",
                            left.icon().getHoverName(),
                            right.icon().getHoverName());
            int index = i;
            var button =
                    Button.builder(
                                    Component.literal("↔"),
                                    ignored -> ChoiceControls.swap(view, index))
                            .bounds(center(i) + (step() - arrows) / 2, height / 2 + 6, arrows, 18)
                            .tooltip(Tooltip.create(swap))
                            .build();
            button.active = !view.locked();
            addRenderableWidget(button);
        }
        addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, ignored -> onClose())
                        .bounds(width / 2 - 50, height / 2 + 42, 100, 20)
                        .build());
    }

    @Override
    public void tick() {
        var latest = ChoiceControls.view();
        if (latest.isEmpty() || !latest.get().provider().equals(view.provider())) {
            onClose();
        } else if (!latest.get().equals(view)) {
            view = latest.get();
            rebuildWidgets();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        int y = height / 2;
        int half = Math.min(13, step() / 2);
        ChoiceLooks.Look look = ChoiceLooks.of(view.provider());
        graphics.drawCenteredString(font, title, width / 2, y - 70, 0xFFFFD481);
        graphics.drawCenteredString(
                font,
                Component.translatable(
                        view.locked() ? "slop_core.choices.locked" : "slop_core.choices.hint"),
                width / 2,
                y - 53,
                0xFFE3D9C5);
        for (int i = 0; i < view.row().entries().size(); i++) {
            int x = center(i);
            var entry = view.row().entries().get(i);
            boolean awake = i < view.row().active();
            graphics.fill(x - half, y - 26, x + half, y, 0xDD110E14);
            graphics.renderOutline(x - half, y - 26, 2 * half, 26, awake ? 0xFFFFD481 : 0xFF837E86);
            look.icon(graphics, entry, x - 8, y - 21);
            if (!awake) {
                graphics.drawCenteredString(font, "z", x + 8, y - 32, 0xFFB8B6DC);
            }
            if (Math.abs(mouseX - x) < half && mouseY >= y - 26 && mouseY < y) {
                var name = entry.icon().getHoverName().copy();
                if (!awake) {
                    name.append(" · ").append(Component.translatable("slop_core.choices.asleep"));
                }
                setTooltipForNextRenderPass(name);
            }
        }
    }
}
