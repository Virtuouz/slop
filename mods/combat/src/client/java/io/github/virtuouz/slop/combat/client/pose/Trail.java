package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath.Cut;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Profile;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Style;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * One hand's trail, see {@link #draw}. It only knows where the edge is at which moment, not what
 * moves it.
 */
final class Trail {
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
    static boolean shows(Player player) {
        return range(player) >= 0;
    }

    static boolean near(Player player) {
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
                        stroke.hit,
                        (float) (ClientSettings.get().trail() * (own ? .72 : 1) * style.opacity()),
                        style.width() * (own ? .88 : 1),
                        own,
                        style.profile(),
                        stroke.near);
        path.draw(stroke.near, ribbon::strip);
    }

    static Vec3 eye() {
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
                        hit,
                        (float) (amount * style.opacity()),
                        style.width(),
                        false,
                        style.profile(),
                        true);
        Cut previous = null;
        for (double t = from; ; t = Math.min(t + STEP, to)) {
            Cut point = cut(t, edge);
            if (previous != null) ribbon.strip(previous, point);
            if (t >= to) break;
            previous = point;
        }
    }

    private record Ribbon(
            VertexConsumer out,
            Vec3 eye,
            double now,
            double life,
            double hit,
            float opacity,
            double width,
            boolean own,
            Profile profile,
            boolean near) {
        void strip(Cut a, Cut b) {
            Vec3 step = b.tip().subtract(a.tip());
            double speed = step.length() / (b.time() - a.time());
            float bright = opacity * (float) Math.clamp((speed - .055) * 3.6, 0, 1);
            if (bright < .01F || speed > 15) return;
            int stripes =
                    !near ? 1 : profile == Profile.CROWN ? 3 : profile == Profile.SPLIT ? 2 : 1;
            for (int stripe = 0; stripe < stripes; stripe++) {
                pair(bright, a, false, Vec3.ZERO, stripe);
                pair(bright, b, true, Vec3.ZERO, stripe);
            }
            // Seen edge on, the sheet disappears. Keep a thread of its first row on the tip.
            if (!near || profile == Profile.THREAD) return;
            double radius = own ? .0016 + .0025 * width : .003 + .007 * width;
            Vec3 rim = step.cross(a.tip().subtract(eye)).normalize().scale(radius);
            pair(bright, a, false, rim, 0);
            pair(bright, b, true, rim, 0);
        }

        // Fade an entire cross-section as it approaches the sight line in eye space.
        private static float clearAim(Vec3 a, Vec3 b) {
            Vec3 line = b.subtract(a);
            double square = line.x * line.x + line.y * line.y;
            double t =
                    square < 1e-9 ? 0 : Math.clamp(-(a.x * line.x + a.y * line.y) / square, 0, 1);
            Vec3 p = a.lerp(b, t);
            double radius = Math.hypot(p.x, p.y) / Math.max(.01, Math.abs(p.z));
            return (float) Math.clamp((radius - .018) / .052, 0, 1);
        }

        private void line(
                Vec3 tip,
                Vec3 full,
                double from,
                double to,
                float age,
                float alpha,
                boolean reverse) {
            vertex(out, tip.lerp(full, reverse ? from : to), age, 0, alpha);
            vertex(out, tip.lerp(full, reverse ? to : from), age, .05F, alpha);
        }

        private void pair(float bright, Cut cut, boolean reverse, Vec3 rim, int stripe) {
            float age = (float) Math.clamp((now - cut.time()) / life, 0, 1);
            float alpha =
                    bright
                            * (1 - age * age)
                            * (float) Math.clamp((3.1 - Math.abs(cut.time() - hit)) * 1.4, 0, 1);
            Vec3 tip = cut.tip().subtract(eye);
            boolean thread = rim != Vec3.ZERO;
            Vec3 inner =
                    thread
                            ? tip.subtract(rim)
                            : tip.lerp(cut.inside().subtract(eye), width * (1 - age * age * .42));
            if (thread) tip = tip.add(rim);
            if (own) alpha *= clearAim(inner, tip);
            float v =
                    thread || profile == Profile.THREAD
                            ? .06F
                            : profile == Profile.EDGE
                                    ? .18F
                                    : profile == Profile.BAND && width < .4 ? .54F : 1;
            if (near && !thread && (profile == Profile.SPLIT || profile == Profile.CROWN)) {
                Vec3 full = inner;
                inner = tip.lerp(full, profile == Profile.SPLIT ? .56 : .62);
                if (stripe == 1) {
                    line(tip, full, .74, .85, age, age < .86F ? alpha : 0, reverse);
                    return;
                }
                if (stripe == 2) {
                    line(tip, full, .94, 1, age, age < .64F ? alpha : 0, reverse);
                    return;
                }
            }
            vertex(out, reverse ? tip : inner, age, reverse ? 0 : v, alpha);
            vertex(out, reverse ? inner : tip, age, reverse ? v : 0, alpha);
        }
    }

    private static void vertex(VertexConsumer out, Vec3 v, float u, float t, float alpha) {
        out.addVertex((float) v.x, (float) v.y, (float) v.z)
                .setColor(1F, 1F, 1F, alpha)
                .setUv(u, t)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0, 1, 0);
    }
}
