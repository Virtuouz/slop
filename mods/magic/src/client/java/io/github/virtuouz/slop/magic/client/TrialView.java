package io.github.virtuouz.slop.magic.client;

import static io.github.virtuouz.slop.magic.SlopMagic.id;

import io.github.virtuouz.slop.core.client.fx.Motion;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.impl.cast.Ember;
import io.github.virtuouz.slop.magic.impl.cast.Recoil;
import io.github.virtuouz.slop.magic.impl.cast.StaffTrial;
import io.github.virtuouz.slop.magic.impl.cast.TrialOrnament;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class TrialView {
    private static net.minecraft.client.player.LocalPlayer sliding;
    private static SpellShape push;
    private static int step, last;

    public static boolean brace() {
        return beat >= 0
                && push != null
                && push.left() <= 8
                && sliding == Minecraft.getInstance().player;
    }

    public static void slide(net.minecraft.client.player.LocalPlayer player) {
        if (player != sliding || push == null || last == player.tickCount) return;
        last = player.tickCount;
        if (!Recoil.slide(player, push.way(), step++, push.left())) {
            push = null;
            sliding = null;
        }
    }

    private static int owner;
    private static double beamUntil = -1;

    public static double turn() {
        return now() < beamUntil ? .28 : 1;
    }

    private static double begin = -100, crack = -100;
    private static int beat = -1;
    private static long lastFlash = net.minecraft.Util.getMillis() - 1000;

    private TrialView() {}

    private static double now() {
        var client = Minecraft.getInstance();
        return client.player == null || client.player.getId() != owner
                ? Double.POSITIVE_INFINITY
                : client.player.tickCount + client.getTimer().getGameTimeDeltaPartialTick(true);
    }

    static void receive(SpellShape.View view) {
        if (view.side() != SpellShape.Side.OWN) return;
        var shape = view.shape();
        if (shape.painter().equals(id("recoil"))) {
            push = shape;
            sliding = Minecraft.getInstance().player;
            step = 0;
            last = -1;
        }
        if (shape.painter().equals(id("staff_beam"))) {
            owner = view.owner();
            beamUntil = now() + Math.min(shape.left(), 22 - shape.age());
        }
        if (shape.painter().equals(id("palm"))) {
            owner = view.owner();
            begin = shape.left() == 0 ? -100 : now() - shape.age();
            if (shape.left() == 0) beat = TrialOrnament.FIRST.cycle();
            else if (shape.hits() == 0 || beat < 0)
                beat = shape.hits() * TrialOrnament.FIRST.gap() + shape.age();
        } else if (shape.painter().equals(id("blast"))) {
            begin = -100;
            long ms = net.minecraft.Util.getMillis();
            if (ms - lastFlash >= 1000
                    && !Minecraft.getInstance().options.hideLightningFlash().get()) {
                lastFlash = ms;
                crack = now();
            }
        }
    }

    static void walk(Minecraft game) {
        if (beat < 0 || game.isPaused()) return;
        var player = game.player;
        if (player == null || player.getId() != owner) {
            beat = -1;
            return;
        }
        var kit = TrialOrnament.FIRST;
        if (!StaffTrial.marked(player.getMainHandItem())) beat = kit.cycle();
        StaffTrial.pace(player, kit.speed(beat));
        if (beat >= kit.cycle()) beat = -1;
        else {
            player.setSprinting(false);
            beat++;
        }
    }

    static boolean casting() {
        return beat >= 0;
    }

    public static double kick() {
        return ClientSettings.get().cameraJolt() ? flash() : 0;
    }

    private static double flash() {
        if (ClientSettings.get().reducedEffects()) return 0;
        double age = now() - crack;
        return age >= 0 && age < 3
                ? Motion.ease(3, 0, age) * ClientSettings.get().flashAndJolt() / 100
                : 0;
    }

    static void draw(GuiGraphics g) {
        double age = now() - begin;
        if (!ClientSettings.get().reducedEffects() && age >= 0 && age < 12) {
            int alpha =
                    (int)
                            (Motion.ease(0, 4, age)
                                    * Motion.ease(12, 6, age)
                                    * ClientSettings.get().darkening()
                                    * 1.45);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), alpha << 24 | Ember.BLACK);
        }
        int flash = (int) (flash() * 120);
        if (flash > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), flash << 24 | Ember.BLOOD);
    }
}
