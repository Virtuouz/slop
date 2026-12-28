package io.github.virtuouz.slop.core.client.look;

import io.github.virtuouz.slop.core.api.look.Picture;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * Makes a model of a picture: every pixel a box as thick as the picture says. Neighbors that look
 * the same share a quad.
 */
public final class PixelMesh {
    // Smaller pictures are as thick as the game's own items, not thicker with each larger pixel.
    private static final int FINE = 32;
    // How far a corner stays inside its pixel of the texture, so that no neighbor shows.
    private static final float INSIDE = 1 / 64.0F;

    private final Picture picture;
    private final IntFunction<Skin> skins;
    private final IntPredicate wanted;
    private final int size;
    private final float thick;
    private final List<BakedQuad> quads = new ArrayList<>();

    private PixelMesh(Picture picture, IntFunction<Skin> skins, IntPredicate wanted) {
        this.picture = picture;
        this.skins = skins;
        this.wanted = wanted;
        size = picture.size();
        thick = 0.5F / Math.max(size, FINE);
    }

    /** The whole picture in one skin. */
    public static List<BakedQuad> of(Picture picture, Skin skin) {
        return of(picture, pixel -> skin, pixel -> true);
    }

    /**
     * Only some of its pixels. Which sides of them are seen still depends on all.
     *
     * @param skins by the number of the pixel
     */
    static List<BakedQuad> of(Picture picture, IntFunction<Skin> skins, IntPredicate wanted) {
        PixelMesh mesh = new PixelMesh(picture, skins, wanted);
        mesh.faces();
        mesh.sides();
        return List.copyOf(mesh.quads);
    }

    private int depth(int x, int y) {
        return x < 0 || y < 0 || x >= size || y >= size ? 0 : picture.depths()[y * size + x];
    }

    private boolean drawn(int x, int y) {
        return depth(x, y) > 0 && wanted.test(y * size + x);
    }

    private boolean same(int x, int y, int otherX, int otherY) {
        int one = y * size + x;
        int other = otherY * size + otherX;
        if (depth(otherX, otherY) != depth(x, y)
                || !wanted.test(other)
                || picture.glow()[other] != picture.glow()[one]) {
            return false;
        }
        Skin skin = skins.apply(one);
        return skin.equals(skins.apply(other))
                && (!skin.isTinted() || picture.colors()[other] == picture.colors()[one]);
    }

    /** Front and back, as rectangles. */
    private void faces() {
        boolean[] done = new boolean[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (!drawn(x, y) || done[y * size + x]) {
                    continue;
                }
                int width = 1;
                while (x + width < size
                        && !done[y * size + x + width]
                        && same(x, y, x + width, y)) {
                    width++;
                }
                int height = 1;
                while (y + height < size && row(done, x, y, width, y + height)) {
                    height++;
                }
                for (int j = y; j < y + height; j++) {
                    for (int i = x; i < x + width; i++) {
                        done[j * size + i] = true;
                    }
                }
                quad(Direction.SOUTH, x, y, width, height);
                quad(Direction.NORTH, x, y, width, height);
            }
        }
    }

    private boolean row(boolean[] done, int x, int y, int width, int at) {
        for (int i = x; i < x + width; i++) {
            if (done[at * size + i] || !same(x, y, i, at)) {
                return false;
            }
        }
        return true;
    }

    /** The edges wherever the neighbor is thinner, as strips. */
    private void sides() {
        for (Direction side :
                new Direction[] {Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN}) {
            boolean upright = side.getAxis() == Direction.Axis.X;
            for (int line = 0; line < size; line++) {
                int start = 0;
                while (start < size) {
                    int x = upright ? line : start;
                    int y = upright ? start : line;
                    if (!open(x, y, side)) {
                        start++;
                        continue;
                    }
                    int length = 1;
                    while (start + length < size) {
                        int nextX = upright ? line : start + length;
                        int nextY = upright ? start + length : line;
                        if (!open(nextX, nextY, side) || !same(x, y, nextX, nextY)) {
                            break;
                        }
                        length++;
                    }
                    quad(side, x, y, upright ? 1 : length, upright ? length : 1);
                    start += length;
                }
            }
        }
    }

    private boolean open(int x, int y, Direction side) {
        // The picture's rows run down, the model's y up.
        return drawn(x, y) && depth(x, y) > depth(x + side.getStepX(), y - side.getStepY());
    }

    private void quad(Direction side, int x, int y, int width, int height) {
        float x0 = (float) x / size;
        float x1 = (float) (x + width) / size;
        float y1 = 1 - (float) y / size;
        float y0 = 1 - (float) (y + height) / size;
        float z0 = 0.5F - depth(x, y) * thick;
        float z1 = 0.5F + depth(x, y) * thick;
        float[] corners =
                switch (side) {
                    case SOUTH -> new float[] {x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1};
                    case NORTH -> new float[] {x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0};
                    case WEST -> new float[] {x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1};
                    case EAST -> new float[] {x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0};
                    case UP -> new float[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
                    case DOWN -> new float[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1};
                };
        int pixel = y * size + x;
        boolean glow = picture.glow()[pixel];
        Skin skin = skins.apply(pixel);
        // Position, color, texture, light and normal for each corner.
        int[] data = new int[4 * 8];
        for (int i = 0; i < 4; i++) {
            for (int axis = 0; axis < 3; axis++) {
                data[i * 8 + axis] = Float.floatToRawIntBits(corners[i * 3 + axis]);
            }
            data[i * 8 + 3] = -1;
            // The game doesn't read this, some render mods do. GlowingQuadMixin is for the game.
            data[i * 8 + 6] = glow ? LightTexture.FULL_BRIGHT : 0;
            float across = corners[i * 3];
            float down = 1 - corners[i * 3 + 1];
            if (skin.isTinted()) {
                // Where the corner is in the picture. The sprite is white all over, so this only
                // places the enchantment glint: one sweep across the item, as across vanilla's.
                float shrink = skin.sprite().uvShrinkRatio();
                across = Mth.lerp(shrink, across, 0.5F);
                down = Mth.lerp(shrink, down, 0.5F);
            } else {
                float edge = INSIDE / size;
                across = Math.clamp(across, x0 + edge, x1 - edge);
                down = Math.clamp(down, 1 - y1 + edge, 1 - y0 - edge);
            }
            data[i * 8 + 4] = Float.floatToRawIntBits(skin.u(across));
            data[i * 8 + 5] = Float.floatToRawIntBits(skin.v(down));
        }
        // The tint index is the color itself, so one white sprite draws them all.
        int tint = skin.isTinted() ? picture.colors()[pixel] & 0xFFFFFF : -1;
        quads.add(
                glow
                        ? new GlowingQuad(data, tint, side, skin.sprite())
                        : new BakedQuad(data, tint, side, skin.sprite(), true));
    }
}
