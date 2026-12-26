package io.github.virtuouz.slop.armor.client.shell;

import io.github.virtuouz.slop.armor.client.shell.ShellModel.Limb;

/**
 * Lays vanilla's trim pictures over plates of any shape: a corner takes the color that vanilla's
 * armor has at the same place of the body. So every pattern fits, those of other mods too.
 */
final class TrimMap {
    private static final int LEGGINGS = 2;
    private static final float WIDE = 64;
    private static final float HIGH = 32;
    // What lies beyond vanilla's armor takes its outermost pixel, and never the line between two:
    // there the colors of both would flicker.
    private static final float INSIDE = 0.05F;

    private TrimMap() {}

    /** A box of vanilla's armor: where it is on the part, and where its picture starts. */
    private record Box(float x, float y, float z, float w, float h, float d, float u, float v) {}

    private static Box box(Limb limb) {
        return switch (limb) {
            case HEAD -> new Box(-4, -8, -4, 8, 8, 8, 0, 0);
            case BODY, FRONT, BACK -> new Box(-4, 0, -2, 8, 12, 4, 16, 16);
            case RIGHT_ARM -> new Box(-3, -2, -2, 4, 12, 4, 40, 16);
            case LEFT_ARM -> new Box(-1, -2, -2, 4, 12, 4, 40, 16);
            case RIGHT_LEG, LEFT_LEG -> new Box(-2, 0, -2, 4, 12, 4, 0, 16);
        };
    }

    /** The same face with the places of its corners in the trim's picture. */
    static float[] lay(float[] face, Limb limb, int piece, boolean slim, int size, int corner) {
        float[] laid = face.clone();
        Box box = box(limb);
        float nx = face[size - 4];
        float ny = face[size - 3];
        float nz = face[size - 2];
        boolean top = Math.abs(ny) > 0.8F && limb == Limb.HEAD;
        boolean side = Math.abs(nx) > Math.abs(nz);
        boolean mirrored = limb == Limb.LEFT_ARM || limb == Limb.LEFT_LEG;
        for (int i = 0; i < 4; i++) {
            float x = part(face[i * corner] * 16 - box.x, box.w);
            float y = part(face[i * corner + 1] * 16 - box.y, box.h);
            float z = part(face[i * corner + 2] * 16 - box.z, box.d);
            if (mirrored) {
                x = box.w - x;
            }
            float u;
            float v = box.v + box.d + y;
            if (top) {
                u = box.d + x;
                // The picture's upper edge is the back of the head.
                v = box.v + box.d - z;
            } else if (side) {
                // The wearer's right side comes first in the picture, from back to front.
                u = nx < 0 != mirrored ? box.d - z : box.d + box.w + z;
            } else {
                u = nz < 0 ? box.d + x : 2 * box.d + 2 * box.w - x;
            }
            laid[i * corner + 3] = (box.u + u) / WIDE;
            laid[i * corner + 4] = v / HIGH;
        }
        return laid;
    }

    /** Whether the pictures for the legs are meant, which vanilla keeps apart. */
    static boolean inner(int piece) {
        return piece == LEGGINGS;
    }

    private static float part(float at, float size) {
        if (at < 0) {
            return INSIDE;
        }
        return at > size ? size - INSIDE : at;
    }
}
