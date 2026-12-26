package io.github.virtuouz.slop.armor.client;

import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.impl.trim.BeatMessage;
import io.github.virtuouz.slop.armor.impl.trim.CallHorse;
import io.github.virtuouz.slop.armor.impl.trim.KeyMessage;
import io.github.virtuouz.slop.armor.impl.trim.KeyMessage.Key;
import io.github.virtuouz.slop.armor.impl.trim.WallPass;
import io.github.virtuouz.slop.armor.impl.trim.WingBeat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.EntityHitResult;

/** Tells the server of keys that some trims wait for, and lets elytra push. */
final class TrimKeys {
    private static final int CALL_TICKS = 10;

    private static boolean pressing;
    private static boolean jumped;
    private static boolean flew;
    private static int push;
    private static int calling;

    private TrimKeys() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                BeatMessage.TYPE, (message, context) -> push = message.ticks());
        // Before the player moves, as a rocket would.
        ClientTickEvents.START_CLIENT_TICK.register(TrimKeys::push);
        ClientTickEvents.END_CLIENT_TICK.register(TrimKeys::look);
    }

    private static void push(Minecraft game) {
        if (push <= 0 || game.isPaused()) {
            return;
        }
        if (game.player == null || !game.player.isFallFlying()) {
            push = 0;
            return;
        }
        push--;
        WingBeat.push(game.player);
    }

    private static void look(Minecraft game) {
        LocalPlayer player = game.player;
        if (player == null || player.input == null) {
            pressing = false;
            calling = 0;
            return;
        }
        boolean jumps = player.input.jumping;
        // The jump that opened the elytra isn't one that beats them.
        if (jumps
                && !jumped
                && flew
                && player.isFallFlying()
                && Trims.rule(player, WingBeat.class).isPresent()) {
            send(Key.BEAT);
        }
        jumped = jumps;
        flew = player.isFallFlying();

        boolean presses =
                player.isShiftKeyDown()
                        && player.input.up
                        && player.horizontalCollision
                        && player.onGround()
                        && Trims.rule(player, WallPass.class).isPresent();
        if (presses != pressing) {
            pressing = presses;
            send(presses ? Key.PRESS : Key.LET_GO);
        }

        // Held for a moment, as a horse that nobody wanted would have to rest all the same.
        calling = calls(game, player) ? calling + 1 : 0;
        if (calling == CALL_TICKS) {
            send(Key.CALL);
        }
    }

    private static boolean calls(Minecraft game, LocalPlayer player) {
        return player.isShiftKeyDown()
                && game.options.keyUse.isDown()
                && game.screen == null
                && player.getMainHandItem().isEmpty()
                // Such as a shield in the other hand.
                && !player.isUsingItem()
                && !player.isPassenger()
                && !(game.hitResult instanceof EntityHitResult)
                && Trims.rule(player, CallHorse.class).isPresent();
    }

    private static void send(Key key) {
        if (ClientPlayNetworking.canSend(KeyMessage.TYPE)) {
            ClientPlayNetworking.send(new KeyMessage(key));
        }
    }
}
