package io.github.virtuouz.slop.downed.client;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.downed.impl.DownMoves;
import io.github.virtuouz.slop.downed.impl.Holding;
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
    /** Far from the keys a player moves and fights with. */
    static final KeyMapping GIVE_UP =
            new KeyMapping(
                    "key.slop_downed.give_up",
                    GLFW.GLFW_KEY_BACKSPACE,
                    "key.categories.slop_downed");

    // The server tells of the health they get up with just after.
    private static final int RISING = 3;

    private static final Holding GIVING_UP = new Holding();

    private static long ticks;
    private static long rose = -RISING;

    /** This game's own time, for what happens between two messages. */
    static long ticks() {
        return ticks;
    }

    /** How much of the giving up is done, from 0 to 1. */
    static float givingUp(float partial) {
        return GIVING_UP.counts()
                ? Math.min(1, (GIVING_UP.ticks() + partial) / Math.max(1, giveUpTicks()))
                : 0;
    }

    static int giveUpTicks() {
        return (int) Math.round(Messages.shared().shown().giveUpSeconds() * 20);
    }

    /** Whether the player's health changes without a blow: they bleed, or have just got up. */
    public static boolean quiet(LocalPlayer player) {
        return Downed.is(player) || ticks - rose < RISING;
    }

    @Override
    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(GIVE_UP);
        SettingsReceiver.register(Messages.shared());
        ClientPlayNetworking.registerGlobalReceiver(
                Messages.State.TYPE, (message, context) -> receive(message));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            SeenDown.all().clear();
            DownMoves.forget();
        });
        DownMoves.register(SlopDownedClient::ticks);
        ClientTickEvents.END_CLIENT_TICK.register(SlopDownedClient::tick);
        WorldRenderEvents.LAST.register(Marks::look);
        HudRenderCallback.EVENT.register(DownedHud::draw);
    }

    private static void receive(Messages.State message) {
        if (message.left() < 0) {
            DownMoves.told(message.player(), null, null, ticks);
            boolean was = SeenDown.all().remove(message.player()) != null;
            LocalPlayer self = Minecraft.getInstance().player;
            if (was && self != null && self.getUUID().equals(message.player())) {
                rose = ticks;
            }
            return;
        }
        SeenDown.Seen seen =
                new SeenDown.Seen(
                        message.left(),
                        message.whole(),
                        message.done(),
                        message.takes(),
                        message.helpers(),
                        ticks);
        SeenDown.all().put(message.player(), seen);
        var level = Minecraft.getInstance().level;
        DownMoves.told(
                message.player(),
                level == null ? null : level.getPlayerByUUID(message.player()),
                seen,
                ticks);
    }

    private static void tick(Minecraft game) {
        if (!game.isPaused()) {
            ticks++;
        }
        boolean down = Downed.is(game.player);
        if (GIVING_UP.tick(down, GIVE_UP.isDown(), giveUpTicks())
                && ClientPlayNetworking.canSend(Messages.GiveUp.TYPE)) {
            ClientPlayNetworking.send(new Messages.GiveUp());
        }
        if (down && game.screen instanceof AbstractContainerScreen<?>) {
            game.player.closeContainer();
        }
    }
}
