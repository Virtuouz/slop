package io.github.virtuouz.slop.armor.client.gem;

import io.github.virtuouz.slop.armor.client.gem.GemMesh.Builder;
import io.github.virtuouz.slop.armor.client.gem.GemMesh.Stuff;
import io.github.virtuouz.slop.armor.client.gem.GemPlace.Part;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Vector3f;

/**
 * What holds a gem on each kind of piece, and where: plain dark metal in the shape of the stone,
 * with four claws of steel, and a band around the brow, the belt and the boot. The metal starts
 * inside the armor and stands out far enough to show on thicker armor of other mods.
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

    /** Where it is on armor of vanilla's shape. */
    final GemPlace usual;

    // One of each for each look, the plain one first.
    private final GemMesh[] holders = new GemMesh[GemCut.COUNT];
    private final GemMesh[] farHolders = new GemMesh[GemCut.COUNT];
    private final GemMesh[] stones = new GemMesh[GemCut.COUNT];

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
        for (int look = 0; look < GemCut.COUNT; look++) {
            GemCut cut = GemCut.of(look);
            holders[look] = holder(cut, wide, high, false);
            farHolders[look] = holder(cut, wide, high, true);
            stones[look] = stone(cut, wide, high, look);
        }
        shine = shine(new Builder(), Math.max(wide, high) + 1.9F, lightWide, lightHigh);
    }

    /** The cut stone, by the gem file's {@code model}. */
    GemMesh stone(int look) {
        return stones[look < GemCut.COUNT ? look : 0];
    }

    /** The metal around it; with less detail for far away. */
    GemMesh holder(int look, boolean near) {
        return (near ? holders : farHolders)[look < GemCut.COUNT ? look : 0];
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

    /** A flat frame in the shape of the stone, with claws that hold it. */
    private static GemMesh holder(GemCut cut, float wide, float high, boolean far) {
        Builder to = new Builder();
        float edge = 0.42F;
        float top = 0.6F;
        Vector3f[] ring = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            ring[i] = cut.corner(i, wide, high, 1, edge, top);
        }
        for (int i = 0; i < 8; i++) {
            Vector3f a = ring[i];
            Vector3f b = ring[(i + 1) % 8];
            float length = Math.min(a.distance(b) * 2, 16);
            to.side(
                    new Vector3f[] {at(a.x, a.y, -0.6F), at(b.x, b.y, -0.6F), b, a},
                    new float[] {0, 0, length, 0, length, 2.4F, 0, 2.4F},
                    i == 0 || i == 7 ? 1.15F : 0.8F);
        }
        for (int[] four : GemCut.TOP) {
            Vector3f[] corners = new Vector3f[4];
            float[] texture = new float[8];
            for (int i = 0; i < 4; i++) {
                corners[i] = ring[four[i]];
                texture[i * 2] = 8 + corners[i].x * 2;
                texture[i * 2 + 1] = 8 + corners[i].y * 2;
            }
            to.side(corners, texture, 1);
        }
        if (far) {
            return to.build();
        }
        for (int i = 1; i < 8; i += 2) {
            Vector3f from = between(cut, i, wide, high, 1, 0.3F, 0.4F);
            to.bar(Stuff.STEEL, from, between(cut, i, wide, high, 0.8F, 0, 1.2F), 0.42F);
        }
        return to.build();
    }

    /** The middle of the edge that begins at this corner. */
    private static Vector3f between(
            GemCut cut, int corner, float wide, float high, float part, float out, float z) {
        return cut.corner(corner, wide, high, part, out, z)
                .add(cut.corner(corner + 1, wide, high, part, out, z))
                .mul(0.5F);
    }

    /** Two rows of slanted sides around a flat top. */
    private static GemMesh stone(GemCut cut, float wide, float high, int look) {
        Builder to = new Builder();
        float[] parts = {1, 0.84F, 0.6F};
        float[] heights = {0.5F, 1.05F, 1.35F};
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < 8; i++) {
                // Neighbors differ, as the sides of a cut stone do.
                float bright = GemCut.BRIGHT[i] + ((i + row) % 2 == 0 ? 0.12F : -0.08F);
                to.side(
                        new Vector3f[] {
                            cut.corner(i, wide, high, parts[row], 0, heights[row]),
                            cut.corner(i + 1, wide, high, parts[row], 0, heights[row]),
                            cut.corner(i + 1, wide, high, parts[row + 1], 0, heights[row + 1]),
                            cut.corner(i, wide, high, parts[row + 1], 0, heights[row + 1])
                        },
                        new float[] {32, 0, 40, 0, 40, 8, 32, 8},
                        bright);
            }
        }
        // The middle of its picture: the plain one, and below it two rows of four.
        float u = look == 0 ? 44 : 36 + (look - 1) % 4 * 8;
        float v = look == 0 ? 4 : 20 + (look - 1) / 4 * 8;
        for (int[] four : GemCut.TOP) {
            Vector3f[] corners = new Vector3f[4];
            float[] texture = new float[8];
            for (int i = 0; i < 4; i++) {
                corners[i] = cut.corner(four[i], wide, high, parts[2], 0, heights[2]);
                texture[i * 2] = u + cut.x(four[i]) * 4;
                texture[i * 2 + 1] = v + cut.y(four[i]) * 4;
            }
            to.side(corners, texture, 1);
        }
        return to.build();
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
}
