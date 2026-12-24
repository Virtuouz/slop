package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.impl.net.StaminaMessage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * The player's stamina as the server last told it, drawn as a small bar below the crosshair. There
 * it is near where the eyes are in a fight and clear of everything on vanilla's HUD, whose rows
 * above the hotbar grow with armor, mounts and extra hearts.
 */
final class StaminaBar {
    private static final int WIDTH = 40;

    // Below vanilla's attack indicator, which some players have under the crosshair.
    private static final int BELOW_CENTER = 20;

    private static final int REFUSED_TICKS = 12;

    private static final int FRAME = 0xC0100C0C;
    private static final int REFUSED_FRAME = 0xFFE03A2E;
    private static final int EMPTY = 0xC0352C2A;
    private static final int FILL = 0xFFD8B25C;
    private static final int FILL_EDGE = 0xFFF3DC9A;
    private static final int BLOCKING_FRAME = 0xFFA9C4D8;
    // Too little left for a heavy attack.
    private static final int LOW = 0xFF8C6238;
    private static final int LOW_EDGE = 0xFFAD8050;

    private StaminaMessage latest = full();
    private int refused;
    // A weapon's block is up: the pose comes later, so the bar says it.
    boolean blocking;

    /** Until the server says otherwise. */
    private static StaminaMessage full() {
        return new StaminaMessage(100, 100, 20, 6);
    }

    static StaminaBar register() {
        StaminaBar bar = new StaminaBar();
        ClientPlayNetworking.registerGlobalReceiver(
                StaminaMessage.TYPE, (message, context) -> bar.latest = message);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            bar.latest = full();
            bar.refused = 0;
            bar.blocking = false;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (bar.refused > 0 && !client.isPaused()) {
                bar.refused--;
            }
        });
        HudRenderCallback.EVENT.register((graphics, delta) -> bar.draw(graphics));
        return bar;
    }

    int holdTicks() {
        return latest.holdTicks();
    }

    /** Whether a heavy attack can be paid for, as far as this game knows. */
    boolean enough(LocalPlayer player) {
        return has(player, latest.heavyCost());
    }

    /** Whether there is this much, as far as this game knows. */
    boolean has(LocalPlayer player, float cost) {
        return player.isCreative() || latest.stamina() >= cost - 0.001F;
    }

    /** A heavy attack or a roll was turned down: the bar shakes red, with a dull note. */
    void refused(Minecraft client) {
        refused = REFUSED_TICKS;
        client.getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F));
    }

    private void draw(GuiGraphics graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.options.hideGui
                || client.player == null
                || client.player.isSpectator()
                || latest.stamina() >= latest.max() && refused == 0 && !blocking) {
            return;
        }
        int shake = refused == 0 ? 0 : (refused / 2 % 2 == 0 ? 2 : -2);
        int x = (graphics.guiWidth() - WIDTH) / 2 + shake;
        int y = graphics.guiHeight() / 2 + BELOW_CENTER;
        int filled = Math.round(WIDTH * Math.clamp(latest.stamina() / latest.max(), 0, 1));
        boolean low = latest.stamina() < latest.heavyCost();
        graphics.fill(
                x - 1,
                y - 1,
                x + WIDTH + 1,
                y + 4,
                refused > 0 ? REFUSED_FRAME : blocking ? BLOCKING_FRAME : FRAME);
        graphics.fill(x, y, x + WIDTH, y + 3, EMPTY);
        graphics.fill(x, y, x + filled, y + 1, low ? LOW_EDGE : FILL_EDGE);
        graphics.fill(x, y + 1, x + filled, y + 3, low ? LOW : FILL);
        // Where a heavy attack's cost lies.
        int cost = Math.round(WIDTH * latest.heavyCost() / latest.max());
        if (cost > 0 && cost < WIDTH) {
            graphics.fill(x + cost, y, x + cost + 1, y + 3, FRAME);
        }
    }
}
