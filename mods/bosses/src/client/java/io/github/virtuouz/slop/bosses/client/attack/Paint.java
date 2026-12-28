package io.github.virtuouz.slop.bosses.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleFunction;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What the drawings of attacks are made with. Places are in the world; all of it gives its own
 * light. Pictures are named without {@code textures/effect/} and {@code .png}.
 */
public final class Paint {
    /** Just over the ground. */
    public static final double LIFT = 0.04;

    /** What is on a ground picture ends at this share of its width from the middle. */
    private static final double DECAL = 0.35;

    private final MultiBufferSource buffers;
    private final PoseStack.Pose pose;
    private final AttackEffect effect;
    private final Vec3 origin;
    private final Vec3 camera;

    // The game ends what one brush draws as soon as another kind is asked for.
    private RenderType open;
    private VertexConsumer buffer;

    /**
     * @param origin what the pose is moved to
     */
    Paint(
            MultiBufferSource buffers,
            PoseStack.Pose pose,
            AttackEffect effect,
            Vec3 origin,
            Vec3 camera) {
        this.buffers = buffers;
        this.pose = pose;
        this.effect = effect;
        this.origin = origin;
        this.camera = camera;
    }

    public Vec3 camera() {
        return camera;
    }

    /**
     * The light that an edge leaves on its real way, drawn by whichever mod does that, see {@link
     * BossTrails}. Nothing without one.
     *
     * @param now and {@code hit} in ticks, on the same clock as the edge
     */
    public void trail(
            ResourceLocation style, double now, double hit, DoubleFunction<BossTrails.Edge> edge) {
        BossTrails.draw(style, now, hit, edge, buffers);
        // It has asked for a kind of its own.
        open = null;
    }

    /** A color out of its parts from 0 to 255, darker or weaker by its strength from 0 to 1. */
    public static int light(int rgb, double strength) {
        float s = (float) Math.clamp(strength, 0, 1);
        return FastColor.ARGB32.color(
                255,
                (int) (FastColor.ARGB32.red(rgb) * s),
                (int) (FastColor.ARGB32.green(rgb) * s),
                (int) (FastColor.ARGB32.blue(rgb) * s));
    }

    public static int alpha(int rgb, double alpha) {
        return FastColor.ARGB32.color((int) (Math.clamp(alpha, 0, 1) * 255), rgb);
    }

    /** Adds its light to what is behind. Its strength is in the color, see {@link #light}. */
    public Brush glowing(String picture) {
        return new Brush(RenderType.eyes(texture(picture)), true);
    }

    /** Covers what is behind, as far as its alpha says. */
    public Brush covering(String picture) {
        return new Brush(RenderType.entityTranslucentEmissive(texture(picture)), false);
    }

    /** Whole pixels, which hide each other as blocks do. */
    public Brush solid(String picture) {
        return new Brush(RenderType.entityCutoutNoCull(texture(picture)), false);
    }

    // The same with a picture that isn't one of the files, such as one made by the game.

    public Brush glowing(ResourceLocation picture) {
        return new Brush(RenderType.eyes(picture), true);
    }

    public Brush solid(ResourceLocation picture) {
        return new Brush(RenderType.entityCutoutNoCull(picture), false);
    }

    /**
     * Whole pixels in the picture's own colors. Only those show whose alpha is no less than that of
     * the color given, so that a picture can burn away.
     */
    public Brush dissolving(ResourceLocation picture) {
        return new Brush(RenderType.dragonExplosionAlpha(picture), false);
    }

    private static ResourceLocation texture(String picture) {
        return SlopBosses.id("textures/effect/" + picture + ".png");
    }

    private VertexConsumer buffer(RenderType type) {
        if (type != open) {
            buffer = buffers.getBuffer(type);
            open = type;
        }
        return buffer;
    }

    /** Several may be used in turn. Each change costs a draw, so better one after the other. */
    public final class Brush {
        private final RenderType type;
        // Light is only drawn from the front by the game, so it is given both ways.
        private final boolean twice;

        private Brush(RenderType type, boolean twice) {
            this.type = type;
            this.twice = twice;
        }

        private void corner(Vec3 at, double u, double v, int color) {
            corner(at.x, at.y, at.z, u, v, color);
        }

