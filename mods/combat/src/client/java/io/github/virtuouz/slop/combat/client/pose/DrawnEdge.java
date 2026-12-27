package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.function.DoubleFunction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Where the edge of a drawn weapon is: exactly as drawn now, and by its pose for other moments. */
final class DrawnEdge implements DoubleFunction<BossTrails.Edge> {
    private final Vec3 eye;
    private final double now;
    private final Matrix4f drawn;
    private final DoubleFunction<Matrix4f> pose;
    private final Matrix4f display;
    private final BladeModel.Edge edge;
    // From the pose to where the body is drawn in this picture.
    @Nullable private Matrix4f body;

    /**
     * @param eye what the positions of {@code drawn} are counted from
     * @param drawn where the item is drawn, without its model's own placement in the hand
     * @param pose the same by the pose alone, at any moment
     */
    DrawnEdge(
            Vec3 eye,
            double now,
            Matrix4f drawn,
            DoubleFunction<Matrix4f> pose,
            ItemGrip item,
            BladeModel.Edge edge) {
        this.eye = eye;
        this.now = now;
        this.drawn = drawn;
        this.pose = pose;
        this.display = item.display();
        this.edge = edge;
    }

    @Override
    public BossTrails.Edge apply(double time) {
        Matrix4f at;
        if (time == now) {
            at = new Matrix4f(drawn);
        } else {
            if (body == null) {
                body = new Matrix4f(drawn).mul(pose.apply(now).invert());
            }
            at = new Matrix4f(body).mul(pose.apply(time));
        }
        at.mul(display);
        return new BossTrails.Edge(
                point(at, edge.x(), edge.y()), point(at, edge.tipX(), edge.tipY()));
    }

    private Vec3 point(Matrix4f at, float x, float y) {
        Vector3f p = at.transformPosition(new Vector3f(x, y, 0));
        return eye.add(p.x, p.y, p.z);
    }
}
