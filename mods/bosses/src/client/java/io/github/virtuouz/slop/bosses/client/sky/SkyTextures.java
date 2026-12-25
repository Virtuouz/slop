package io.github.virtuouz.slop.bosses.client.sky;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.bosses.sky.SkyPattern;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Mth;

/**
 * The pixels of one break, all made here: the night behind it, the glass of a falling piece and the
 * pane itself, with its cracks and the hole.
 */
final class SkyTextures implements AutoCloseable {
    /** A star that glimmers, drawn on its own. */
    record Star(int x, int y, int rgb, float phase, float speed) {}

    private static final int[] NIGHT = {
        0x04020c, 0x090519, 0x120a2c, 0x1f0f45, 0x34155e, 0x571e70, 0x8a3680
    };
    private static final int[][] BAYER = {
        {0, 8, 2, 10}, {12, 4, 14, 6}, {3, 11, 1, 9}, {15, 7, 13, 5}
    };

    private final SkyPattern pattern;
    private final int n;
    private final int[] nightPixels;
    // What the pane shows, as ABGR, for drawing without the texture.
    final int[] shown;
    // The night in one color, for drawing without textures.
    static final int PLAIN_NIGHT = 0x0c0622;
    private boolean plain;
    final List<Star> stars = new ArrayList<>();
    final DynamicTexture night;
    final DynamicTexture glass;
    final DynamicTexture pane;

    /** The cracks and the edge of the hole as light from behind shows in them, or null. */
    private DynamicTexture leak;

    private boolean leakPainted;

