package io.github.virtuouz.slop.downed.client;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.downed.impl.Messages;
import io.github.virtuouz.slop.downed.impl.SeenDown;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

public final class SlopDownedClient implements ClientModInitializer {
    /** Far from the keys a player moves and fights with, as it acts at once. */
    static final KeyMapping GIVE_UP =
            new KeyMapping(
                    "key.slop_downed.give_up",
                    GLFW.GLFW_KEY_BACKSPACE,
                    "key.categories.slop_downed");

    // The server tells of the health they get up with just after.
    private static final int RISING = 3;

    private static long ticks;
    private static long rose = -RISING;

    /** This game's own time, for what happens between two messages. */
    static long ticks() {
        return ticks;
    }

    /** Whether the player's health changes without a blow: they bleed, or have just got up. */
    public static boolean quiet(LocalPlayer player) {
        return Downed.is(player) || ticks - rose < RISING;
    }

    @Override
    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(GIVE_UP);
        SettingsReceiver.register(Messages.wayItems());
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.State.TYPE, (message, context) -> receive(message));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SeenDown.all().clear());
        ClientTickEvents.END_CLIENT_TICK.register(SlopDownedClient::tick);
        WorldRenderEvents.LAST.register(Marks::look);
        HudRenderCallback.EVENT.register(DownedHud::draw);
    }

    private static void receive(Messages.State message) {
        if (message.left() < 0) {
            boolean was = SeenDown.all().remove(message.player()) != null;
            LocalPlayer self = Minecraft.getInstance().player;
            if (was && self != null && self.getUUID().equals(message.player())) {
                rose = ticks;
            }
            return;
        }
        SeenDown.all()
                .put(
                        message.player(),
                        new SeenDown.Seen(
                                message.left(),
                                message.whole(),
                                message.done(),
                                message.takes(),
                                message.helpers(),
                                ticks));
    }

    private static void tick(Minecraft game) {
        if (!game.isPaused()) {
            ticks++;
        }
        boolean down = Downed.is(game.player);
        while (GIVE_UP.consumeClick()) {
            if (down && ClientPlayNetworking.canSend(Messages.GiveUp.TYPE)) {
                ClientPlayNetworking.send(new Messages.GiveUp());
            }
        }
        if (down && game.screen instanceof AbstractContainerScreen<?>) {
            game.player.closeContainer();
        }
    }
}
