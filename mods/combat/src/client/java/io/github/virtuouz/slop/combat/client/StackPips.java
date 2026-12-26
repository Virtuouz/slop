package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.net.StacksMessage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * What full combos have earned, right below the stamina bar: a small field for each stack, and a
 * line that runs out with their time. Only with the weapon it counts for.
 */
final class StackPips {
    private static final int WIDTH = 40;

    // The stamina bar with its frame ends just above.
    private static final int BELOW_CENTER = 27;

    private static final int NEW_TICKS = 6;

    private static final int FRAME = 0xC0100C0C;
    private static final int EMPTY = 0xC0352C2A;
    private static final int FILL = 0xFFC9C2B4;
    private static final int FILL_EDGE = 0xFFEFEAE0;
    private static final int NEW = 0xFFFFFFFF;

    @Nullable private StacksMessage latest;
    private int passed;

    static void register() {
        StackPips pips = new StackPips();
        ClientPlayNetworking.registerGlobalReceiver(
                StacksMessage.TYPE,
                (message, context) -> {
                    pips.latest = message.stacks() > 0 ? message : null;
                    pips.passed = 0;
                });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> pips.latest = null);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pips.latest != null && !client.isPaused() && ++pips.passed >= pips.latest.ticks()) {
                pips.latest = null;
            }
        });
        HudRenderCallback.EVENT.register(
                (graphics, delta) -> pips.draw(graphics, delta.getGameTimeDeltaPartialTick(false)));
    }

    private static boolean holds(LocalPlayer player, StacksMessage stacks) {
        return DualWielding.of(player)
                .map(DualWielding.Pair::weapon)
                .or(() -> Movesets.of(player.registryAccess(), player.getMainHandItem()))
                .filter(found -> found.id().equals(stacks.weapon()))
                .isPresent();
    }

    private void draw(GuiGraphics graphics, float partialTick) {
        Minecraft client = Minecraft.getInstance();
        if (latest == null
                || client.options.hideGui
                || client.player == null
                || client.player.isSpectator()
                || !holds(client.player, latest)) {
            return;
        }
        int most = latest.most();
        // Whole pixels, and the row stays in the middle.
        int each = (WIDTH - most + 1) / most;
        int width = most * (each + 1) - 1;
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() / 2 + BELOW_CENTER;
        graphics.fill(x - 1, y - 1, x + width + 1, y + 5, FRAME);
        for (int i = 0; i < most; i++) {
            int left = x + i * (each + 1);
            boolean full = i < latest.stacks();
            boolean fresh = i == latest.stacks() - 1 && passed < NEW_TICKS;
            graphics.fill(left, y, left + each, y + 2, fresh ? NEW : full ? FILL : EMPTY);
            if (full) {
                graphics.fill(left, y, left + each, y + 1, fresh ? NEW : FILL_EDGE);
            }
        }
        float left = 1 - (passed + partialTick) / latest.ticks();
        int line = Math.round(width * Math.clamp(left, 0, 1));
        graphics.fill(x, y + 3, x + width, y + 4, EMPTY);
        graphics.fill(x, y + 3, x + line, y + 4, FILL);
    }
}
