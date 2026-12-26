package io.github.virtuouz.slop.bosses.client.beam;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** The beam's pixel art, made here: white, so that the drawing gives it its color. */
public final class BeamTextures {
    static final int FLAMES = 8;

    private static ResourceLocation glow;
    static ResourceLocation streaks;
    static ResourceLocation hatch;
    static ResourceLocation flame;
    static ResourceLocation plain;

    private BeamTextures() {}

    /** A round light in rings of pixels. */
    public static ResourceLocation glow() {
        make();
        return glow;
    }

    /** Slanted bars: ground that kills. */
    public static ResourceLocation hatch() {
        make();
        return hatch;
    }

    public static ResourceLocation plain() {
        make();
        return plain;
    }

    static void make() {
        if (streaks != null) {
            return;
        }
        streaks = register("beam_streaks", streaks());
        hatch = register("beam_hatch", bars());
        glow = register("beam_glow", light());
        flame = register("beam_flame", flame());
        plain = register("beam_plain", image(1, 1, (x, y) -> 255));
    }

    private interface Alpha {
        int at(int x, int y);
    }

    private static NativeImage image(int width, int height, Alpha alpha) {
        NativeImage image = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setPixelRGBA(x, y, Math.clamp(alpha.at(x, y), 0, 255) << 24 | 0xFFFFFF);
            }
        }
        return image;
    }

    private static ResourceLocation register(String name, NativeImage image) {
        ResourceLocation id = SlopBosses.id("textures/generated/" + name);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
        return id;
    }

    /** Lengthwise strands of light, in four steps. It tiles. */
    private static NativeImage streaks() {
        int width = 16;
        int height = 64;
        int[][] value = new int[width][height];
        Random random = new Random(171);
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                value[x][y] = 110;
            }
        }
        for (int i = 0; i < 46; i++) {
            int x = random.nextInt(width);
            int y = random.nextInt(height);
            int length = 6 + random.nextInt(22);
            int light = random.nextInt(3) == 0 ? 255 : 185;
            for (int k = 0; k < length; k++) {
                boolean tail = k < 2 || k > length - 4;
                value[x][(y + k) % height] = tail ? (light + 110) / 2 : light;
            }
        }
        return image(width, height, (x, y) -> value[x][y]);
    }

    /** Slanted bars, so that the warning is a pattern and not only a color. */
    private static NativeImage bars() {
        return image(
                16,
                16,
                (x, y) -> {
                    int at = (x + y) % 16;
                    return at < 6 ? 255 : at == 6 || at == 15 ? 130 : 0;
                });
    }

    /** A round light in rings of pixels. */
    private static NativeImage light() {
        return image(
                32,
                32,
                (x, y) -> {
                    double away = Math.hypot(x - 15.5, y - 15.5) / 16;
                    double light = Math.max(0, 1 - away);
                    int step = (int) Math.ceil(light * 6);
                    return step >= 4 ? 255 : step * 60;
                });
    }

    /** Tongues of fire, one frame below the other. */
    private static NativeImage flame() {
        int size = 16;
        int[][] value = new int[size][size * FLAMES];
        for (int frame = 0; frame < FLAMES; frame++) {
            double turn = frame * Math.PI * 2 / FLAMES;
            for (int x = 0; x < size; x++) {
                double tall =
                        7
                                + 3.5 * Math.sin(x * 0.9 + turn)
                                + 2.5 * Math.sin(x * 2.3 - turn * 2)
                                + 2 * Math.sin(x * 4.1 + turn * 3);
                tall *= 1 - Math.pow((x - 7.5) / 9, 4);
                for (int y = 0; y < size; y++) {
                    double up = size - 1 - y;
                    if (up < tall) {
                        value[x][frame * size + y] =
                                up < tall * 0.45 ? 255 : up < tall * 0.75 ? 200 : 120;
                    }
                }
            }
        }
        return image(size, size * FLAMES, (x, y) -> value[x][y]);
    }
}
