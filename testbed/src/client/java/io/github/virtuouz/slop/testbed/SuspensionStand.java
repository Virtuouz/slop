package io.github.virtuouz.slop.testbed;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LightTexture;

final class SuspensionStand {
    private static final PropMesh COURT = court();

    static void draw(WorldRenderContext context, int frame) {
        var eye = context.camera().getPosition();
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(-eye.x, Suspension.RUNNER.origin()[1] - eye.y, -eye.z);
        COURT.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
        stack.popPose();
        FigureStand.paintFigure(context, Suspension.KNIGHT, frame);
        FigureStand.paintFigure(context, Suspension.RUNNER, frame);
    }

    // Temporary paving and pad for fitting the chase before the shared set.
    private static PropMesh court() {
        var m = new PropMesh();
        m.box(0x433059, 0, -2, 0, 900, 5, 900);
        for (int x = -20; x <= 20; x++) {
            for (int z = -15; z <= 18; z++) {
                double r = Math.hypot(x + 4, z);
                int tint =
                        r < 1.6
                                ? 0x221840
                                : r < 4
                                        ? 0x73588c
                                        : r < 5 || r > 14 && r < 15
                                                ? 0xbc99cf
                                                : ((x + z) & 1) == 0 ? 0x694f89 : 0x5e4779;
                m.box(tint, x * 16, 0, z * 16, 15.6, 2, 15.6);
                if (r < 12) m.box(tint - 0x100c10, x * 16, 1.1, z * 16, 11, .2, 11);
            }
        }
        for (int x = -48; x <= 48; x++) {
            for (int z = -45; z <= 54; z++) {
                double r = Math.hypot(x + 20, z);
                if (r < 7) {
                    int color = r > 6 || r < 2 ? 0x8484cc : 0x18102d;
                    m.box(color, x * 3.2, 1.5, z * 3.2, 3.14, .5, 3.14);
                } else if (r > 25 && r < 60) {
                    int tint = 0x624681 + 0x010101 * Math.floorMod(x * 37 + z * 47 + x * z, 24);
                    m.box(tint, x * 3.2, 1.4, z * 3.2, 2.85, .4, 2.85);
                }
            }
        }
        m.box(0xa558bb, 0, 130, 281, 1000, 300, 4);
        m.box(0xeb79ef, 0, 5, 276, 1000, 9, 5);
        for (int i = -10; i <= 10; i++) {
            m.box(0x553661, i * 64, 120, 265, 15, 260, 17);
            m.box(0x725387, i * 64, 12, 265, 21, 24, 23);
        }
        return m;
    }
}
