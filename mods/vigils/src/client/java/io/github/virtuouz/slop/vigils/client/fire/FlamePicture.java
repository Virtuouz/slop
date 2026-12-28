package io.github.virtuouz.slop.vigils.client.fire;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.core.client.look.LookClock;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.client.Noise;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * One picture that all fires share, painted anew each tick while any is seen: tongues of flame in
 * some variants, and the coals.
 */
public final class FlamePicture {
    static final int WIDTH = 256;
    static final int HEIGHT = 96;
    static final int VARIANTS = 4;
    static final int TONGUES = 4;
    static final int CELL_WIDTH = 12;
    static final int CELL_HEIGHT = 20;

    /** In the middle of a white spot. */
    public static final float WHITE_U = 98F / WIDTH;

    public static final float WHITE_V = 2F / HEIGHT;

    static final int COALS_X = 128;
    static final int COALS_HEIGHT = 32;

    /** How strong the fire is that lies open, and the one between closed hands. */
    static final float[] POWERS = {1, 0.42F};

    private static final int[] FLAME = {0xFFF6D0, 0xFFD873, 0xFFA033, 0xE85F16, 0xA82A10, 0x5A1410};
    private static final int[] HEAT = {0x141112, 0x3A120E, 0x7A1E0E, 0xC44212, 0xF28022, 0xFFC454};

    // How wide and high each tongue is beside the first.
    private static final float[][] SIZES = {{1, 1}, {0.62F, 0.66F}, {0.58F, 0.72F}, {0.7F, 0.5F}};
    private static final int WIDEST = 11;
    private static final int HIGHEST = 19;

    private static FlamePicture one;
    private static boolean seen;

    private final DynamicTexture texture;
    private final ResourceLocation id;
    // Where the coals lie: x and y of each pixel.
    private final List<int[]> coals = new ArrayList<>();

    private FlamePicture() {
        texture = new DynamicTexture(WIDTH, HEIGHT, true);
        id = Minecraft.getInstance().getTextureManager().register("slop_vigils_flames", texture);
        try (InputStream in =
                        FlamePicture.class.getResourceAsStream(
                                "/assets/slop_vigils/textures/block/embers.png");
                NativeImage embers = NativeImage.read(in)) {
            for (int y = 0; y < embers.getHeight(); y++) {
                for (int x = 0; x < embers.getWidth(); x++) {
                    if (embers.getPixelRGBA(x, y) == 0xFF0000FF) {
                        coals.add(new int[] {x, y});
                    }
                }
            }
        } catch (IOException e) {
            SlopVigils.LOGGER.error("The coals are missing", e);
        }
        NativeImage image = pixels();
        for (int y = 0; y < 4; y++) {
            for (int x = 96; x < 100; x++) {
                image.setPixelRGBA(x, y, 0xFFFFFFFF);
            }
        }
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (one != null && seen && !client.isPaused()) {
                seen = false;
                one.paint();
            }
        });
    }

    /** The picture. Asking for it keeps it moving. */
    public static ResourceLocation get() {
        if (one == null) {
            one = new FlamePicture();
            one.paint();
        }
        seen = true;
        return one.id;
    }

    static int width(int tongue, float power) {
        return Math.max(3, Math.round(WIDEST * SIZES[tongue][0] * (0.55F + 0.45F * power)));
    }

    static int height(int tongue, float power) {
        return Math.max(4, Math.round(HIGHEST * SIZES[tongue][1] * (0.3F + 0.7F * power)));
    }

    static int cellX(int tongue, int power) {
        return (power * TONGUES + tongue) * CELL_WIDTH;
    }

    private NativeImage pixels() {
        return texture.getPixels();
    }

    private void paint() {
        // Far into a world the numbers would grow too big to be smooth.
        double time = LookClock.millis() / 1000 % 10000;
        for (int variant = 0; variant < VARIANTS; variant++) {
            for (int power = 0; power < POWERS.length; power++) {
                for (int tongue = 0; tongue < TONGUES; tongue++) {
                    tongue(
                            cellX(tongue, power),
                            variant * CELL_HEIGHT,
                            tongue,
                            POWERS[power],
                            time + tongue * 3.7 + variant * 11.3,
                            5 + tongue + variant * 7);
                }
            }
        }
        for (int[] coal : coals) {
            for (int power = 0; power < POWERS.length; power++) {
                float glow =
                        POWERS[power]
                                * (0.35F
                                        + 0.75F
                                                * Noise.smooth(
                                                        coal[0] * 0.33 + time * 0.35, coal[1] * 0.4)
                                        + 0.12F * (float) Math.sin(time * 5 + coal[0]));
                pixels().setPixelRGBA(
                                COALS_X + coal[0],
                                coal[1] + power * COALS_HEIGHT,
                                Noise.abgr(Noise.pick(HEAT, glow), 255));
            }
        }
        texture.upload();
    }

    private void tongue(int left, int top, int tongue, float power, double time, int seed) {
        int width = width(tongue, power);
        int height = height(tongue, power);
        double tall = height * (0.6 + 0.4 * power) * (0.8 + 0.3 * Noise.smooth(time * 3.1, seed));
        for (int row = 0; row < height; row++) {
            int y = height - 1 - row;
            double up = y / tall;
            double middle =
                    width / 2.0
                            + Math.sin(up * 3.4 - time * 6.5 + seed * 2) * up * width * 0.13
                            + (Noise.smooth(up * 2.2 - time * 2.4, seed * 7) - 0.5)
                                    * up
                                    * width
                                    * 0.6;
            double half =
                    width
                            * 0.5
                            * Math.pow(Math.max(0, 1 - up), 0.8)
                            * (0.6 + 0.7 * Noise.smooth(seed * 3, y * 0.2 - time * 4.6))
                            * Math.min(1, (y + 2) / 4.0);
            for (int x = 0; x < width; x++) {
                pixels().setPixelRGBA(
                                left + x,
                                top + row,
                                up > 1 ? 0 : color(x, y, up, middle, half, time, seed));
            }
        }
    }

    private static int color(
            int x, int y, double up, double middle, double half, double time, int seed) {
        double inside = 1 - Math.abs(x + 0.5 - middle) / Math.max(0.6, half);
        float lick = Noise.smooth(x * 0.42 + seed * 9, y * 0.17 - time * 5.4);
        if (up > 0.45 && lick < (up - 0.3) * 0.75) {
            return 0;
        }
        inside += (lick - 0.5) * 0.5;
        if (inside < 0) {
            return 0;
        }
        double heat = inside * 1.15 - up * 0.75;
        int color =
                heat > 0.62
                        ? 0
                        : heat > 0.36
                                ? 1
                                : heat > 0.1 ? 2 : heat > -0.16 ? 3 : heat > -0.36 ? 4 : 5;
        return Noise.abgr(FLAME[color], 255);
    }
}
