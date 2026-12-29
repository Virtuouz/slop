package io.github.virtuouz.slop.core.client.fx;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.core.SlopCore;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * The textures fire is painted into: what covers on the left half, what is added as light on the
 * right. They are lent and taken back, so that a hundred fires in an evening make a handful.
 */
final class FlamePictures {
    /** So many are painted anew in one picture of the game at most; the others take turns. */
    static final int A_PICTURE = 4;

    static final class Picture {
        final ResourceLocation id;
        final int wide;
        final int high;
        private final DynamicTexture texture;

        Picture(int number, int wide, int high) {
            this.wide = wide;
            this.high = high;
            id =
                    ResourceLocation.fromNamespaceAndPath(
                            SlopCore.MOD_ID, "fx/flame_" + wide + "x" + high + "_" + number);
            texture = new DynamicTexture(wide * 2, high, true);
            Minecraft.getInstance().getTextureManager().register(id, texture);
        }

        /** Both as 0xAARRGGBB, row by row from the root outward. */
        void paint(int[] cover, int[] light) {
            NativeImage image = texture.getPixels();
            if (image == null) {
                return;
            }
            for (int y = 0; y < high; y++) {
                for (int x = 0; x < wide; x++) {
                    image.setPixelRGBA(x, y, abgr(cover[x + y * wide]));
                    image.setPixelRGBA(x + wide, y, abgr(light[x + y * wide]));
                }
            }
            texture.upload();
            FxStress.uploaded();
        }

        private static int abgr(int argb) {
            return argb & 0xff00ff00 | (argb & 255) << 16 | argb >> 16 & 255;
        }
    }

    private static final Map<Long, ArrayDeque<Picture>> FREE = new HashMap<>();
    private static int made;
    private static int paintedNow;

    private FlamePictures() {}

    static Picture lend(int wide, int high) {
        ArrayDeque<Picture> free = FREE.get((long) wide << 32 | high);
        return free == null || free.isEmpty() ? new Picture(made++, wide, high) : free.pop();
    }

    static void giveBack(Picture picture) {
        FREE.computeIfAbsent((long) picture.wide << 32 | picture.high, k -> new ArrayDeque<>())
                .push(picture);
    }

    static void nextPicture() {
        paintedNow = 0;
    }

    /** Whether one more may be painted in this picture of the game. */
    static boolean mayPaint() {
        if (paintedNow >= A_PICTURE) {
            return false;
        }
        paintedNow++;
        FxStats.painted++;
        return true;
    }
}
