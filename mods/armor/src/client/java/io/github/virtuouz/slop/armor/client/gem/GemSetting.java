package io.github.virtuouz.slop.armor.client.gem;

import io.github.virtuouz.slop.armor.client.gem.GemMesh.Builder;
import io.github.virtuouz.slop.armor.client.gem.GemMesh.Stuff;
import io.github.virtuouz.slop.armor.client.gem.GemPlace.Part;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Vector3f;

/**
 * What holds a gem on each kind of piece, and where: horns on the helmet, ribs on the chest, a jaw
 * on the thigh and talons on the boot. The metal starts inside the armor, so it looks grown into
 * it, and stands out far enough to show on thicker armor of other mods.
 */
enum GemSetting {
    BROW(GemPlace.usual(Part.HEAD, -6.9F, -5, 0), 1.25F, 1.4F, 3, 2.1F),
    // On the front edge of the top.
    CREST(GemPlace.usual(Part.HEAD, -8.9F, -4.7F, 45), 0.9F, 1.0F, 2, 1.5F),
    BREAST(GemPlace.usual(Part.BODY, 4, -3, 0), 1.4F, 1.7F, 3.6F, 3.6F),
    BELLY(GemPlace.usual(Part.BODY, 8.2F, -3, 0), 1.05F, 1.2F, 3.1F, 3.1F),
    // The belt: over the chestplate, which reaches lower than the leggings begin.
    RIGHT_HIP(
            new GemPlace(Part.BODY, -1.8F, 12.3F, -3.05F, 0, 0, 1, true), 1.15F, 1.35F, 3.1F, 2.4F),
    LEFT_HIP(new GemPlace(Part.BODY, 1.8F, 12.3F, -3.05F, 0, 0, 1, true), 1.15F, 1.35F, 3.1F, 2.4F),
    RIGHT_FOOT(GemPlace.usual(Part.RIGHT_LEG, 9, -2.9F, 0), 1.15F, 1.15F, 2.9F, 2.9F),
    LEFT_FOOT(GemPlace.usual(Part.LEFT_LEG, 9, -2.9F, 0), 1.15F, 1.15F, 2.9F, 2.9F);

    private static final int LOOKS = 8;

    /** Where it is on armor of vanilla's shape. */
    final GemPlace usual;

    final GemMesh holder;

    /** The same with fewer sides, for far away. */
    final GemMesh farHolder;

    // One for each look, the plain one first.
    private final GemMesh[] stones = new GemMesh[LOOKS + 1];

    /** The metal around the head, body or leg, if it has any. */
    final GemMesh band;

    /** The light that falls from the stone onto the armor. */
    final GemMesh shine;

    /**
     * @param wide half the width of the stone
     * @param high half its height
     * @param lightWide how far its light reaches to each side, at most to the armor's edge
     * @param lightHigh how far up and down
     */
    GemSetting(GemPlace usual, float wide, float high, float lightWide, float lightHigh) {
        this.usual = usual;
        holder = holder(new Builder(), wide, high).build();
        farHolder = holder(new Builder().simple(), wide, high).build();
        Builder around = new Builder();
        switch (name()) {
            case "BROW" ->
                    around.bar(Stuff.METAL, at(-5.1F, 0.6F, 0), at(5.1F, 0.6F, 0), 0.8F, 0.5F);
            // From the right hip around the whole body, on the leggings.
            case "RIGHT_HIP" -> strap(around, -usual.x(), 4.55F, -usual.z(), 0.45F);
            case "RIGHT_FOOT", "LEFT_FOOT" -> strap(around, 0, 2.9F, -usual.z(), 0);
            default -> {}
        }
        band = around.build();
        for (int look = 0; look <= LOOKS; look++) {
            stones[look] = stone(new Builder(), wide, high, look);
        }
        shine = shine(new Builder(), Math.max(wide, high) + 1.9F, lightWide, lightHigh);
    }

    /** The stone with what is caught in it, by the gem file's {@code model}. */
    GemMesh stone(int look) {
        return stones[look <= LOOKS ? look : 0];
    }

    private Builder holder(Builder to, float wide, float high) {
        plate(to, wide, high);
        switch (name()) {
            case "BROW" -> horns(to);
            case "CREST" -> crown(to);
            case "BREAST" -> ribs(to);
            case "BELLY" -> lowRibs(to);
            case "RIGHT_HIP", "LEFT_HIP" -> jaw(to);
            default -> talons(to);
        }
        return to;
    }

