package io.github.virtuouz.slop.bosses.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * The dull glow in the burned edge of a cloth. A still one looks painted, so it wanders: each
 * corner of the cloth has its own light, which rises and falls with time and with where the corner
 * is. Which texels take it is in the texture {@code <name>_embers.png}. Only {@link #glimmers
 * cloth} is asked.
 */
final class Embers {
    /** The most light it gives, of a full one. */
    static final float MOST = 0.4F;

    private Embers() {}

    static boolean glimmers(String bone) {
        return bone.contains("banner") || bone.contains("sail") || bone.contains("shred");
    }

    /**
     * How bright it is at a place, 0 to {@link #MOST}. Two slow waves of different length, of which
     * only the crests show, so that most of the edge is dark at any time.
     *
     * @param x along the model, in blocks
     * @param time in ticks
     */
    static float light(float x, float y, float time) {
        float wave =
                Mth.sin(x * 2.3F + y * 1.7F - time * 0.045F)
                        + Mth.sin(x * -1.1F + y * 2.9F + time * 0.031F + 1.3F);
        return MOST * Mth.clamp(wave * 0.6F, 0, 1);
    }

    static void draw(GeoQuad quad, Matrix4f pose, VertexConsumer buffer, float time) {
        for (GeoVertex vertex : quad.vertices()) {
            Vector3f made = vertex.position();
            int light = (int) (255 * light(made.x, made.y, time));
            Vector3f at = pose.transformPosition(made, new Vector3f());
            buffer.addVertex(
                    at.x,
                    at.y,
                    at.z,
                    FastColor.ARGB32.color(255, light, light, light),
                    vertex.texU(),
                    vertex.texV(),
                    OverlayTexture.NO_OVERLAY,
                    LightTexture.FULL_BRIGHT,
                    0,
                    1,
                    0);
        }
    }
}
