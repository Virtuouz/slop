package io.github.virtuouz.slop.core.client.choice;

import io.github.virtuouz.slop.core.impl.choice.ChoicePrediction;
import io.github.virtuouz.slop.core.impl.choice.ChoiceRequest;
import io.github.virtuouz.slop.core.impl.choice.ChoiceUpdate;
import io.github.virtuouz.slop.core.impl.choice.ChoiceUpdate.View;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Only loaded when a mod brings choices. */
public final class ChoiceControls {
    private static final ChoicePrediction DISPLAY = new ChoicePrediction();
    private static final KeyMapping NEXT = key("next", GLFW.GLFW_KEY_G);
    private static final KeyMapping BACK = key("previous", GLFW.GLFW_KEY_J);
    private static final KeyMapping WHEEL = key("wheel", GLFW.GLFW_KEY_LEFT_ALT);
    private static final KeyMapping ORDER = key("order", GLFW.GLFW_KEY_K);

    private ChoiceControls() {}

    private static KeyMapping key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.slop_core." + name, code, "key.categories.slop_core"));
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                ChoiceUpdate.TYPE, (update, context) -> DISPLAY.receive(update));
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> DISPLAY.receive(new ChoiceUpdate(0, Optional.empty())));
        ClientTickEvents.START_CLIENT_TICK.register(ChoiceControls::tick);
        HudRenderCallback.EVENT.register((graphics, delta) ->
                DISPLAY.view()
                        .filter(view -> !ChoiceLooks.of(view.provider()).ownHud())
                        .ifPresent(view -> ChoiceHud.draw(graphics, view)));
    }

    private static boolean playing(Minecraft client) {
        return client.player != null
                && client.player.isAlive()
                && !client.player.isSpectator()
                && client.screen == null
                && client.getOverlay() == null
                && DISPLAY.view().isPresent()
                && ClientPlayNetworking.canSend(ChoiceRequest.TYPE);
    }

    private static void tick(Minecraft client) {
        while (NEXT.consumeClick()) {
            if (playing(client)) {
                step(1);
            }
        }
        while (BACK.consumeClick()) {
            if (playing(client)) {
                step(-1);
            }
        }
        while (ORDER.consumeClick()) {
            if (playing(client)) {
                DISPLAY.view()
                        .filter(view -> ChoiceLooks.of(view.provider()).free())
                        .ifPresent(view -> client.setScreen(new OrderScreen(view)));
            }
        }
        while (WHEEL.consumeClick()) {
            // Only holding this key counts.
        }
    }

    private static void step(int direction) {
        ChoiceLooks.Look look = ChoiceLooks.of(DISPLAY.view().orElseThrow().provider());
        if (!look.free()) {
            return;
        }
        DISPLAY.step(direction)
                .ifPresent(request -> {
                    ClientPlayNetworking.send(request);
                    look.stepped();
                });
    }

    public static boolean scroll(double amount) {
        if (!WHEEL.isDown()
                || !playing(Minecraft.getInstance())
                || DISPLAY.view().orElseThrow().row().active() == 0) {
            return false;
        }
        step(amount > 0 ? -1 : 1);
        return true;
    }

    static void swap(View shown, int left) {
        ClientPlayNetworking.send(DISPLAY.swap(shown, left));
    }

    /** The key that goes on, for a tooltip. */
    public static Component nextKey() {
        return NEXT.getTranslatedKeyMessage();
    }

    static Optional<View> view() {
        return DISPLAY.view();
    }
}