    static GemSetting at(EquipmentSlot slot, int place) {
        return switch (slot) {
            case HEAD -> place == 0 ? BROW : CREST;
            case CHEST -> place == 0 ? BREAST : BELLY;
            case LEGS -> place == 0 ? RIGHT_HIP : LEFT_HIP;
            default -> place == 0 ? RIGHT_FOOT : LEFT_FOOT;
        };
    }

    private static Vector3f at(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    /** Dark metal under the stone, with the corners cut off. */
    private static void plate(Builder to, float wide, float high) {
        float edge = 0.45F;
        to.bar(Stuff.METAL, at(0, -high - edge, 0.05F), at(0, high + edge, 0.05F), 2 * wide, 0.9F);
        to.bar(
                Stuff.METAL,
                at(0, -high + edge * 0.6F, 0),
                at(0, high - edge * 0.6F, 0),
                2 * (wide + edge),
                0.9F);
    }

    /** A cut stone: eight slanted sides around a flat top. */
    private static GemMesh stone(Builder to, float wide, float high, int look) {
        float cut = 0.5F;
        float[][] ring = {
            {-wide + cut, -high},
            {wide - cut, -high},
            {wide, -high + cut},
            {wide, high - cut},
            {wide - cut, high},
            {-wide + cut, high},
            {-wide, high - cut},
            {-wide, -high + cut},
        };
        // The light comes from above, as on the game's own pictures.
        float[] bright = {1.3F, 1.1F, 0.8F, 0.55F, 0.5F, 0.6F, 0.95F, 1.45F};
        float low = 0.45F;
        float top = 1.25F;
        float in = 0.55F;
        for (int i = 0; i < 8; i++) {
            float[] a = ring[i];
            float[] b = ring[(i + 1) % 8];
            to.side(
                    new Vector3f[] {
                        at(a[0], a[1], low),
                        at(b[0], b[1], low),
                        at(b[0] * in, b[1] * in, top),
                        at(a[0] * in, a[1] * in, top)
                    },
                    new float[] {32, 0, 40, 0, 40, 8, 32, 8},
                    bright[i]);
        }
        // Four pieces make the flat top: left, middle and right would leave the corners open.
        top(to, ring, in, top, look, 7, 0, 1, 2);
        top(to, ring, in, top, look, 7, 2, 3, 6);
        top(to, ring, in, top, look, 6, 3, 4, 5);
        return to.build();
    }

    private static void top(
            Builder to, float[][] ring, float in, float z, int look, int a, int b, int c, int d) {
        Vector3f[] corners = new Vector3f[4];
        float[] texture = new float[8];
        int[] picked = {a, b, c, d};
        // The middle of its picture: the plain one, and below it two rows of four.
        float u = look == 0 ? 44 : 36 + (look - 1) % 4 * 8;
        float v = look == 0 ? 4 : 20 + (look - 1) / 4 * 8;
        for (int i = 0; i < 4; i++) {
            float[] point = ring[picked[i]];
            corners[i] = at(point[0] * in, point[1] * in, z);
            texture[i * 2] = u + point[0] / ring[2][0] * 4;
            texture[i * 2 + 1] = v + point[1] / ring[4][1] * 4;
        }
        to.side(corners, texture, 1);
    }

    private static GemMesh shine(Builder to, float size, float wide, float high) {
        float w = Math.min(size, wide);
        float h = Math.min(size, high);
        // What would hang over the armor's edge is cut off.
        float u = w / size * 16;
        float v = h / size * 16;
        // Just above the armor, and turned so that its front is seen.
        return to.side(
                        new Vector3f[] {
                            at(-w, -h, 0.06F), at(-w, h, 0.06F), at(w, h, 0.06F), at(w, -h, 0.06F)
                        },
                        new float[] {
                            16 - u, 48 - v, 16 - u, 48 + v, 16 + u, 48 + v, 16 + u, 48 - v
                        },
                        1)
                .build();
    }

    /** Both sides alike. */
    private static void pair(Builder to, Stuff stuff, float[] widths, Vector3f... points) {
        to.limb(stuff, widths, points);
        Vector3f[] other = new Vector3f[points.length];
        for (int i = 0; i < points.length; i++) {
            other[i] = at(-points[i].x, points[i].y, points[i].z);
        }
        to.limb(stuff, widths, other);
    }

    private static void horns(Builder to) {
        pair(
                to,
                Stuff.BONE,
                new float[] {0.95F, 0.75F, 0.55F, 0.35F},
                at(1.4F, 0.9F, 0.4F),
                at(2.6F, 0.7F, 0.8F),
                at(3.5F, -0.3F, 0.8F),
                at(3.7F, -1.6F, 0.6F),
                at(3.3F, -2.6F, 0.5F));
        // Teeth from below.
        pair(
                to,
                Stuff.BONE,
                new float[] {0.6F, 0.4F},
                at(0.6F, 2.1F, 0.4F),
                at(0.55F, 1.4F, 1.1F),
                at(0.45F, 0.8F, 1.35F));
    }

    private static void crown(Builder to) {
        pair(
                to,
                Stuff.BONE,
                new float[] {0.6F, 0.4F},
                at(1.4F, 0.8F, 0.2F),
                at(1.2F, 0.2F, 1.1F),
                at(0.7F, -0.2F, 1.4F));
        to.limb(
                Stuff.BONE,
                new float[] {0.6F, 0.4F},
                at(0, -1.6F, 0.2F),
                at(0, -1.1F, 1.2F),
                at(0, -0.5F, 1.5F));
    }

    private static void ribs(Builder to) {
        for (int i = -1; i <= 1; i++) {
            float y = i * 1.15F;
            pair(
                    to,
                    Stuff.BONE,
                    new float[] {0.6F, 0.6F, 0.45F},
                    at(3.2F - Math.abs(i) * 0.3F, y - 0.9F, -0.2F),
                    at(2.6F, y - 0.4F, 0.9F),
                    at(1.6F, y, 1.35F),
                    at(0.85F, y + 0.25F, 1.4F));
        }
        vertebra(to, -2.7F, 1);
        vertebra(to, 2.5F, 0.9F);
    }

    private static void lowRibs(Builder to) {
        for (int i = 0; i <= 1; i++) {
            float y = i * 1.2F - 0.5F;
            pair(
                    to,
                    Stuff.BONE,
                    new float[] {0.5F, 0.45F, 0.4F},
                    at(2.5F, y - 0.8F, -0.2F),
                    at(1.9F, y - 0.3F, 0.8F),
                    at(1.2F, y, 1.3F),
                    at(0.65F, y + 0.2F, 1.35F));
        }
        vertebra(to, -2, 0.8F);
        vertebra(to, 2, 0.7F);
    }

    private static void vertebra(Builder to, float y, float size) {
        to.bar(Stuff.BONE, at(0, y - 0.4F * size, 0.3F), at(0, y + 0.4F * size, 0.3F), size, 1);
        to.bar(Stuff.BONE, at(-size, y, 0.1F), at(size, y, 0.1F), 0.4F * size, 0.6F);
    }

    private static void jaw(Builder to) {
        for (int side = -1; side <= 1; side += 2) {
            // A bar of bone with three teeth above and below.
            to.bar(
                    Stuff.BONE,
                    at(-1.5F, side * 1.9F, 0.3F),
                    at(1.5F, side * 1.9F, 0.3F),
                    0.5F,
                    0.7F);
            for (int tooth = -1; tooth <= 1; tooth++) {
                float x = tooth * 0.85F;
                to.limb(
                        Stuff.BONE,
                        new float[] {0.45F, 0.3F},
                        at(x, side * 1.75F, 0.6F),
                        at(x, side * 1.4F, 1.15F),
                        at(x * 0.9F, side * (tooth == 0 ? 0.75F : 0.95F), 1.3F));
            }
        }
    }

    /**
     * A metal band around a body part.
     *
     * @param middle where the part's middle is
     * @param wide half the width of the armor there
     * @param deep how far the gem's place is from its middle
     * @param sunk how much closer the band lies
     */
    private static void strap(Builder to, float middle, float wide, float deep, float sunk) {
        float right = middle - wide;
        float left = middle + wide;
        float front = -sunk;
        float back = sunk - 2 * deep;
        to.bar(Stuff.METAL, at(right - 0.1F, 0, front), at(left + 0.1F, 0, front), 0.9F, 0.4F);
        to.bar(Stuff.METAL, at(right - 0.1F, 0, back), at(left + 0.1F, 0, back), 0.9F, 0.4F);
        to.bar(Stuff.METAL, at(right, 0, front), at(right, 0, back), 0.4F, 0.9F);
        to.bar(Stuff.METAL, at(left, 0, front), at(left, 0, back), 0.4F, 0.9F);
    }

    private static void talons(Builder to) {
        // Low, as boots are mostly seen from above.
        for (int toe = -1; toe <= 1; toe++) {
            float x = toe * 1.5F;
            float turn = Mth.abs(toe) * 0.5F;
            to.limb(
                    Stuff.BONE,
                    new float[] {0.9F, 0.7F, 0.45F},
                    at(x * 1.15F, 3.1F - turn, 0.1F),
                    at(x * 1.1F, 2.3F - turn, 0.8F),
                    at(x * 0.9F, 1.5F - turn, 1.1F),
                    at(x * 0.7F, 1 - turn, 1.15F));
        }
    }
}
