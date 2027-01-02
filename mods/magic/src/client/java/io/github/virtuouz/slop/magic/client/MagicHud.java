package io.github.virtuouz.slop.magic.client;

import io.github.virtuouz.slop.core.client.choice.ChoiceLooks;
import io.github.virtuouz.slop.magic.impl.BookPages;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Blink;
import io.github.virtuouz.slop.magic.impl.cast.Ember;
import io.github.virtuouz.slop.magic.impl.cast.Prison;
import io.github.virtuouz.slop.magic.impl.cast.StaffPowers;
import io.github.virtuouz.slop.magic.impl.cast.StaffTrial;
import io.github.virtuouz.slop.magic.impl.cast.TrialOrnament;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.data.Spell;
import io.github.virtuouz.slop.magic.impl.trace.Course;
import io.github.virtuouz.slop.magic.impl.trace.Grade;
import io.github.virtuouz.slop.magic.impl.trace.TracePoint;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The sigil in the middle of the screen, what became of it, the spell in the hand and the book's
 * spells. Thin lines without a background: the fight behind them has to stay in sight. A plain look
 * for the prototype (issue #370 has the final one).
 */
final class MagicHud {
    // The sigil still to trace, with a dark edge so that it shows before snow too.
    private static final int EDGE = 0x70101018;
    private static final int GUIDE = 0x80E8E4F0;
    private static final int GUIDE_AHEAD = 0xFFFFFFFF;
    private static final int GUIDE_DONE = 0x38E8E4F0;
    private static final int STRAY = 0xFFE0483A;
    private static final int GOLD = 0xFFFFD76A;
    private static final int ASH = 0xFF8C7F7A;
    private static final int UNREADY = 0xA08A8690;

    private static final double GUIDE_WIDTH = 0.028;
    private static final double EDGE_WIDTH = 0.06;
    private static final double PEN_WIDTH = 0.045;
    private static final double GLOW_WIDTH = 0.13;

    /** How much of the way ahead shines, as a length. */
    private static final double AHEAD = 0.9;

    /** How long the result shows, in ticks. */
    private static final double RESULT = 14;

    /** Below the crosshair, and below Slop Combat's stamina. */
    private static final int WAIT_BELOW = 44;

    private static final int ICON = 18;

    private final Tracer tracer;
    // Drawing them is cheap, laying out their lines each frame isn't.
    private final Map<ResourceLocation, Optional<Icon>> icons = new HashMap<>();

    private record Icon(Course line, int color) {}

    private MagicHud(Tracer tracer) {
        this.tracer = tracer;
    }

    static void register(Tracer tracer) {
        MagicHud hud = new MagicHud(tracer);
        ChoiceLooks.register(BookPages.ID, tracer.look(hud));
        HudRenderCallback.EVENT.register((graphics, delta) -> hud.draw(graphics));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> hud.icons.clear());
    }

    private void draw(GuiGraphics graphics) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || player.isSpectator() || client.options.hideGui) {
            return;
        }
        TrialView.draw(graphics);
        if (StaffTrial.marked(player.getMainHandItem())) {
            var slots = List.of(Blink.ID, Prison.ID, StaffPowers.BEAM, StaffPowers.DOOM);
            var kit = TrialOrnament.FIRST;
            int[] seconds = {
                kit.teleportRest() / 20,
                kit.prisonRest() / 20,
                kit.beamRest() / 20,
                kit.doomRest() / 20
            };
            for (int i = 0; i < 4; i++) {
                double ready = tracer.recharged(slots.get(i));
                int x = graphics.guiWidth() / 2 - 55 + i * 28, y = graphics.guiHeight() - 70;
                graphics.fill(x, y, x + 25, y + 12, 0x99000000 | Ember.BLACK);
                graphics.fill(x, y + 11, x + (int) (25 * ready), y + 12, 0xff000000 | Ember.EDGE);
                graphics.drawString(
                        client.font,
                        (i == 0 ? "◇" : String.valueOf(i))
                                + (ready < 1
                                        ? " " + (int) Math.ceil((1 - ready) * seconds[i])
                                        : ""),
                        x + 2,
                        y + 2,
                        ready < 1 ? 0xffbbbbbb : 0xffffffff);
            }
        }
        List<ResourceLocation> pages = MagicItems.pages(player);
        Strokes strokes = new Strokes(graphics);
        Component name = pages.isEmpty() ? null : spells(graphics, strokes, player, pages);
        Tracer.Sign sign = tracer.sign();
        if (sign != null) {
            if (tracer.phase() == Tracer.Phase.TRACING) {
                tracing(graphics, strokes, sign);
            } else {
                if (tracer.phase() == Tracer.Phase.WAITING) {
                    waiting(graphics, strokes, sign);
                }
                result(graphics, strokes, sign);
            }
        }
        strokes.finish();
        // Text has a buffer of its own, so it comes after the lines.
        if (name != null) {
            graphics.drawString(
                    client.font,
                    name,
                    graphics.guiWidth() - 4 - client.font.width(name),
                    graphics.guiHeight() - 56,
                    0xFFE8E4F0);
        }
        if (sign != null && tracer.phase() != Tracer.Phase.TRACING) {
            word(graphics, client, sign);
        }
    }

    private static Strokes.Place middle(GuiGraphics graphics) {
        double size =
                Math.min(graphics.guiWidth(), graphics.guiHeight())
                        * ClientSettings.get().sigilSize();
        return new Strokes.Place(
                graphics.guiWidth() / 2F, graphics.guiHeight() / 2F, (float) size / 2);
    }

    private static int color(Tracer.Sign sign) {
        return 0xFF000000 | sign.spell.spell().color();
    }

    private void tracing(GuiGraphics graphics, Strokes strokes, Tracer.Sign sign) {
        Strokes.Place place = middle(graphics);
        Course line = sign.line;
        int here = (int) (sign.way.share() * (line.size() - 1));
        double ahead = AHEAD * line.size() / line.length();
        strokes.line(line, place, EDGE_WIDTH, 1, i -> i < here ? 0 : EDGE);
        strokes.line(
                line,
                place,
                GUIDE_WIDTH,
                1,
                i -> i < here ? GUIDE_DONE : Strokes.mixed(GUIDE_AHEAD, GUIDE, (i - here) / ahead));
        int last = line.size() - 1;
        strokes.ring(
                place.x(line.x(last)),
                place.y(line.y(last)),
                0.07F * place.scale(),
                0.025F * place.scale(),
                1,
                GUIDE_AHEAD);
        trail(strokes, place, sign.pen.trace(), color(sign));
        float x = place.x(sign.pen.x());
        float y = place.y(sign.pen.y());
        strokes.dot(x, y, 0.055F * place.scale(), EDGE);
        strokes.dot(x, y, 0.035F * place.scale(), 0xFFFFFFFF);
    }

    // The printed guide is only one possible size and starting point.
    private static void trail(
            Strokes strokes, Strokes.Place place, List<TracePoint> drawn, int ink) {
        int count = drawn.size();
        float[] x = new float[count];
        float[] y = new float[count];
        for (int i = 0; i < count; i++) {
            TracePoint point = drawn.get(i);
            x[i] = place.x(point.x());
            y[i] = place.y(point.y());
        }
        int glow = Strokes.faded(ink, 0.22);
        strokes.line(x, y, count, (float) GLOW_WIDTH * place.scale(), i -> glow);
        strokes.line(x, y, count, (float) PEN_WIDTH * place.scale(), i -> ink);
    }

    private static int shine(Tracer.Sign sign) {
        return switch (sign.grade) {
            case FAILED -> ASH;
            case ROUGH -> Strokes.mixed(color(sign), ASH, 0.45);
            case CLEAN -> color(sign);
            case FLAWLESS -> GOLD;
        };
    }

    /** What became of it, told by color and movement first. */
    private void result(GuiGraphics graphics, Strokes strokes, Tracer.Sign sign) {
        double part = (tracer.now() - sign.ended) / RESULT;
        if (part >= 1) {
            return;
        }
        Strokes.Place place = middle(graphics);
        double left = 1 - part;
        int color = shine(sign);
        if (sign.grade == Grade.FAILED) {
            // It loses its color and falls apart.
            int count = sign.drawn.size();
            float[] x = new float[count];
            float[] y = new float[count];
            for (int i = 0; i < count; i++) {
                TracePoint point = sign.drawn.get(i);
                double falls = part * part * (0.35 + 0.25 * Math.sin(i * 1.7));
                x[i] = place.x(point.x() + 0.06 * part * Math.sin(i * 2.3));
                y[i] = place.y(point.y() + falls);
            }
            int shown = Strokes.faded(Strokes.mixed(STRAY, ASH, part * 3), left);
            strokes.line(x, y, count, (float) PEN_WIDTH * place.scale(), i -> shown);
            return;
        }
        double good = sign.grade.ordinal();
        // The better it is, the more it is the sigil itself that lights up.
        strokes.line(
                sign.line,
                place,
                0.05 * good * (1 + part),
                1,
                i -> Strokes.faded(color, left * left * 0.2 * good));
        strokes.line(
                sign.line,
                place,
                0.02 + 0.015 * good,
                1,
                i -> Strokes.faded(Strokes.mixed(0xFFFFFFFF, color, part * 3), left));
        for (int ring = 1; ring < good; ring++) {
            strokes.ring(
                    place.x(),
                    place.y(),
                    (float) ((0.7 + 0.2 * ring) * (1 + 0.5 * part)) * place.scale(),
                    0.03F * place.scale(),
                    1,
                    Strokes.faded(color, left * left * 0.8));
        }
    }

    /** One word, for the first times. */
    private void word(GuiGraphics graphics, Minecraft client, Tracer.Sign sign) {
        double part = (tracer.now() - sign.ended) / (RESULT * 1.6);
        if (part >= 0.95) {
            return;
        }
        Component word =
                Component.translatable(
                        sign.grade == Grade.FAILED ? sign.reason.key() : sign.grade.key());
        int y = (int) (middle(graphics).y(-1.12)) - client.font.lineHeight;
        graphics.drawCenteredString(
                client.font,
                word,
                graphics.guiWidth() / 2,
                Math.max(2, y),
                Strokes.faded(shine(sign), Math.min(1, (1 - part) * 2)));
    }

    /** The spell in the hand: its sigil, small, in a ring that runs out. */
    private void waiting(GuiGraphics graphics, Strokes strokes, Tracer.Sign sign) {
        float x = graphics.guiWidth() / 2F;
        float y = graphics.guiHeight() / 2F + WAIT_BELOW;
        double left = tracer.waitLeft();
        // It blinks when it is about to go.
        double alpha = left < 0.25 && tracer.now() % 6 < 3 ? 0.35 : 1;
        int color = Strokes.faded(shine(sign), alpha);
        strokes.dot(x, y, 12, 0x60101018);
        strokes.line(sign.line, new Strokes.Place(x, y, 7), 0.2, 1, i -> color);
        strokes.ring(x, y, 11.5F, 1.6F, left, color);
    }

    /** The book's spells in the corner. A sigil that is drawn whole is ready. */
    private Component spells(
            GuiGraphics graphics,
            Strokes strokes,
            LocalPlayer player,
            List<ResourceLocation> pages) {
        int active = tracer.page(pages);
        double refused = tracer.sinceRefused();
        int y = graphics.guiHeight() - 34;
        for (int i = 0; i < pages.size(); i++) {
            ResourceLocation id = pages.get(i);
            Icon icon = icons.computeIfAbsent(id, spell -> icon(player, spell)).orElse(null);
            if (icon == null) {
                continue;
            }
            float x = graphics.guiWidth() - 4 - ICON * (pages.size() - i) + ICON / 2F;
            boolean chosen = i == active;
            boolean no = chosen && refused < Tracer.REFUSED_TICKS;
            if (no) {
                x += (int) refused / 2 % 2 == 0 ? 1.5F : -1.5F;
            }
            Strokes.Place place = new Strokes.Place(x, y, chosen ? 7 : 5);
            strokes.dot(x, y, chosen ? 9 : 7, chosen ? 0x90101018 : 0x50101018);
            if (chosen) {
                strokes.ring(x, y, 9, 1, 1, no ? STRAY : 0xFFE8E4F0);
            }
            double share = tracer.recharged(id);
            double alpha = chosen ? 1 : 0.75;
            if (share < 1) {
                strokes.line(icon.line, place, 0.14, 1, p -> Strokes.faded(UNREADY, alpha * 0.6));
            }
            strokes.line(
                    icon.line,
                    place,
                    0.2,
                    share,
                    p -> Strokes.faded(share < 1 ? UNREADY | 0xFF000000 : icon.color, alpha));
        }
        return Spell.name(pages.get(active));
    }

    /** A sigil for the screen that puts the pages in order. */
    void icon(GuiGraphics graphics, ResourceLocation id, int x, int y) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        icons.computeIfAbsent(id, spell -> icon(player, spell))
                .ifPresent(icon -> {
                    Strokes strokes = new Strokes(graphics);
                    strokes.line(icon.line, new Strokes.Place(x, y, 7), 0.2, 1, p -> icon.color);
                    strokes.finish();
                });
    }

    private static Optional<Icon> icon(LocalPlayer player, ResourceLocation id) {
        return MagicData.spell(player.registryAccess(), id)
                .map(spell ->
                        new Icon(spell.sigil().course(0.08), 0xFF000000 | spell.spell().color()));
    }
}
