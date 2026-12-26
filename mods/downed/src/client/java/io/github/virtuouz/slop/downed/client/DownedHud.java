package io.github.virtuouz.slop.downed.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.downed.SlopDowned;
import io.github.virtuouz.slop.downed.impl.SeenDown;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What a player sees of it. For the one who is down: how long they have left, who helps, and how to
 * give up. For the others: who is down and where, and how far the help is.
 */
final class DownedHud {
    private static final ResourceLocation EDGES = SlopDowned.id("textures/gui/edges.png");
    private static final ResourceLocation DROP = SlopDowned.id("textures/gui/drop.png");
    private static final int DROP_WIDTH = 9;
    private static final int DROP_HEIGHT = 12;

    private static final int BONE = 0xFFD9CDB4;
    private static final int DIM = 0xFF9A9182;
    private static final int BLOOD = 0xFF9C1F1F;
    private static final int BLOOD_LIGHT = 0xFFC4423A;
    private static final int PLATE = 0xC00B090B;
    private static final int GROOVE = 0xFF241A1B;

    // From the edge of the screen, for those who are out of sight.
    private static final int MARGIN = 24;

    // Clear of the name that the game shows over them.
    private static final double ABOVE = 1.6;

    private DownedHud() {}

    static void draw(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        if (player == null || game.options.hideGui || SeenDown.all().isEmpty()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        SeenDown.Seen own = SeenDown.all().get(player.getUUID());
        for (var entry : SeenDown.all().entrySet()) {
            Player other = game.level.getPlayerByUUID(entry.getKey());
            if (other != null && other != player && other.isAlive()) {
                mark(graphics, game, other, entry.getValue(), partial);
            }
        }
        if (own != null && player.isAlive()) {
            own(graphics, game, own, partial);
        } else if (game.hitResult instanceof EntityHitResult hit) {
            UUID aimed = hit.getEntity().getUUID();
            SeenDown.Seen seen = SeenDown.all().get(aimed);
            if (seen != null && !player.isSpectator()) {
                help(graphics, game, hit.getEntity().getDisplayName(), seen, partial);
            }
        }
        RenderSystem.disableBlend();
    }

    private static float since(SeenDown.Seen seen, float partial) {
        return Math.max(0, SlopDownedClient.ticks() + partial - seen.at()) / 20;
    }

    private static float left(SeenDown.Seen seen, float partial) {
        return Math.max(0, seen.left() - since(seen, partial));
    }

    /** From 0 to 1, or below 0 if nobody helps. */
    private static float done(SeenDown.Seen seen, float partial) {
        return seen.takes() <= 0
                ? -1
                : Math.min(1, seen.done() + since(seen, partial) / seen.takes());
    }

    // ---- For the one who is down

    private static void own(
            GuiGraphics graphics, Minecraft game, SeenDown.Seen seen, float partial) {
        float left = left(seen, partial);
        float share = Mth.clamp(left / seen.whole(), 0, 1);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // Filled bars, such as those of others who are down, leave it switched off.
        RenderSystem.enableBlend();
        graphics.setColor(0.35F, 0.02F, 0.03F, 0.25F + 0.45F * (1 - share));
        graphics.blit(EDGES, 0, 0, width, height, 0, 0, 128, 128, 128, 128);
        graphics.setColor(1, 1, 1, 1);

        Font font = game.font;
        int middle = width / 2;
        int top = height - 96;
        float done = done(seen, partial);
        Component title =
                done >= 0 && !seen.helpers().isEmpty()
                        ? Component.translatable(
                                "hud.slop_downed.helped", String.join(", ", seen.helpers()))
                        : Component.translatable("hud.slop_downed.bleeding");
        graphics.drawCenteredString(font, title, middle, top, BONE);
        bar(graphics, middle - 61, top + 12, 122, 5, share, true, BLOOD, BLOOD_LIGHT);
        if (done >= 0) {
            bar(graphics, middle - 61, top + 18, 122, 3, done, false, BONE, BONE);
        }
        String seconds = String.valueOf((int) Math.ceil(left));
        graphics.drawString(font, seconds, middle + 66, top + 11, BONE);
        graphics.blit(DROP, middle - 75, top + 8, 0, 0, DROP_WIDTH, DROP_HEIGHT, 9, 12);
        graphics.drawCenteredString(
                font,
                Component.translatable(
                        "hud.slop_downed.give_up",
                        SlopDownedClient.GIVE_UP.getTranslatedKeyMessage()),
                middle,
                top + 25,
                DIM);
    }

    // ---- For the others

    private static void mark(
            GuiGraphics graphics, Minecraft game, Player other, SeenDown.Seen seen, float partial) {
        Vec3 at = other.getPosition(partial).add(0, ABOVE, 0);
        Marks.Spot spot = Marks.of(at);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float x = spot.x();
        float y = spot.y();
        float wide = 1 - 2F * MARGIN / width;
        float high = 1 - 2F * MARGIN / height;
        if (!spot.ahead()) {
            // Behind: always at an edge, on the side to turn to.
            y = Math.max(y, high);
        }
        float over = Math.max(Math.abs(x) / wide, Math.abs(y) / high);
        if (over > 1) {
            x /= over;
            y /= over;
        }
        int left = Math.round((x + 1) / 2 * width);
        int top = Math.round((y + 1) / 2 * height);
        graphics.blit(DROP, left - 4, top - 14, 0, 0, DROP_WIDTH, DROP_HEIGHT, 9, 12);
        float done = done(seen, partial);
        float share = Mth.clamp(left(seen, partial) / seen.whole(), 0, 1);
        bar(graphics, left - 16, top, 32, 3, share, true, BLOOD, BLOOD_LIGHT);
        if (done >= 0) {
            bar(graphics, left - 16, top + 4, 32, 2, done, false, BONE, BONE);
        }
        double far = Math.sqrt(game.player.distanceToSqr(other));
        if (over > 1 || far > 5) {
            graphics.drawCenteredString(
                    game.font,
                    Component.translatable(
                            "hud.slop_downed.where", other.getDisplayName(), (int) Math.round(far)),
                    left,
                    top + 8,
                    BONE);
        }
    }

    private static void help(
            GuiGraphics graphics,
            Minecraft game,
            Component name,
            SeenDown.Seen seen,
            float partial) {
        int middle = graphics.guiWidth() / 2;
        int top = graphics.guiHeight() / 2 + 14;
        float done = done(seen, partial);
        if (done < 0) {
            graphics.drawCenteredString(
                    game.font,
                    Component.translatable(
                            "hud.slop_downed.help",
                            game.options.keyUse.getTranslatedKeyMessage(),
                            name),
                    middle,
                    top,
                    BONE);
            return;
        }
        graphics.drawCenteredString(
                game.font,
                Component.translatable("hud.slop_downed.helping", name),
                middle,
                top,
                BONE);
        bar(graphics, middle - 40, top + 11, 80, 4, done, false, BONE, BONE);
    }

    /**
     * @param inward runs out from both ends to the middle, instead of filling from the left
     */
    private static void bar(
            GuiGraphics graphics,
            int x,
            int y,
            int width,
            int height,
            float share,
            boolean inward,
            int color,
            int light) {
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, PLATE);
        graphics.fill(x, y, x + width, y + height, GROOVE);
        int filled = Math.round(width * share);
        int from = inward ? x + (width - filled) / 2 : x;
        if (filled > 0) {
            graphics.fill(from, y, from + filled, y + height, color);
            graphics.fill(from, y, from + filled, y + 1, light);
        }
    }
}
