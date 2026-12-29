package io.github.virtuouz.slop.vigils.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.vigils.obol.ObolMessages;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.Card;
import io.github.virtuouz.slop.vigils.obol.ObolMessages.Visitor;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * At the right edge of the screen: who wants to come, and the two keys that answer. It takes no
 * part of the middle and stops nobody from playing on.
 */
public final class VisitorCard {
    private static final int HEIGHT = 46;
    private static final int TEXT = 0xE0D8C8;
    private static final int DIM = 0xA89F90;

    private static final KeyMapping LET_IN = key("let_in", GLFW.GLFW_KEY_Y);
    private static final KeyMapping REFUSE = key("refuse", GLFW.GLFW_KEY_N);

    /** One that is shown, until a tick if it is a question. */
    private record Shown(Visitor visitor, int until) {}

    private static final Map<UUID, Shown> ALL = new LinkedHashMap<>();
    private static int ticks;

    private VisitorCard() {}

    private static KeyMapping key(String name, int key) {
        return new KeyMapping(
                "key.slop_vigils." + name,
                InputConstants.Type.KEYSYM,
                key,
                "key.categories.slop_vigils");
    }

    public static void register() {
        KeyBindingHelper.registerKeyBinding(LET_IN);
        KeyBindingHelper.registerKeyBinding(REFUSE);
        ClientPlayNetworking.registerGlobalReceiver(
                Visitor.TYPE,
                (visitor, context) -> {
                    ALL.remove(visitor.who());
                    if (visitor.card() == Card.GONE) {
                        return;
                    }
                    ALL.put(visitor.who(), new Shown(visitor, ticks + visitor.ticks()));
                    context.client()
                            .getSoundManager()
                            .play(
                                    SimpleSoundInstance.forUI(
                                            SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1));
                });
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(ALL::clear));
        ClientTickEvents.END_CLIENT_TICK.register(VisitorCard::tick);
        HudRenderCallback.EVENT.register((graphics, time) -> draw(graphics));
    }

    /** Questions before those who are on the way, and the first of them first. */
    private static @Nullable Shown first() {
        return ALL.values().stream()
                .filter(shown -> shown.visitor.card() == Card.ASKS)
                .findFirst()
                .orElseGet(() -> ALL.values().stream().findFirst().orElse(null));
    }

    private static void tick(Minecraft game) {
        if (!game.isPaused()) {
            ticks++;
        }
        boolean yes = pressed(LET_IN);
        boolean no = pressed(REFUSE);
        Shown shown = first();
        if (shown == null || yes == no || game.player == null) {
            return;
        }
        if (no || shown.visitor.card() == Card.ASKS) {
            ClientPlayNetworking.send(new ObolMessages.Answer(shown.visitor.who(), yes));
        }
    }

    private static boolean pressed(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) {
            pressed = true;
        }
        return pressed;
    }

    private static Component line(String key, Object... values) {
        return Component.translatable("slop_vigils.obol.card." + key, values);
    }

    private static void draw(GuiGraphics graphics) {
        Shown shown = first();
        Minecraft game = Minecraft.getInstance();
        if (shown == null || game.options.hideGui) {
            return;
        }
        Visitor visitor = shown.visitor;
        boolean asks = visitor.card() == Card.ASKS;
        Font font = game.font;
        Component says = line(asks ? "asks" : "comes", visitor.name());
        Component yes = line("yes", LET_IN.getTranslatedKeyMessage());
        Component no = line(asks ? "no" : "back", REFUSE.getTranslatedKeyMessage());
        Component more = ALL.size() > 1 ? line("more", ALL.size() - 1) : Component.empty();
        int answers = asks ? font.width(yes) + 10 + font.width(no) : font.width(no);
        int wide = Math.max(font.width(says) + 40, answers + font.width(more) + 50);
        int x = graphics.guiWidth() - wide - 4;
        int y = graphics.guiHeight() / 3 - HEIGHT / 2;
        Panel.draw(graphics, x, y, wide, HEIGHT);
        PlayerFaceRenderer.draw(graphics, ObolScreen.skin(visitor.who()), x + 9, y + 9, 16);
        graphics.drawString(font, says, x + 31, y + 10, TEXT);
        if (asks) {
            graphics.drawString(font, yes, x + 31, y + 24, 0xA8C890);
        }
        graphics.drawString(font, no, x + 31 + (asks ? font.width(yes) + 10 : 0), y + 24, 0xD88878);
        graphics.drawString(font, more, x + wide - 9 - font.width(more), y + 24, DIM);
        if (asks && visitor.ticks() > 0) {
            int left = Math.clamp(shown.until - ticks, 0, visitor.ticks());
            int full = wide - 18;
            graphics.fill(x + 9, y + 36, x + 9 + full, y + 38, Panel.HOLE);
            graphics.fill(x + 9, y + 36, x + 9 + full * left / visitor.ticks(), y + 38, 0xFF7088B4);
        }
    }
}
