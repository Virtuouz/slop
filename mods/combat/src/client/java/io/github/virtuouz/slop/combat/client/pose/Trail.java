package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.effect.Ribbon;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath.Cut;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Style;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * One hand's trail, see {@link #draw}. It only knows where the edge is at which moment, not what
 * moves it.
 */
public final class Trail {
    private static final double STEP = 1.0 / 12;
    // How long before and after the hit there is something to see, in ticks.
    static final double BEFORE = 3;
    private static final double AFTER = 3.3;
    // How far away trails are left, and how far away finely, in blocks and squared.
    private static final double FAR = 32 * 32;
    private static final double NEAR = 12 * 12;
    // A longer gap between two pictures is filled with poses, this many a tick.
    private static final double GAP = 0.49;
    private static final int FILLED = 3;
    // Nobody swings this far in a picture: the player was moved.
    private static final double JUMP = 5 * 5;

    // The players near enough to leave a trail, the closest first.
    private static final int[] visible = new int[16];
    private static final double[] ranges = new double[16];
    private static int count;

    /**
     * What a trail needs to know of a swing besides its path.
     *
     * @param family what the edge is made of
     * @param swing tells one swing from the next
     * @param now in ticks, on the same clock as {@code hit} and the path
     * @param own whether it is the player's own in first person. Then positions are seen from the
     *     eye, else they are in the world
     * @param near whether it is close enough to be drawn finely
     */
    record Stroke(
            Style style,
            String family,
            long swing,
            double now,
            double hit,
            boolean own,
            boolean near) {
        double life() {
            return style.ticks() * (own ? .92 : 1);
        }

        ResourceLocation texture() {
            return style.texture(family);
        }
    }

    private record Pending(Trail trail, Stroke stroke) {}

    // Distant trails wait until all entities are drawn, so that those of one texture are drawn
    // together.
    private static final ArrayList<Pending> distant = new ArrayList<>();

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (context.consumers() != null && !distant.isEmpty()) {
                distant.sort(Comparator.comparing(p -> p.stroke.texture()));
                for (Pending p : distant) {
                    p.trail.paint(p.stroke, context.consumers());
                }
            }
            distant.clear();
        });
        // Players are drawn on screens too, such as the inventory. No trail there.
        WorldRenderEvents.END.register(context -> count = 0);
        WorldRenderEvents.START.register(context -> {
            distant.clear();
            count = 0;
            if (ClientSettings.get().trail() <= 0) return;
            Vec3 eye = context.camera().getPosition();
            var look = context.camera().getLookVector();
            for (Player player : context.world().players()) {
                if (player == context.camera().getEntity() && !context.camera().isDetached())
                    continue;
                Vec3 offset = player.getBoundingBox().getCenter().subtract(eye);
                double distance = offset.lengthSqr();
                if (distance > FAR || offset.x * look.x + offset.y * look.y + offset.z * look.z < 0)
                    continue;
                int at = count;
                while (at > 0 && ranges[at - 1] > distance) {
                    if (at < visible.length) {
                        visible[at] = visible[at - 1];
                        ranges[at] = ranges[at - 1];
                    }
                    at--;
                }
                if (at == visible.length) continue;
                visible[at] = player.getId();
                ranges[at] = distance;
                count = Math.min(count + 1, visible.length);
            }
        });
    }

    /** Whether this player's trail is drawn in this picture. */
    public static boolean shows(Player player) {
        return range(player) >= 0;
    }

    public static boolean near(Player player) {
        return range(player) < NEAR;
    }

    private static double range(Player player) {
        for (int i = 0; i < count; i++) if (visible[i] == player.getId()) return ranges[i];
        return -1;
    }

    private final TrailPath path = new TrailPath();
    private long start = -1;
    private boolean eyes;
    // The weapon's style, looked up once for each swing.
    private long styled = -1;
    private Style style;

    Style style(long swing, Supplier<Style> weapon) {
        if (styled != swing || style == null) {
            style = weapon.get();
            styled = swing;
        }
        return style;
    }

    /**
     * Follows the edge up to this picture and draws where it was.
     *
     * @param edge where the edge is at a moment up to {@code stroke.now}. It is asked for now, and
     *     close by for a few moments since the last picture if that was long ago
     */
    void draw(Stroke stroke, DoubleFunction<BossTrails.Edge> edge, MultiBufferSource buffers) {
        double now = stroke.now;
        if (start != stroke.swing
                || eyes != stroke.own
                || !path.isEmpty()
                        && (now < path.last().time() || now - path.last().time() > stroke.life())) {
            path.clear();
        }
        start = stroke.swing;
        eyes = stroke.own;
        path.forget(now - stroke.life());
        if (now < stroke.hit + AFTER) {
            Cut end = cut(now, edge);
            if (!path.isEmpty() && end.tip().distanceToSqr(path.last().tip()) > JUMP) path.clear();
            if (stroke.near && !path.isEmpty() && now - path.last().time() > GAP) {
                double last = path.last().time();
                int steps = (int) Math.ceil((now - last) * FILLED);
                for (int i = 1; i < steps; i++)
                    path.add(cut(last + (now - last) * i / steps, edge));
            }
            path.add(end);
        }
        if (!path.drawable()) return;
        if (stroke.near) paint(stroke, buffers);
        else distant.add(new Pending(this, stroke));
    }

    private void paint(Stroke stroke, MultiBufferSource buffers) {
        Style style = stroke.style;
        boolean own = stroke.own;
        Ribbon ribbon =
                new Ribbon(
                        buffers.getBuffer(
                                RenderType.entityTranslucentEmissive(stroke.texture(), false)),
                        own ? Vec3.ZERO : eye(),
                        stroke.now,
                        stroke.life(),
                        (float) (ClientSettings.get().trail() * (own ? .72 : 1) * style.opacity()),
                        style.width() * (own ? .88 : 1),
                        own,
                        style.profile(),
                        stroke.near);
        path.draw(stroke.near, (from, to) -> ribbon.swing(from, to, stroke.hit));
    }

    public static Vec3 eye() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    private static Cut cut(double time, DoubleFunction<BossTrails.Edge> edge) {
        BossTrails.Edge at = edge.apply(time);
        return new Cut(time, at.inside(), at.tip());
    }

    /** A boss's sweep. Its renderer gives the whole path in every picture. */
    static void boss(
            ResourceLocation id,
            double now,
            double hit,
            DoubleFunction<BossTrails.Edge> edge,
            MultiBufferSource buffers) {
        Style style = TrailFiles.styles().boss(id);
        double amount = ClientSettings.get().trail();
        double from = Math.max(0, Math.max(hit - BEFORE, now - style.ticks()));
        double to = Math.min(now, hit + AFTER);
        if (amount <= 0 || to <= from) return;
        VertexConsumer out =
                buffers.getBuffer(
                        RenderType.entityTranslucentEmissive(style.texture("metal"), false));
        Ribbon ribbon =
                new Ribbon(
                        out,
                        eye(),
                        now,
                        style.ticks(),
                        (float) (amount * style.opacity()),
                        style.width(),
                        false,
                        style.profile(),
                        true);
        Cut previous = null;
        for (double t = from; ; t = Math.min(t + STEP, to)) {
            Cut point = cut(t, edge);
            if (previous != null) ribbon.swing(previous, point, hit);
            if (t >= to) break;
            previous = point;
        }
    }
}
