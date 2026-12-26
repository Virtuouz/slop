package io.github.virtuouz.slop.downed.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Where a place in the world is on the screen. */
final class Marks {
    /** From the middle, -1 to 1 to the right and down, more beyond the edges. */
    record Spot(float x, float y, boolean ahead) {}

    private static final Matrix4f SEEN = new Matrix4f();
    private static Vec3 eye = Vec3.ZERO;

    private Marks() {}

    static void look(WorldRenderContext context) {
        eye = context.camera().getPosition();
        SEEN.set(context.projectionMatrix()).mul(context.positionMatrix());
    }

    static Spot of(Vec3 at) {
        Vec3 way = at.subtract(eye);
        Vector4f seen =
                SEEN.transform(new Vector4f((float) way.x, (float) way.y, (float) way.z, 1));
        boolean ahead = seen.w > 0.05F;
        // Behind the eye everything is mirrored.
        float depth = ahead ? seen.w : -Math.max(0.05F, Math.abs(seen.w));
        return new Spot(seen.x / Math.abs(depth), -seen.y / Math.abs(depth), ahead);
    }
}
