package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.vigils.client.Noise;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * The pictures of one player that turns to stone: one for their skin, so that their own face can be
 * told in the stone, and one for the robe and hood that grow over their armor.
 */
final class StoneSkin implements AutoCloseable {
    static final int SIZE = 64;

    private static final int[] STONE = {
        0x2A2826, 0x403D39, 0x58544D, 0x726D64, 0x8E887C, 0xAAA496, 0xC6BFB0
    };
    private static final AtomicInteger COUNT = new AtomicInteger();
    // How much later the robe comes than the skin below it.
    private static final float ROBE_LATER = 0.12F;
    // Where no part of the body has its picture.
    private static final float NOWHERE = 100;

    private final DynamicTexture skin = new DynamicTexture(SIZE, SIZE, true);
    private final DynamicTexture robe = new DynamicTexture(SIZE, SIZE, true);
    final ResourceLocation skinId;
    final ResourceLocation robeId;
    // How bright each pixel of the skin is, or less than 0 where it has none.
    private final float[] bright;
    private final Layout body;
    private int painted = -1;

    /** For each pixel of a picture: how high it is, from 0 to about 1, and where on the body. */
    private static final class Layout {
        final float[] level = new float[SIZE * SIZE];
        final float[] across = new float[SIZE * SIZE];
        final float[] along = new float[SIZE * SIZE];

        Layout() {
            Arrays.fill(level, NOWHERE);
        }

        /** A box as the game unfolds it. The top is measured from the soles. */
        Layout box(int u, int v, int wide, int high, int deep, int top, boolean arm) {
            for (int y = 0; y < deep + high; y++) {
                for (int x = 0; x < 2 * (wide + deep); x++) {
                    boolean lid = y < deep;
                    if (lid && (x < deep || x >= deep + 2 * wide)) {
                        continue;
                    }
                    float height =
                            lid ? x < deep + wide ? top : top - high : top - (y - deep) - 0.5F;
                    int i = (v + y) * SIZE + u + x;
                    level[i] = arm ? 0.10F + (height - 12) / 12 * 0.52F : height / 34;
                    across[i] = x + u * 1.7F;
                    along[i] = lid ? height + y : height;
                }
            }
            return this;
        }

        Layout hole(int u, int v, int wide, int high) {
            for (int y = v; y < v + high; y++) {
                Arrays.fill(level, y * SIZE + u, y * SIZE + u + wide, NOWHERE);
            }
            return this;
        }
    }

    private static final Layout ROBE =
            new Layout()
                    .box(0, 0, 8, 8, 8, 32, false)
                    .box(32, 0, 8, 12, 4, 24, false)
                    .box(0, 16, 10, 13, 6, 13, false)
                    .box(32, 16, 4, 11, 4, 24, true)
                    .box(48, 16, 4, 11, 4, 24, true)
                    .box(32, 32, 6, 3, 5, 34, false)
                    // The hood is open before the face and below.
                    .hole(9, 9, 6, 7)
                    .hole(16, 0, 8, 8);

    StoneSkin(AbstractClientPlayer player) {
        var textures = Minecraft.getInstance().getTextureManager();
        int number = COUNT.incrementAndGet();
        skinId = textures.register("slop_vigils_stone_" + number, skin);
        robeId = textures.register("slop_vigils_robe_" + number, robe);
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        int arm = slim ? 3 : 4;
        body =
                new Layout()
                        .box(0, 0, 8, 8, 8, 32, false)
                        .box(32, 0, 8, 8, 8, 32, false)
                        .box(16, 16, 8, 12, 4, 24, false)
                        .box(16, 32, 8, 12, 4, 24, false)
                        .box(40, 16, arm, 12, 4, 24, true)
                        .box(40, 32, arm, 12, 4, 24, true)
                        .box(32, 48, arm, 12, 4, 24, true)
                        .box(48, 48, arm, 12, 4, 24, true)
                        .box(0, 16, 4, 12, 4, 12, false)
                        .box(0, 32, 4, 12, 4, 12, false)
                        .box(16, 48, 4, 12, 4, 12, false)
                        .box(0, 48, 4, 12, 4, 12, false);
        bright = read(player.getSkin().texture());
    }

    /** The skin is only on the graphics card. It is fetched once for each journey. */
    private static float[] read(ResourceLocation texture) {
        RenderSystem.assertOnRenderThread();
        float[] bright = new float[SIZE * SIZE];
        Arrays.fill(bright, 0.5F);
        Minecraft.getInstance().getTextureManager().getTexture(texture).bind();
        int width = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, 0x1000);
        int height = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, 0x1001);
        if (width < SIZE || height < SIZE || width > 1024 || height > 1024) {
            return bright;
        }
        try (NativeImage image = new NativeImage(width, height, false)) {
            image.downloadTexture(0, false);
            for (int i = 0; i < bright.length; i++) {
                int color = image.getPixelRGBA(i % SIZE * width / SIZE, i / SIZE * height / SIZE);
                bright[i] =
                        color >>> 24 < 30
                                ? -1
                                : ((color & 255) + (color >> 8 & 255) + (color >> 16 & 255)) / 765F;
            }
        }
        return bright;
    }

    /** Paints how far the stone is, at most once a tick. */
    void paint(double front, int tick) {
        if (tick == painted) {
            return;
        }
        painted = tick;
        paint(skin, body, front, tick / 20.0, bright);
        paint(robe, ROBE, front - ROBE_LATER, tick / 20.0, null);
    }

    private static void paint(
            DynamicTexture to, Layout layout, double front, double time, float[] skin) {
        NativeImage image = to.getPixels();
        for (int i = 0; i < SIZE * SIZE; i++) {
            float light = skin == null ? 0.42F : skin[i];
            double over =
                    layout.level[i] == NOWHERE || light < 0
                            ? -1
                            : front
                                    - layout.level[i]
                                    + (Noise.at(i % SIZE, i / SIZE, 3) - 0.5) * 0.04;
            image.setPixelRGBA(
                    i % SIZE,
                    i / SIZE,
                    over <= 0 ? 0 : Noise.abgr(color(layout, i, over, time, light), 255));
        }
        to.upload();
    }

    private static int color(Layout layout, int i, double over, double time, float light) {
        if (over < 0.026) {
            float glow = Noise.smooth(i * 0.7, time * 5);
            return glow > 0.62F ? 0xFFD66E : glow > 0.3F ? 0xFF8024 : 0x962C0E;
        }
        float crack = Noise.smooth(layout.across[i] * 0.55 + 30, layout.along[i] * 0.6);
        if (over < 0.3 && crack > 0.7F) {
            return Noise.mixColor(0xFF8C32, 0x461E14, (float) over / 0.3F);
        }
        return Noise.pick(
                STONE, 0.12 + light * 0.75 + (Noise.at(i % SIZE, i / SIZE, 9) - 0.5) * 0.18);
    }

    @Override
    public void close() {
        var textures = Minecraft.getInstance().getTextureManager();
        textures.release(skinId);
        textures.release(robeId);
    }
}
