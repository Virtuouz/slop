package io.github.virtuouz.slop.core.client.look;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** A part of an item's model that is as bright at night as by day. */
public final class GlowingQuad extends BakedQuad {
    GlowingQuad(int[] data, int tint, Direction side, TextureAtlasSprite sprite) {
        super(data, tint, side, sprite, true);
    }
}
