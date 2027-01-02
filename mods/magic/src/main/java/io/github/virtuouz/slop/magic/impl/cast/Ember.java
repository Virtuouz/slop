package io.github.virtuouz.slop.magic.impl.cast;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.magic.SlopMagic;

/** The Force Staff palette. Only a brief pin at impact may use the hot tint. */
public final class Ember {
    public static final int BLACK = 0x040001,
            BODY = 0x300105,
            BLOOD = 0x500309,
            EDGE = 0x73050b,
            HOT = 0xa7090c;

    private Ember() {}

    /** Only replace the cool crystal pixels. The wood and metal keep their material. */
    public static int crystal(int rgb) {
        int blue = rgb & 255, green = rgb >> 8 & 255, red = rgb >> 16 & 255;
        if (blue <= green + 6 || blue <= red) return rgb;
        return blue < 65 ? BLACK : blue < 135 ? BODY : blue < 210 ? BLOOD : EDGE;
    }

    public static void register() {
        Curve.registerColor(SlopMagic.id("ash"), BLACK);
        Curve.registerColor(SlopMagic.id("body"), BODY);
        Curve.registerColor(SlopMagic.id("blood"), BLOOD);
        Curve.registerColor(SlopMagic.id("edge"), EDGE);
    }
}
