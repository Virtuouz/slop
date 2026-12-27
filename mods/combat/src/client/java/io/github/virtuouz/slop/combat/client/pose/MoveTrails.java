package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.function.DoubleFunction;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** What a hand's weapon leaves in the air in a move. Its edge goes where the server strikes. */
final class MoveTrails {
    private final Trail trail = new Trail();
    @Nullable private Trail.Stroke last;

    /**
     * Along the path in the world, as others see it.
     *
     * @param item how the weapon is held outside
     * @param size how large a block of its model is
     */
    void world(
            Player player,
            ItemStack stack,
            ItemGrip item,
            float size,
            Run run,
            Seen seen,
            String track,
            double now,
            MultiBufferSource buffers) {
        BladeModel.Edge edge = item.edge().orElse(null);
        if (edge == null || !Trail.shows(player)) {
            return;
        }
        // The path counts from the grip, with the blade along z and its flat side along x.
        Matrix4f held =
                new Matrix4f()
                        .rotate(item.turn(new Vector3f(0, 0, 1), new Vector3f(1, 0, 0)))
                        .scale(size)
                        .translate(-item.grip().x, -item.grip().y, -item.grip().z)
                        .mul(item.display());
        Vec3 inside = point(held, edge.x(), edge.y());
        Vec3 tip = point(held, edge.tipX(), edge.tipY());
        if (seen.at(track, tip, now) == null) {
            return;
        }
        draw(
                stack,
                edge,
                run,
                track,
                now,
                false,
                Trail.near(player),
                time -> {
                    // Further back than anybody remembers, it is where it is now.
                    double at = seen.at(track, tip, time) == null ? now : time;
                    return new BossTrails.Edge(seen.at(track, inside, at), seen.at(track, tip, at));
                },
                buffers);
    }

    /** Along the own view's drawing. Places are seen from the eye. */
    void own(
            ItemStack stack,
            ItemGrip item,
            Matrix4f drawn,
            DoubleFunction<Matrix4f> pose,
            Run run,
            String track,
            double now,
            MultiBufferSource buffers) {
        BladeModel.Edge edge = item.edge().orElse(null);
        if (edge == null || ClientSettings.get().trail() <= 0) {
            return;
        }
        DrawnEdge path = new DrawnEdge(Vec3.ZERO, now, drawn, pose, item, edge);
        draw(stack, edge, run, track, now, true, true, path, buffers);
    }

    private void draw(
            ItemStack stack,
            BladeModel.Edge edge,
            Run run,
            String track,
            double now,
            boolean own,
            boolean near,
            DoubleFunction<BossTrails.Edge> path,
            MultiBufferSource buffers) {
        int number = 0;
        Trail.Stroke stroke = null;
        for (Graph.Blow blow : run.part().blows()) {
            number++;
            double hit = (run.time(blow.at().first()) + run.time(blow.at().end())) / 2;
            if (blow.track().equals(track) && now >= hit - Trail.BEFORE) {
                // One number for each blow of each node of each action.
                long swing = 31L * (31L * run.action() + run.node().hashCode()) + number;
                stroke =
                        new Trail.Stroke(
                                trail.style(
                                        swing,
                                        () -> TrailFiles.styles().player(Gear.identity(stack))),
                                edge.family(),
                                swing,
                                now,
                                hit,
                                own,
                                near);
            }
        }
        if (stroke == null && last != null && last.own() == own && last.hit() <= now) {
            // The next blow only winds up. What the one before left still fades.
            stroke =
                    new Trail.Stroke(
                            last.style(), last.family(), last.swing(), now, last.hit(), own, near);
        }
        last = stroke;
        if (stroke != null) {
            trail.draw(stroke, path, buffers);
        }
    }

    private static Vec3 point(Matrix4f held, float x, float y) {
        return new Vec3(held.transformPosition(new Vector3f(x, y, 0)));
    }
}
