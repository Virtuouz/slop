package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.impl.net.StaggerMessage;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;

/**
 * The stagger bars the server told of. A boss's is a thin bar right under its boss bar, wherever
 * that is drawn. A mob without a boss bar gets its name and the thin bar below the last boss bar.
 */
public final class ClientStagger {
    private static final int WIDTH = StaggerMessage.STEPS;

    // Vanilla's boss bars: the first one's height on the screen, and the step to the next.
    private static final int FIRST = 12;
    private static final int STEP = 19;

    private static final int MOST_ALONE = 3;

    private static final int FRAME = 0xFF0E0A0A;
    private static final int EMPTY = 0xFF2B2523;
    private static final int LOCKED = 0xFF1A1818;
    private static final int FILL = 0xFF9C8B78;
    private static final int FILL_EDGE = 0xFFD9CBB2;
    private static final int FULL = 0xFFE8502F;
    private static final int FULL_EDGE = 0xFFFFD7A0;
    private static final int PULSE = 0xFFFF8A5C;
    private static final int PULSE_EDGE = 0xFFFFFFFF;

    private static final Map<Integer, StaggerMessage> BARS = new LinkedHashMap<>();
    // The boss bars that got theirs in this frame, and where the next boss bar would be.
    private static final Set<UUID> DRAWN = new HashSet<>();
    private static int next = FIRST;

    private ClientStagger() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                StaggerMessage.TYPE,
                (message, context) -> {
                    if (message.state() == StaggerMessage.State.GONE) {
                        BARS.remove(message.entity());
                    } else {
                        BARS.put(message.entity(), message);
                    }
                });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> BARS.clear());
        HudRenderCallback.EVENT.register((graphics, delta) -> alone(graphics));
    }

    /** Called when a boss bar has been drawn. */
    public static void under(GuiGraphics graphics, int x, int y, UUID bossBar) {
        next = Math.max(next, y + STEP);
        for (StaggerMessage message : BARS.values()) {
            if (message.bossBar().filter(bossBar::equals).isPresent()) {
                draw(graphics, x, y + 5, message);
                DRAWN.add(bossBar);
                return;
            }
        }
    }

    /**
     * The bars that no boss bar took: those of mobs without one, and of bosses whose bar didn't fit
     * on the screen.
     */
    private static void alone(GuiGraphics graphics) {
        Minecraft client = Minecraft.getInstance();
        int y = next;
        next = FIRST;
        if (client.options.hideGui || client.level == null) {
            DRAWN.clear();
            return;
        }
        int shown = 0;
        for (StaggerMessage message : BARS.values()) {
            if (message.bossBar().filter(DRAWN::contains).isPresent()) {
                continue;
            }
            Entity mob = client.level.getEntity(message.entity());
            if (mob == null || shown == MOST_ALONE) {
                continue;
            }
            int x = (graphics.guiWidth() - WIDTH) / 2;
            graphics.drawCenteredString(
                    client.font, mob.getDisplayName(), graphics.guiWidth() / 2, y - 9, 0xFFFFFF);
            draw(graphics, x, y, message);
            y += STEP;
            shown++;
        }
        DRAWN.clear();
    }

    /** Five pixels high, which is what is free under a boss bar. */
    private static void draw(GuiGraphics graphics, int x, int y, StaggerMessage message) {
        boolean full = message.state() == StaggerMessage.State.FULL;
        boolean pulse = full && Util.getMillis() / 150 % 2 == 0;
        int filled = Math.min(message.filled(), WIDTH);
        // A full bar's frame lights up and reaches past the ends.
        int out = full ? 2 : 1;
        graphics.fill(
                x - out, y, x + WIDTH + out, y + 5, full ? (pulse ? PULSE_EDGE : FULL) : FRAME);
        graphics.fill(
                x,
                y + 1,
                x + WIDTH,
                y + 4,
                message.state() == StaggerMessage.State.LOCKED ? LOCKED : EMPTY);
        int edge = full ? (pulse ? PULSE_EDGE : FULL_EDGE) : FILL_EDGE;
        int body = full ? (pulse ? PULSE : FULL) : FILL;
        graphics.fill(x, y + 1, x + filled, y + 2, edge);
        graphics.fill(x, y + 2, x + filled, y + 4, body);
    }
}