    SkyTextures(SkyPattern pattern, long seed, Optional<Integer> color) {
        this.pattern = pattern;
        n = pattern.size();
        shown = new int[n * n];
        Random random = new Random(seed ^ 0x5eedL);
        nightPixels = color.map(this::flat).orElseGet(() -> nightSky(random));
        night = texture();
        glass = texture();
        pane = texture();
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                night.getPixels().setPixelRGBA(x, y, abgr(255, nightPixels[y * n + x]));
                // Mostly clear glass with a few slanting streaks of light.
                int streak = Math.floorMod(x + y * 2 + (random.nextInt(3) - 1), 61);
                int light = 222 + random.nextInt(10);
                if (streak < 5) {
                    light = 255;
                } else if (streak < 12) {
                    light = 240;
                }
                glass.getPixels().setPixelRGBA(x, y, abgr(255, light << 16 | light << 8 | light));
                pane.getPixels().setPixelRGBA(x, y, 0);
            }
        }
        night.upload();
        glass.upload();
        pane.upload();
    }

    private DynamicTexture texture() {
        return new DynamicTexture(new NativeImage(n, n, false));
    }

    @Override
    public void close() {
        night.close();
        glass.close();
        pane.close();
        if (leak != null) {
            leak.close();
        }
    }

    private int[] flat(int color) {
        int[] pixels = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float u = (x + 0.5F) / n * 2 - 1;
                float v = (y + 0.5F) / n * 2 - 1;
                // Darker toward the middle, so that it looks deep.
                float deep = Mth.clamp(0.35F + (float) Math.hypot(u, v) * 1.4F, 0, 1);
                float dither = (BAYER[y & 3][x & 3] / 16F - 0.5F) / 8;
                pixels[y * n + x] = scaled(color, Math.round((deep + dither) * 8) / 8F);
            }
        }
        return pixels;
    }

    private int[] nightSky(Random random) {
        int[] pixels = new int[n * n];
        long noiseSeed = random.nextLong();
        double tilt = random.nextDouble() * Math.PI;
        float cos = (float) Math.cos(tilt);
        float sin = (float) Math.sin(tilt);
        float scale = 192F / n;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float u = (x + 0.5F) / n * 2 - 1;
                float v = (y + 0.5F) / n * 2 - 1;
                float cloud =
                        noise(noiseSeed, x * scale / 34, y * scale / 34) * 0.6F
                                + noise(noiseSeed + 1, x * scale / 13, y * scale / 13) * 0.28F
                                + noise(noiseSeed + 2, x * scale / 5, y * scale / 5) * 0.12F;
                // A band of light across it, like a river of stars seen from far off.
                float off = (u * sin - v * cos) + (cloud - 0.5F) * 0.5F;
                float band = Math.max(0, 1 - Math.abs(off - 0.1F) * 3.2F);
                float value = (cloud - 0.47F) * 1.8F + band * 0.45F;
                float level = Mth.clamp(value, 0, 0.999F) * (NIGHT.length - 1);
                int index = (int) level;
                if (level - index > BAYER[y & 3][x & 3] / 16F) {
                    index++;
                }
                pixels[y * n + x] = NIGHT[Math.min(index, NIGHT.length - 1)];
            }
        }
        int[] colors = {0xffffff, 0xbfd4ff, 0xffe9c4, 0xd6b8ff, 0x9ff2ff};
        for (int i = 0; i < n * n / 28; i++) {
            int x = random.nextInt(n);
            int y = random.nextInt(n);
            float bright = 0.3F + 0.7F * random.nextFloat() * random.nextFloat();
            int color = colors[random.nextInt(colors.length)];
            pixels[y * n + x] = mix(pixels[y * n + x], color, bright);
        }
        for (int i = 0; i < n * n / 450; i++) {
            stars.add(
                    new Star(
                            2 + random.nextInt(n - 4),
                            2 + random.nextInt(n - 4),
                            colors[random.nextInt(colors.length)],
                            random.nextFloat() * Mth.TWO_PI,
                            0.6F + random.nextFloat() * 1.2F));
        }
        return pixels;
    }

    /**
     * Draws the pane anew.
     *
     * @param open the pieces that are not in it any more
     * @param grown how far the cracks have come from the middle
     * @param soft for players who turned flashes off: the lines are dimmer
     * @param plain the hole in one color, as it is drawn with a shader pack
     */
    void paint(BitSet open, float grown, boolean soft, boolean plain) {
        this.plain = plain;
        leakPainted = false;
        NativeImage image = pane.getPixels();
        float bright = soft ? 0.7F : 1;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                shown[y * n + x] = pixel(x, y, open, grown, bright);
                image.setPixelRGBA(x, y, shown[y * n + x]);
            }
        }
        pane.upload();
    }

    /** White, with the light as its alpha: strongest at the hole, fainter along the cracks. */
    DynamicTexture leak(BitSet open, float grown) {
        if (leak == null) {
            leak = texture();
        }
        if (leakPainted) {
            return leak;
        }
        leakPainted = true;
        float[] light = new float[n * n];
        int reach = 5;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (gone(x, y, open)) {
                    continue;
                }
                boolean edge =
                        gone(x - 1, y, open)
                                || gone(x + 1, y, open)
                                || gone(x, y - 1, open)
                                || gone(x, y + 1, open);
                float own = edge ? 1 : cracked(x, y, grown) ? 0.75F * pattern.crackLight(x, y) : 0;
                if (own <= 0) {
                    continue;
                }
                float u = (x + 0.5F) / n * 2 - 1;
                float v = (y + 0.5F) / n * 2 - 1;
                own *= Mth.clamp(1.35F - (float) Math.hypot(u, v), 0, 1);
                for (int dy = -reach; dy <= reach; dy++) {
                    for (int dx = -reach; dx <= reach; dx++) {
                        int i = (y + dy) * n + x + dx;
                        if (x + dx < 0 || x + dx >= n || y + dy < 0 || y + dy >= n) {
                            continue;
                        }
                        float near = 1 - (float) Math.hypot(dx, dy) / (reach + 1);
                        light[i] = Math.max(light[i], own * near * near);
                    }
                }
            }
        }
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                // In steps, and none over the hole itself.
                float step = gone(x, y, open) ? 0 : Mth.ceil(light[y * n + x] * 8) / 8F;
                leak.getPixels().setPixelRGBA(x, y, abgr((int) (255 * step), 0xffffff));
            }
        }
        leak.upload();
        return leak;
    }

    private boolean gone(int x, int y, BitSet open) {
        int piece = pattern.pieceAt(x, y);
        return piece >= 0 && open.get(piece);
    }

    private boolean cracked(int x, int y, float grown) {
        return x >= 0 && y >= 0 && x < n && y < n && pattern.crackAt(x, y) <= grown;
    }

    private int pixel(int x, int y, BitSet open, float grown, float bright) {
        boolean beside =
                gone(x - 1, y, open)
                        || gone(x + 1, y, open)
                        || gone(x, y - 1, open)
                        || gone(x, y + 1, open);
        if (gone(x, y, open)) {
            boolean rim =
                    !gone(x - 1, y, open)
                            || !gone(x + 1, y, open)
                            || !gone(x, y - 1, open)
                            || !gone(x, y + 1, open);
            int color = plain ? PLAIN_NIGHT : nightPixels[y * n + x];
            if (rim) {
                return abgr(255, mix(color, 0xd8f6ff, 0.92F * bright));
            }
            // The thickness of the glass, seen under the upper edge and beside the left one.
            for (int d = 2; d <= 5; d++) {
                if (!gone(x, y - d, open) || d <= 3 && !gone(x - d, y, open)) {
                    float share = d <= 3 ? 0.62F : 0.3F;
                    return abgr(255, mix(color, 0x5fa8c8, share * bright));
                }
            }
            return abgr(255, color);
        }
        if (beside) {
            return abgr((int) (235 * bright), 0xffffff);
        }
        if (cracked(x, y, grown)) {
            float light = pattern.crackLight(x, y);
            int color = mix(0x9fd8ff, 0xffffff, light * bright);
            return abgr((int) (255 * (0.35F + 0.65F * light) * (0.3F + 0.7F * bright)), color);
        }
        // A dark line under a crack and a faint shine around it, so that it reads on any sky.
        if (cracked(x, y - 1, grown) || cracked(x - 1, y, grown)) {
            return abgr(130, 0x0a0618);
        }
        if (cracked(x, y + 1, grown) && pattern.crackLight(x, y + 1) > 0.75F
                || cracked(x + 1, y, grown) && pattern.crackLight(x + 1, y) > 0.75F) {
            return abgr((int) (90 * bright), 0xbfe8ff);
        }
        int piece = pattern.pieceAt(x, y);
        float u = (x + 0.5F) / n * 2 - 1;
        float v = (y + 0.5F) / n * 2 - 1;
        float radius = (float) Math.hypot(u, v);
        if (piece >= 0 && radius < grown * 0.7F && radius < 0.7F) {
            // The pieces no longer lie flat: some catch more light, some less.
            float tilt = ((piece * 0x9E3779B1) >>> 24) / 255F * 2 - 1;
            float share = Math.abs(tilt) * (1 - radius / 0.7F) * bright;
            return abgr((int) (share * (tilt > 0 ? 55 : 70)), tilt > 0 ? 0xe4f4ff : 0x050210);
        }
        return 0;
    }

    private static float noise(long seed, float x, float y) {
        int x0 = Mth.floor(x);
        int y0 = Mth.floor(y);
        float tx = (float) Mth.smoothstep(x - x0);
        float ty = (float) Mth.smoothstep(y - y0);
        return (float)
                Mth.lerp2(
                        tx,
                        ty,
                        value(seed, x0, y0),
                        value(seed, x0 + 1, y0),
                        value(seed, x0, y0 + 1),
                        value(seed, x0 + 1, y0 + 1));
    }

    private static float value(long seed, int x, int y) {
        long h = (seed + x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL) * 0xBF58476D1CE4E5B9L;
        return (h >>> 40) / (float) (1 << 24);
    }

    static int mix(int from, int to, float share) {
        int r = (int) Mth.lerp(share, from >> 16 & 255, to >> 16 & 255);
        int g = (int) Mth.lerp(share, from >> 8 & 255, to >> 8 & 255);
        int b = (int) Mth.lerp(share, from & 255, to & 255);
        return r << 16 | g << 8 | b;
    }

    private static int scaled(int color, float by) {
        float share = Mth.clamp(by, 0, 1);
        return mix(0, color, share);
    }

    private static int abgr(int alpha, int rgb) {
        return alpha << 24 | (rgb & 255) << 16 | rgb & 0xff00 | rgb >> 16 & 255;
    }
}
