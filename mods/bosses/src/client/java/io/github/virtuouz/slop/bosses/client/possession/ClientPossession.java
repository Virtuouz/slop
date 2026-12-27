package io.github.virtuouz.slop.bosses.client.possession;

import io.github.virtuouz.slop.bosses.possession.Possessed;
import io.github.virtuouz.slop.bosses.possession.Puppet;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What being held looks and feels like in the player's own game. The server does the rest. */
public final class ClientPossession {
    private static Puppet.Attack seen = Puppet.Attack.NONE;

    private ClientPossession() {}

    public static void register() {
        EntityRendererRegistry.register(Puppet.type(), PuppetRenderer::new);
        ClientTickEvents.START_CLIENT_TICK.register(ClientPossession::ignoreKeys);
        ClientTickEvents.END_CLIENT_TICK.register(Scenes.BEFORE, ClientPossession::follow);
        HudRenderCallback.EVENT.register(
                (graphics, timer) -> draw(graphics, timer.getGameTimeDeltaPartialTick(false)));
    }

    /** The body the player looks out of, or null. */
    @Nullable
    public static Puppet body() {
        Minecraft game = Minecraft.getInstance();
        return game.player != null
                        && game.getCameraEntity() instanceof Puppet puppet
                        && puppet.owner().filter(game.player.getUUID()::equals).isPresent()
                ? puppet
                : null;
    }

    private static void ignoreKeys(Minecraft game) {
        if (body() == null) {
            return;
        }
        if (game.screen instanceof AbstractContainerScreen<?>) {
            game.player.closeContainer();
        }
        forget(game.options.keyInventory);
        forget(game.options.keyDrop);
        forget(game.options.keySwapOffhand);
        for (KeyMapping slot : game.options.keyHotbarSlots) {
            forget(slot);
        }
    }

    private static void forget(KeyMapping key) {
        while (key.consumeClick()) {
            // Pressed, and nothing happens.
        }
    }

    private static void follow(Minecraft game) {
        if (game.player == null) {
            return;
        }
        // Should the body be gone before the server's word about the view arrives.
        if (game.getCameraEntity() instanceof Puppet gone && gone.isRemoved()) {
            game.setCameraEntity(game.player);
        }
        Puppet body = body();
        if (body == null) {
            seen = Puppet.Attack.NONE;
            return;
        }
        ((Possessed) game.player).slop_bosses$setPossessed(true);
        // The world is drawn around the player, so they are kept where their body is.
        game.player.setPos(body.position());
        game.player.setDeltaMovement(Vec3.ZERO);
        // Their own hand swings along.
        if (body.attack() == Puppet.Attack.STRIKE && seen != Puppet.Attack.STRIKE) {
            game.player.swing(InteractionHand.MAIN_HAND);
        }
        seen = body.attack();
    }

    /** A still rim in the caster's color, strings from above, and the time that is left. */
    private static void draw(GuiGraphics graphics, float partialTick) {
        Puppet body = body();
        if (body == null) {
            return;
        }
        Minecraft game = Minecraft.getInstance();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int color = body.color();
        float left = body.ticksLeft(partialTick);
        float fade = Math.clamp((body.lasts() - left) / 12, 0, 1);
        int dark = FastColor.ARGB32.color((int) (190 * fade), 0x07090A);
        int clear = color & 0xFFFFFF;
        graphics.fillGradient(0, 0, width, height / 4, dark, 0);
        graphics.fillGradient(0, height * 3 / 4, width, height, 0, dark);
        int rim = height / 9;
        graphics.fillGradient(
                0, 0, width, rim, FastColor.ARGB32.color((int) (70 * fade), color), clear);
        graphics.fillGradient(
                0,
                height - rim,
                width,
                height,
                clear,
                FastColor.ARGB32.color((int) (70 * fade), color));
        // Darker to the sides, strip by strip.
        int strip = Math.max(1, width / 80);
        for (int i = 0; i < 10; i++) {
            int shade = FastColor.ARGB32.color((int) (fade * (130 - i * 13)), 0x07090A);
            graphics.fill(i * strip, 0, (i + 1) * strip, height, shade);
            graphics.fill(width - (i + 1) * strip, 0, width - i * strip, height, shade);
        }
        for (float[] string :
                new float[][] {{0.13F, 0.78F}, {0.29F, 0.42F}, {0.72F, 0.5F}, {0.86F, 0.8F}}) {
            int x = (int) (width * string[0]);
            graphics.fillGradient(
                    x,
                    0,
                    x + 1,
                    (int) (height * string[1] * fade),
                    FastColor.ARGB32.color((int) (40 * fade), color),
                    FastColor.ARGB32.color((int) (200 * fade), color));
        }
        if (game.options.hideGui) {
            return;
        }
        int bar = 120;
        int x = (width - bar) / 2;
        int y = height - 78;
        graphics.drawCenteredString(
                game.font,
                Component.translatableWithFallback(
                        "hud.slop_bosses.possessed", "Your body is not yours"),
                width / 2,
                y - 12,
                0xFF000000 | color);
        graphics.fill(x - 1, y - 1, x + bar + 1, y + 4, 0xE0000000);
        graphics.fill(
                x,
                y,
                x + (int) (bar * Math.min(1, left / body.lasts())),
                y + 3,
                0xFF000000 | color);
        graphics.drawString(
                game.font,
                String.format(Locale.ROOT, "%.0f s", Math.ceil(left / 20)),
                x + bar + 5,
                y - 3,
                0xFFDDDDDD);
    }
}
