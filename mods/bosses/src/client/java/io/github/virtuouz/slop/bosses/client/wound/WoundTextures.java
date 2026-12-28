package io.github.virtuouz.slop.bosses.client.wound;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.wound.WoundLook;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/**
 * The pixel art of a Wound, made here out of its colors: 16 pixels to a block at its usual size.
 *
 * @param inside the first morning of the stars, as it shows through the tear
 * @param arcs stars drawn out to arcs, two pictures that turn against each other
 * @param ring the mark on the ground, one step of its shutting beside the other
 * @param light that falls on the ground
 * @param sparks which rise from the ring
 * @param flash its first sign
 */
record WoundTextures(
        ResourceLocation plain,
        ResourceLocation inside,
        ResourceLocation[] arcs,
        ResourceLocation ring,
        ResourceLocation light,
        ResourceLocation sparks,
        ResourceLocation flash) {
    static final int INSIDE_WIDTH = 144;
    static final int INSIDE_HEIGHT = 224;
    static final int ARCS = 256;

    /** Where the arcs turn round, in pixels from the middle of the tear. */
    static final double ARC_X = 14;

    static final double ARC_Y = 30;

    /** Steps of the ring from open to shut, and one more for the scar. */
    static final int STEPS = 24;

    static final int COLUMNS = 5;
    static final int ROWS = 5;
    static final int SPARKS = 64;
    private static final int RING = 96;

    private static final Map<WoundLook.Colors, WoundTextures> MADE = new HashMap<>();

    static WoundTextures of(WoundLook.Colors colors) {
        return MADE.computeIfAbsent(colors, WoundTextures::make);
    }

    private interface Pixels {
        /** ARGB. */
        int at(int x, int y);
    }

    private static WoundTextures make(WoundLook.Colors colors) {
        String name = "wound_" + MADE.size() + "_";
        int edge = opaque(colors.edge());
        int light = opaque(colors.light());
        int rim = opaque(colors.rim());
        int echo = opaque(colors.echo());
        int deep = opaque(colors.deep());
        int cloud = opaque(colors.cloud());
        int[] ramp = {deep, mix(deep, cloud, 0.42), cloud, light, edge};
        double[] steps = {0, 0.35, 0.6, 0.85, 1};
        return new WoundTextures(
                register(name + "plain", 1, 1, (x, y) -> -1),
                register(
                        name + "inside",
                        INSIDE_WIDTH,
                        INSIDE_HEIGHT,
                        (x, y) -> {
                            double star = random(x, y + 85);
                            if (star > 0.985) {
                                return star > 0.994 ? light : edge;
                            }
                            double thick = (cloudy(x / 23.0 + 5, y / 23.0, 5) - 0.5) * 2.1 + 0.33;
                            return along(ramp, steps, Math.floor(thick * 10) / 10 + 0.05);
                        }),
                new ResourceLocation[] {
                    register(name + "arcs_0", ARCS, ARCS, (x, y) -> arc(x, y, 0, edge, light)),
                    register(name + "arcs_1", ARCS, ARCS, (x, y) -> arc(x, y, 1, edge, light))
                },
                register(
                        name + "ring",
                        RING * COLUMNS,
                        RING * ROWS,
                        (x, y) -> ring(x % RING, y % RING, y / RING * COLUMNS + x / RING, colors)),
                register(
                        name + "light",
                        64,
                        64,
                        (x, y) -> {
                            double away = Math.hypot(x - 31.5, y - 31.5) / 32;
                            double strength =
                                    away >= 1
                                            ? 0
                                            : Math.floor(
                                                            Math.pow(1 - away, 1.7) * 14
                                                                    + random(x, y))
                                                    / 14;
                            return mix(0xFF000000, light, strength);
                        }),
                register(
                        name + "sparks",
                        SPARKS,
                        SPARKS,
                        (x, y) -> {
                            int color = random(x + 7, y) < 0.35 ? rim : light;
                            return FastColor.ARGB32.color((int) (random(x, y) * 255), color);
                        }),
                register(
                        name + "flash",
                        76,
                        76,
                        (x, y) -> {
                            double across = Math.abs(x - 37.5) / 38;
                            double up = Math.abs(y - 37.5) / 38;
                            double away = Math.sqrt(across) + Math.sqrt(up);
                            return away > 1.04 ? 0 : away < 0.8 ? edge : away < 0.94 ? light : echo;
                        }));
    }

    private static int arc(int x, int y, int turn, int edge, int light) {
        double dx = x - ARCS / 2.0 + 0.5;
        double dy = y - ARCS / 2.0 + 0.5;
        int lane = (int) (Math.hypot(dx, dy) / 2.6);
        double chance = random(lane, 5);
        if (lane % 2 != turn || chance <= 0.5) {
            return 0;
        }
        double at = Math.atan2(dy, dx) / (Math.PI * 2) + chance * 3;
        at -= Math.floor(at);
        return at < 0.24 + chance * 0.3 ? chance > 0.8 ? edge : light : 0;
    }

    private static int ring(int x, int y, int step, WoundLook.Colors colors) {
        double dx = (x + 0.5) / RING * 2 - 1;
        double dy = (y + 0.5) / RING * 2 - 1;
        double away = Math.hypot(dx, dy);
        if (away > 1 || step > STEPS) {
            return 0;
        }
        double around = Math.atan2(dy, dx) / (Math.PI * 2);
        if (step == STEPS) {
            // What is left: pieces of the rim, and cracks from where the fist was.
            // Each pixel is gone at its own time.
            int stays = 40 + (int) (random(x, y + 9) * 215);
            if (away > 0.9 && random((int) Math.floor(around * 56), 3) > 0.5) {
                return FastColor.ARGB32.color(stays, colors.rim());
            }
            return away < 0.7 && near(around * 7 + away * 0.6) < 0.04
                    ? FastColor.ARGB32.color(stays, mix(opaque(colors.deep()), 0xFF000000, 0.4))
                    : 0;
        }
        if (away > 0.82) {
            // Dark lines around the bright rim, or it would be lost on pale ground.
            return opaque(
                    away > 0.95 || away < 0.845
                            ? colors.deep()
                            : away > 0.9 ? colors.edge() : colors.light());
        }
        double shut = 1 - step / (STEPS - 1.0);
        if (Math.abs(away - shut) < 0.045) {
            return opaque(colors.edge());
        }
        if (away > shut
                && (Math.floorMod((int) Math.floor(around * 48), 2) == 1 || away < shut + 0.12)) {
            return mix(opaque(colors.echo()), opaque(colors.light()), (away - shut) * 0.8);
        }
        return away < shut && near(around * 7 + away * 0.6 + Math.sin(away * 9) * 0.12) < 0.05
                ? mix(opaque(colors.echo()), opaque(colors.edge()), 0.55)
                : 0;
    }

    /** How far a number is from the nearest one that ends in a half. */
    private static double near(double turns) {
        return Math.abs(turns - Math.floor(turns) - 0.5);
    }

    private static ResourceLocation register(String name, int width, int height, Pixels pixels) {
        NativeImage image = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setPixelRGBA(x, y, FastColor.ABGR32.fromArgb32(pixels.at(x, y)));
            }
        }
        ResourceLocation id = SlopBosses.id("textures/generated/" + name);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
        return id;
    }

    static int opaque(int rgb) {
        return FastColor.ARGB32.opaque(rgb);
    }

    static int mix(int a, int b, double share) {
        return FastColor.ARGB32.lerp((float) Math.clamp(share, 0, 1), a, b);
    }

    private static int along(int[] colors, double[] steps, double at) {
        int i = 1;
        while (i < steps.length - 1 && steps[i] < at) {
            i++;
        }
        return mix(colors[i - 1], colors[i], (at - steps[i - 1]) / (steps[i] - steps[i - 1]));
    }

    static double random(int a, int b) {
        double value = Math.sin(a * 127.1 + b * 311.7) * 43758.5453;
        return value - Math.floor(value);
    }

    private static double cloudy(double x, double y, int seed) {
        return 0.55 * cloud(x, y, seed)
                + 0.3 * cloud(x * 2.1 + 9, y * 2.1, seed + 1)
                + 0.15 * cloud(x * 4.3, y * 4.3 + 5, seed + 2);
    }

    private static double cloud(double x, double y, int seed) {
        int left = (int) Math.floor(x);
        int top = (int) Math.floor(y);
        double a = soft(x - left);
        double b = soft(y - top);
        int row = top + seed * 57;
        double upper = random(left, row) * (1 - a) + random(left + 1, row) * a;
        double lower = random(left, row + 1) * (1 - a) + random(left + 1, row + 1) * a;
        return upper * (1 - b) + lower * b;
    }

    private static double soft(double t) {
        return t * t * (3 - 2 * t);
    }
}
