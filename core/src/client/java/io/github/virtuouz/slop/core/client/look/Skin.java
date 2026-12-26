package io.github.virtuouz.slop.core.client.look;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Where the pixels of a {@link PixelMesh} get their color from.
 *
 * @param frames how many frames the texture has, one under another, or 0 if it is plain white and
 *     the color is the quads' tint index
 * @param frame which of them this is
 */
public record Skin(TextureAtlasSprite sprite, int frames, int frame) {
    /**
     * Any color, for looks put together in the game. The item's color provider returns the index.
     */
    public static Skin tinted(TextureAtlasSprite white) {
        return new Skin(white, 0, 0);
    }

    /** The picture itself is the texture. */
    public static Skin of(TextureAtlasSprite texture, int frames) {
        return new Skin(texture, frames, 0);
    }

    Skin at(int frame) {
        return isTinted() ? this : new Skin(sprite, frames, frame);
    }

    boolean isTinted() {
        return frames == 0;
    }

    float u(float across) {
        return sprite.getU(across);
    }

    float v(float down) {
        return sprite.getV(isTinted() ? down : (frame + down) / frames);
    }
}
