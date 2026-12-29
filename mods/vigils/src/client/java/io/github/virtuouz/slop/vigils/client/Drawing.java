package io.github.virtuouz.slop.vigils.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

/** Small squares that face the eye. */
public final class Drawing {
    public static final int BRIGHT = LightTexture.FULL_BRIGHT;

    private Drawing() {}

    /** A corner. It faces up, where the game's own light is strongest, as colors are final. */
    public static void corner(
            VertexConsumer out,
            PoseStack.Pose pose,
            float x,
            float y,
            float z,
            int color,
            float u,
            float v,
            int light) {
        out.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }

    /**
     * A square around a point.
     *
     * @param right to the right of the eye, one long
     * @param up up for the eye, one long
     * @param half half as long as its sides
     * @param color 0xAARRGGBB
     * @param u where the picture is white
     */
    public static void square(
            VertexConsumer out,
            PoseStack.Pose pose,
            float x,
            float y,
            float z,
            Vector3f right,
            Vector3f up,
            float half,
            int color,
            float u,
            float v,
            int light) {
        for (int i = 0; i < 4; i++) {
            float across = i == 1 || i == 2 ? half : -half;
            float along = i < 2 ? -half : half;
            corner(
                    out,
                    pose,
                    x + right.x * across + up.x * along,
                    y + right.y * across + up.y * along,
                    z + right.z * across + up.z * along,
                    color,
                    u,
                    v,
                    light);
        }
    }
}
