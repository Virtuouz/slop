package io.github.virtuouz.slop.testbed;

import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LightTexture;

final class BeamRecoveryStand {
    static void draw(WorldRenderContext context, int frame) {
        FigureStand.paintFigure(context, BeamRecovery.KNIGHT, frame);
        FigureStand.paintFigure(context, BeamRecovery.RUNNER, frame);
        if (Stage.cleanTake()) return;
        var eye = context.camera().getPosition();
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(-eye.x, 80 - eye.y, -eye.z);
        preview(frame).draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
        stack.popPose();
    }

    // World-space exposure and depth guides for X11. Keep the origin when the hand turns.
    private static PropMesh preview(int f) {
        var m = new PropMesh();
        var random = new Random(1053);
        double radius = 16 * BeamRecovery.core(f);
        if (radius > 0) {
            for (int i = 0; i < 34; i++) {
                double r =
                        radius
                                * (1
                                        - .25
                                                * Math.clamp((f - 2098) / 25., 0, 1)
                                                * random.nextDouble()
                                                * i
                                                / 33);
                double x = 33 - i * 3;
                for (int j = -3; j <= 3; j++) {
                    m.glow(0xfffffdf8, x, 36 + j * r * .28, -10, r * .67);
                }
                m.glow(0x95ffdcad, x, 36, -9, r * 2.1);
            }
        }
        random.setSeed(2073);
        for (int i = 0; i < 820; i++) {
            double x = 37 - random.nextDouble() * 108;
            double y = random.nextDouble() * 77;
            double z = random.nextDouble() * 65 - 47;
            double birth = 2050 + random.nextDouble() * 95;
            double age = f - birth;
            double size = .55 + random.nextDouble() * 1.5;
            double life = 55 + random.nextDouble() * 72;
            if (age < 0 || age >= life) continue;
            y += age * (.2 + .06 * Math.sin(i));
            x -= age * .115;
            size *= Math.min(1, (life - age) / 18) * (.83 + .17 * Math.sin(f * .55 + i));
            m.glow(0xffffffff, x, y, z - 2, size * 2.7);
            m.glow(0xeeffdabc, x, y, z - 2, size * 7);
            m.glow(0xffffffff, x, y, z - 3, size * 2.2);
        }
        for (int i = 0; i < 82; i++) {
            double x = random.nextDouble() * 161 - 58;
            double y = random.nextDouble() * 63;
            double z = random.nextDouble() * 88 - 76;
            int end = 2100 + random.nextInt(97);
            if (f > end) continue;
            double height = y + (f - 2085) * .24;
            m.box(0xff73efff, x, height, z, 1.6, 3, 1.6);
            m.glow(0xad29dfff, x, height, z - 2, 4);
        }
        // The cool face passes the lens just before the shaft goes out.
        if (f >= 2136 && f < 2149) {
            double y = 48 - (f - 2136) * 2.4;
            m.box(0x244677, 54, y, -106, 5, 5, 4);
            m.glow(0xff35ffe8, 54, y, -110, 9);
            for (int sign : new int[] {-1, 1}) {
                m.glow(0xffffffff, 54 + sign, y, -111, 1.6);
            }
        }
        double mint = BeamRecovery.mintSize(f);
        if (mint > 0) {
            double x = BeamRecovery.mintX(f);
            double y = 32 + (f - 2148) * .51;
            m.box(0xffbaffed, x, y, -25, mint, mint, mint);
            m.glow(0xfa43ffca, x, y, -25 - mint, 4 * mint);
            m.glow(0xffffffff, x, y, -25 - mint, 1.6 * mint);
        }
        return m;
    }
}
