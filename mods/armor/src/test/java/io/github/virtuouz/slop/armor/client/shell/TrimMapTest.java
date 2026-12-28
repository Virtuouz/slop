package io.github.virtuouz.slop.armor.client.shell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.armor.client.shell.ShellModel.Limb;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/**
 * A plate exactly where vanilla's armor is takes exactly vanilla's part of a trim's picture: every
 * corner of every face, as the game's own model lays it out.
 */
class TrimMapTest {
    private static final int CORNER = 5;
    private static final int FACE = 4 * CORNER + 4;

    @Test
    void theHead() {
        compare(Limb.HEAD, cube(0, 0, -4, -8, -4, 8, 8, 8, false), Direction.UP);
    }

    @Test
    void theBody() {
        compare(Limb.BODY, cube(16, 16, -4, 0, -2, 8, 12, 4, false));
    }

    @Test
    void theArms() {
        compare(Limb.RIGHT_ARM, cube(40, 16, -3, -2, -2, 4, 12, 4, false));
        compare(Limb.LEFT_ARM, cube(40, 16, -1, -2, -2, 4, 12, 4, true));
    }

    @Test
    void theLegs() {
        compare(Limb.RIGHT_LEG, cube(0, 16, -2, 0, -2, 4, 12, 4, false));
        compare(Limb.LEFT_LEG, cube(0, 16, -2, 0, -2, 4, 12, 4, true));
    }

    @Test
    void whatLiesBeyondTakesOnePixelAndNotTheLineBetweenTwo() {
        // A plate beside the hip, wholly outside the leg to the wearer's right and below its end.
        for (float[] face : faces(cube(0, 16, -4, 13, -1, 1, 2, 2, false))) {
            float[] laid = TrimMap.lay(face, Limb.RIGHT_LEG, 2, false, FACE, CORNER);
            for (int i = 0; i < 4; i++) {
                float v = laid[i * CORNER + 4] * 32;
                assertTrue(v > 31.5F && v < 32, "Row " + v);
                if (Math.abs(face[FACE - 2]) > 0.9F) {
                    float u = laid[i * CORNER + 3] * 64;
                    assertTrue(Math.abs(u - Math.round(u)) > 0.01F, "Column " + u);
                }
            }
        }
    }

    private static ModelPart.Cube cube(
            int u, int v, int x, int y, int z, int w, int h, int d, boolean mirror) {
        return new ModelPart.Cube(
                u, v, x, y, z, w, h, d, 0, 0, 0, mirror, 64, 32, EnumSet.allOf(Direction.class));
    }

    private static void compare(Limb limb, ModelPart.Cube cube, Direction... more) {
        Set<Direction> sides =
                EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
        sides.addAll(List.of(more));
        int compared = 0;
        for (float[] face : faces(cube)) {
            Direction side = Direction.getNearest(face[FACE - 4], face[FACE - 3], face[FACE - 2]);
            // The model hangs head down, and its ends below are never seen.
            if (!sides.contains(side == Direction.DOWN ? Direction.UP : side)) {
                continue;
            }
            // A head has two ends; only the crown has a picture of its own here.
            if (side == Direction.DOWN || side == Direction.UP) {
                if (face[1] * 16 > -7) {
                    continue;
                }
            }
            float[] laid = TrimMap.lay(face, limb, 0, false, FACE, CORNER);
            for (int i = 0; i < 4; i++) {
                String where = limb + " " + side + " corner " + i;
                assertEquals(face[i * CORNER + 3], laid[i * CORNER + 3], 1.0E-5F, where + ": u");
                assertEquals(face[i * CORNER + 4], laid[i * CORNER + 4], 1.0E-5F, where + ": v");
            }
            compared++;
        }
        assertEquals(sides.size(), compared);
    }

    /** What the game draws of it: four corners with their places in the picture, and the normal. */
    private static List<float[]> faces(ModelPart.Cube cube) {
        Corners corners = new Corners();
        cube.compile(new PoseStack().last(), corners, 0, 0, -1);
        assertTrue(corners.faces.size() == 6);
        return corners.faces;
    }

    private static final class Corners implements VertexConsumer {
        private final List<float[]> faces = new ArrayList<>();
        private int corner;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (corner % 4 == 0) {
                faces.add(new float[FACE]);
            }
            int at = corner++ % 4 * CORNER;
            float[] face = faces.getLast();
            face[at] = x;
            face[at + 1] = y;
            face[at + 2] = z;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            int at = (corner - 1) % 4 * CORNER;
            faces.getLast()[at + 3] = u;
            faces.getLast()[at + 4] = v;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            float[] face = faces.getLast();
            face[FACE - 4] = x;
            face[FACE - 3] = y;
            face[FACE - 2] = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }
    }
}