        /** One corner of a face, four of which make one. For what is too much for {@link #face}. */
        public void corner(double x, double y, double z, double u, double v, int color) {
            buffer(type)
                    .addVertex(
                            pose,
                            (float) (x - origin.x),
                            (float) (y - origin.y),
                            (float) (z - origin.z))
                    .setColor(color)
                    .setUv((float) u, (float) v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(pose, 0, 1, 0);
        }

        /** A face from a to d, a and b with the first color, c and d with the second. */
        public void face(
                Vec3 a,
                Vec3 b,
                Vec3 c,
                Vec3 d,
                double u0,
                double v0,
                double u1,
                double v1,
                int first,
                int second) {
            corner(a, u0, v0, first);
            corner(b, u1, v0, first);
            corner(c, u1, v1, second);
            corner(d, u0, v1, second);
            if (twice) {
                corner(d, u0, v1, second);
                corner(c, u1, v1, second);
                corner(b, u1, v0, first);
                corner(a, u0, v0, first);
            }
        }

        /** Four corners in turn, each with its own place in the picture. */
        public void quad(Vec3[] at, double[][] uv, int color) {
            for (int i = 0; i < 4; i++) {
                corner(at[i], uv[i][0], uv[i][1], color);
            }
            for (int i = 3; twice && i >= 0; i--) {
                corner(at[i], uv[i][0], uv[i][1], color);
            }
        }

        /** The whole picture, turned to the viewer. */
        public void sprite(Vec3 at, double half, int color) {
            Vec3 to = camera.subtract(at).normalize();
            Vec3 right = new Vec3(to.z, 0, -to.x).normalize().scale(half);
            Vec3 up = to.cross(right.normalize()).scale(half);
            face(
                    at.subtract(right).subtract(up),
                    at.add(right).subtract(up),
                    at.add(right).add(up),
                    at.subtract(right).add(up),
                    0,
                    1,
                    1,
                    0,
                    color,
                    color);
        }

        /** A band from one place to another, its flat side turned to the viewer. */
        public void band(Vec3 from, Vec3 to, double wide, double wideAtEnd, int first, int second) {
            Vec3 across = to.subtract(from).cross(camera.subtract(from.lerp(to, 0.5))).normalize();
            Vec3 a = across.scale(wide / 2);
            Vec3 b = across.scale(wideAtEnd / 2);
            face(
                    from.subtract(a),
                    from.add(a),
                    to.add(b),
                    to.subtract(b),
                    0,
                    0,
                    1,
                    1,
                    first,
                    second);
        }

        /** A round tube that grows from one width to another, its picture running along it. */
        public void tube(
                Vec3 from,
                Vec3 to,
                double radius,
                double radiusAtEnd,
                int sides,
                double run,
                int first,
                int second) {
            Vec3 way = to.subtract(from);
            Vec3 along = way.normalize();
            Vec3 side =
                    Math.abs(along.y) > 0.99
                            ? new Vec3(1, 0, 0)
                            : along.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 other = side.cross(along);
            double length = way.length() / 8;
            for (int i = 0; i < sides; i++) {
                Vec3 one = around(side, other, i, sides);
                Vec3 two = around(side, other, i + 1, sides);
                face(
                        from.add(one.scale(radius)),
                        from.add(two.scale(radius)),
                        to.add(two.scale(radiusAtEnd)),
                        to.add(one.scale(radiusAtEnd)),
                        (double) i / sides,
                        -run,
                        (double) (i + 1) / sides,
                        length - run,
                        first,
                        second);
            }
        }

        private static Vec3 around(Vec3 side, Vec3 other, int i, int sides) {
            double angle = Math.PI * 2 * i / sides;
            return side.scale(Math.cos(angle)).add(other.scale(Math.sin(angle)));
        }

        /**
         * Lays a ground picture over the land, block by block, so that it follows every step.
         *
         * @param radius of what is on it
         * @param turn in radians
         */
        public void decal(Vec3 middle, double radius, double turn, double lift, int color) {
            double size = radius / DECAL;
            double cos = Math.cos(turn) / size;
            double sin = Math.sin(turn) / size;
            for (int x = Mth.floor(middle.x - radius); x <= Mth.floor(middle.x + radius); x++) {
                for (int z = Mth.floor(middle.z - radius); z <= Mth.floor(middle.z + radius); z++) {
                    double nearX = Math.clamp(middle.x, x, x + 1) - middle.x;
                    double nearZ = Math.clamp(middle.z, z, z + 1) - middle.z;
                    if (nearX * nearX + nearZ * nearZ > radius * radius) {
                        continue;
                    }
                    double y = ground(x + 0.5, z + 0.5, middle.y);
                    if (Double.isNaN(y)) {
                        continue;
                    }
                    for (int i = 0; i < 4; i++) {
                        int atX = x + (i == 1 || i == 2 ? 1 : 0);
                        int atZ = z + (i > 1 ? 1 : 0);
                        double dx = atX - middle.x;
                        double dz = atZ - middle.z;
                        corner(
                                new Vec3(atX, y + LIFT + lift, atZ),
                                0.5 + dx * cos - dz * sin,
                                0.5 + dx * sin + dz * cos,
                                color);
                    }
                }
            }
        }
    }

    /** The height of the land, worked out once for each block of a effect. */
    public double ground(double x, double z, double near) {
        if (!(effect.drawing instanceof Heights)) {
            effect.drawing = new Heights();
        }
        Heights heights = (Heights) effect.drawing;
        return heights.known.computeIfAbsent(
                BlockPos.asLong(Mth.floor(x), Mth.floor(near / 4), Mth.floor(z)),
                key -> Terrain.height(effect.level(), x, z, near));
    }

    /** That place on the land. */
    public Vec3 onGround(Vec3 at, double lift) {
        double y = ground(at.x, at.z, at.y);
        return new Vec3(at.x, (Double.isNaN(y) ? at.y : y) + LIFT + lift, at.z);
    }

    private static final class Heights {
        private final Map<Long, Double> known = new HashMap<>();
    }

    /**
     * How strong something may be that a player may stand in: weak close to the eye, so that light
     * never hides from them what comes next.
     */
    public double clear(Vec3 at) {
        return ease(at.distanceTo(camera), 1.5, 8);
    }

    /** The same for something long, by its nearest place. */
    public double clear(Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        double share =
                Math.clamp(
                        camera.subtract(from).dot(way) / Math.max(1.0E-6, way.lengthSqr()), 0, 1);
        return clear(from.add(way.scale(share)));
    }

    /** A pseudo-random share from 0 to 1, the same for the same numbers. */
    public static float random(int a, int b) {
        int mixed = a * 374761393 + b * 668265263;
        mixed = (mixed ^ mixed >>> 13) * 1274126177;
        return ((mixed ^ mixed >>> 16) >>> 8 & 0xFFFF) / 65535F;
    }

    /** From 0 to 1 while a value goes from one to another, slow at both ends. */
    public static double ease(double value, double from, double to) {
        double t = Math.clamp((value - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
