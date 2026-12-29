package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.aveline.AvelineMoments;
import io.github.virtuouz.slop.bosses.entity.Look;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * Aveline's body goes to ash where it lies: from her feet to her head, and along the scythe to its
 * blade, each face shrinks into itself and darkens, one a little before the other.
 */
final class Crumble {
    /** How high the model reaches as it was made, in blocks. */
    private static final float HEIGHT = 4.1F;

    /** How much of the time one face takes. */
    private static final float EACH = 0.16F;

    private static final float UNEVEN = 0.14F;

    private Crumble() {}

    /** How far it has gone, 0 to 1. */
    static float share(LivingEntity boss, float partialTick) {
        float tick = boss.deathTime + partialTick - Look.blendTicks("death");
        return Mth.clamp(
                (tick - AvelineMoments.CRUMBLES)
                        / (AvelineMoments.CRUMBLED - AvelineMoments.CRUMBLES),
                0,
                1);
    }

    /** How much of a face is gone, 0 to 1. */
    static float gone(float share, Vector3f middle) {
        if (share <= 0) {
            return 0;
        }
        float noise =
                Mth.frac(Mth.sin(middle.x * 91.7F + middle.y * 47.3F + middle.z * 73.1F) * 437.5F);
        float starts =
                (Mth.clamp(middle.y / HEIGHT, 0, 1) * (1 - UNEVEN) + noise * UNEVEN) * (1 - EACH);
        return Mth.clamp((share - starts) / EACH, 0, 1);
    }

    static Vector3f middle(GeoQuad quad) {
        Vector3f sum = new Vector3f();
        for (GeoVertex vertex : quad.vertices()) {
            sum.add(vertex.position());
        }
        return sum.div(quad.vertices().length);
    }

    /** The face drawn towards its middle. */
    static GeoQuad shrunk(GeoQuad quad, Vector3f middle, float gone) {
        GeoVertex[] corners = new GeoVertex[quad.vertices().length];
        for (int i = 0; i < corners.length; i++) {
            GeoVertex corner = quad.vertices()[i];
            corners[i] =
                    new GeoVertex(
                            corner.position().lerp(middle, gone, new Vector3f()),
                            corner.texU(),
                            corner.texV());
        }
        return new GeoQuad(corners, quad.normal(), quad.direction());
    }

    static int darker(int color, float gone) {
        int light = (int) (255 * (1 - 0.7F * gone));
        return FastColor.ARGB32.multiply(color, FastColor.ARGB32.color(255, light, light, light));
    }
}
