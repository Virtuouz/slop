package io.github.virtuouz.slop.core.client.choice;

import io.github.virtuouz.slop.core.api.choice.ChoiceEntry;
import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import io.github.virtuouz.slop.core.impl.choice.ChoiceUpdate.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class ChoiceHud {
    private static final int SPACING = 23;
    private static final int GOLD = 0xFFFFD481;
    private static final int INK = 0xEE110E14;

    private ChoiceHud() {}

    static void draw(GuiGraphics graphics, View view) {
        ChoiceRow row = view.row();
        Minecraft game = Minecraft.getInstance();
        if (game.options.hideGui
                || game.screen != null
                || game.level == null
                || game.player == null
                || game.player.isSpectator()
                || !game.player.isAlive()
                || row.selected().isEmpty()) {
            return;
        }
        int chosen = row.index(row.selected().get());
        int count = Math.min(row.active(), 5);
        int start = count < row.active() ? chosen - 2 : 0;
        // Leave room for both the hotbar and the off hand, even at the largest GUI scale.
        int room = graphics.guiWidth() / 2 - 128;
        boolean vertical = room < count * SPACING * 0.7;
        float scale = vertical ? 1 : Math.min(1, (float) room / (count * SPACING));
        graphics.pose().pushPose();
        graphics.pose().translate(6, graphics.guiHeight() - 6, 0);
        graphics.pose().scale(scale, scale, 1);
        for (int i = 0; i < count; i++) {
            int index = Math.floorMod(start + i, row.active());
            int x = vertical ? 0 : i * SPACING;
            int y = vertical ? -(count - i) * SPACING : -20;
            boolean selected = index == chosen;
            if (selected && !vertical) {
                y -= 3;
            }
            slot(
                    graphics,
                    x,
                    y,
                    ChoiceLooks.of(view.provider()),
                    row.entries().get(index),
                    selected,
                    game.level.getGameTime());
        }
        graphics.pose().popPose();
    }

    private static void slot(
            GuiGraphics graphics,
            int x,
            int y,
            ChoiceLooks.Look look,
            ChoiceEntry entry,
            boolean selected,
            long now) {
        graphics.fill(x, y, x + 21, y + 21, selected ? 0xF4432D1B : INK);
        graphics.renderOutline(x, y, 21, 21, selected ? GOLD : 0xFF847363);
        if (selected) {
            graphics.renderOutline(x - 1, y - 1, 23, 23, 0xFF643C20);
            for (int dx : new int[] {0, 17}) {
                graphics.fill(x + dx, y - 1, x + dx + 4, y + 1, GOLD);
                graphics.fill(x + dx, y + 20, x + dx + 4, y + 22, GOLD);
            }
        }
        look.icon(graphics, entry, x + 2, y + 2);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        if (entry.readyAt() > now) {
            float rest =
                    Math.min(1, (float) (entry.readyAt() - now) / Math.max(1, entry.restTicks()));
            graphics.fill(x + 1, y + 1, x + 20, y + 20, 0x79080918);
            graphics.fill(x + 1, y + 18, x + 1 + (int) Math.ceil(rest * 19), y + 20, 0xFF80E6F3);
        }
        if (entry.amount() >= 0) {
            var font = Minecraft.getInstance().font;
            String amount = entry.amount() > 999 ? "999+" : Integer.toString(entry.amount());
            graphics.drawString(
                    font,
                    amount,
                    x + 20 - font.width(amount),
                    y + 10,
                    entry.amount() == 0 ? 0xFFFF8273 : 0xFFFFFFFF);
        }
        graphics.pose().popPose();
    }
}
