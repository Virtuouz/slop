package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.vigils.client.Noise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Ash that closes over the view from its edges, in coarse squares with a glowing rim. */
final class AshVeil {
    private static final int WIDTH = 96;
    private static final int HEIGHT = 54;
    private static final int[] ASH = {0x121011, 0x1C191A, 0x292526, 0x3A3535, 0x504A48};

    private static DynamicTexture texture;
    private static ResourceLocation id;
    private static double painted = -1;

    private AshVeil() {}

    /** From 0, where nothing is hidden, to 1, where everything is. */
    static void draw(GuiGraphics graphics, double closed) {
        if (closed <= 0) {
            return;
        }
        if (texture == null) {
            texture = new DynamicTexture(WIDTH, HEIGHT, true);
            id = Minecraft.getInstance().getTextureManager().register("slop_vigils_veil", texture);
        }
        // Half a tick is as smooth as anybody can see in squares this big.
        double now = Math.floor(ClientJourneys.now() * 2) / 2;
        if (now != painted) {
            painted = now;
            paint(texture.getPixels(), closed, now / 20);
            texture.upload();
        }
        RenderSystem.enableBlend();
        graphics.blit(
                id,
                0,
                0,
                graphics.guiWidth(),
                graphics.guiHeight(),
                0,
                0,
                WIDTH,
                HEIGHT,
                WIDTH,
                HEIGHT);
        RenderSystem.disableBlend();
    }

    private static void paint(NativeImage image, double closed, double time) {
        double front = closed * 1.25 - 0.12;
        for (int y = 0; y < HEIGHT; y++) {
            double down = Math.min(y, HEIGHT - 1 - y) / (HEIGHT / 2.0);
            for (int x = 0; x < WIDTH; x++) {
                double across = Math.min(x, WIDTH - 1 - x) / (WIDTH / 2.0);
                double inward =
                        Math.min(across * 1.25, down)
                                + (Noise.smooth(x * 0.23 + 3, y * 0.23) - 0.5) * 0.34
                                + (Noise.smooth(x * 0.8, y * 0.8, 1) - 0.5) * 0.12;
                double over = front - inward;
                image.setPixelRGBA(x, y, over <= 0 ? 0 : color(x, y, over, closed, time));
            }
        }
    }

    private static int color(int x, int y, double over, double closed, double time) {
        float glow = Noise.smooth(x * 0.9 + time * 0.6, y * 0.9 - time * 0.4);
        if (over < 0.045 && closed < 0.99) {
            return Noise.abgr(glow > 0.6F ? 0xFFCE64 : glow > 0.3F ? 0xEC6E1E : 0x78240E, 242);
        }
        if (over < 0.4 && Noise.smooth(x * 0.7, y * 0.7, 2) > 0.8F) {
            float warm = (float) (1 - over * 2.5) * (0.5F + 0.5F * glow);
            return Noise.abgr(Noise.mixColor(0x281E1C, 0xD25A1E, Math.clamp(warm, 0, 1)), 248);
        }
        double bright = 0.15 + Noise.smooth(x * 0.6, y * 0.6) * 0.55 * Math.clamp(1.2 - over, 0, 1);
        return Noise.abgr(Noise.pick(ASH, bright), 246);
    }
}
