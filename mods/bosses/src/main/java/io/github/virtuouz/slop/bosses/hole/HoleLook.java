package io.github.virtuouz.slop.bosses.hole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.Vec3;

/**
 * How a black hole is drawn, so that every boss can have its own.
 *
 * @param radius of the dark sphere, in blocks
 * @param disk how far the disk reaches, in radii of the sphere
 * @param tilt of the disk from level, in degrees
 * @param heading the compass direction it is tilted to, in degrees: 0 is south, 90 east
 * @param speed of the turning; 1 takes about five seconds a turn at the inner edge
 * @param hot the color of the inner disk and the thin ring
 * @param mid the color of the middle of the disk
 * @param cool the color of its outer edge
 * @param dust how many streaks of dust are drawn in
 * @param reach how far out the dust starts, in blocks
 * @param openTicks how long it takes to open
 * @param closeTicks how long it takes to collapse; its last glow follows
 */
public record HoleLook(
        float radius,
        float disk,
        float tilt,
        float heading,
        float speed,
        int hot,
        int mid,
        int cool,
        int dust,
        float reach,
        int openTicks,
        int closeTicks) {
    /** How long the short glow after the collapse takes to fade. */
    public static final int GLOW_TICKS = 30;

    public static final HoleLook DEFAULT =
            new HoleLook(4, 4.5F, 12, 0, 1, 0xFFF0D0, 0xF08A24, 0x6E1008, 220, 24, 60, 30);

    public static final Codec<HoleLook> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    number("radius", 0.25F, 64, DEFAULT.radius)
                                            .forGetter(HoleLook::radius),
                                    number("disk", 1.5F, 8, DEFAULT.disk).forGetter(HoleLook::disk),
                                    number("tilt", -180, 180, DEFAULT.tilt)
                                            .forGetter(HoleLook::tilt),
                                    number("heading", -360, 360, DEFAULT.heading)
                                            .forGetter(HoleLook::heading),
                                    number("speed", -8, 8, DEFAULT.speed)
                                            .forGetter(HoleLook::speed),
                                    color("hot", DEFAULT.hot).forGetter(HoleLook::hot),
                                    color("mid", DEFAULT.mid).forGetter(HoleLook::mid),
                                    color("cool", DEFAULT.cool).forGetter(HoleLook::cool),
                                    whole("dust", 0, 1024, DEFAULT.dust).forGetter(HoleLook::dust),
                                    number("reach", 0, 128, DEFAULT.reach)
                                            .forGetter(HoleLook::reach),
                                    whole("open_ticks", 1, 1200, DEFAULT.openTicks)
                                            .forGetter(HoleLook::openTicks),
                                    whole("close_ticks", 1, 1200, DEFAULT.closeTicks)
                                            .forGetter(HoleLook::closeTicks))
                            .apply(i, HoleLook::new));

    private static com.mojang.serialization.MapCodec<Float> number(
            String name, float min, float max, float usual) {
        return Codec.floatRange(min, max).optionalFieldOf(name, usual);
    }

    private static com.mojang.serialization.MapCodec<Integer> whole(
            String name, int min, int max, int usual) {
        return Codec.intRange(min, max).optionalFieldOf(name, usual);
    }

    private static com.mojang.serialization.MapCodec<Integer> color(String name, int usual) {
        return whole(name, 0, 0xFFFFFF, usual);
    }

    /** The disk's axis. It turns round it counterclockwise, seen from where this points. */
    public Vec3 axis() {
        double t = Math.toRadians(tilt);
        double h = Math.toRadians(heading);
        return new Vec3(Math.sin(t) * Math.sin(h), Math.cos(t), Math.sin(t) * Math.cos(h));
    }

    /**
     * The same hole with its disk turned for someone at a certain place, who then sees the far side
     * of it bent over the sphere. A disk seen from straight above or below looks like a plain ring.
     *
     * @param toViewer from the hole to them
     * @param lean how far above the disk's plane they look on it, in degrees: 0 is edge-on
     * @param roll how far the disk is turned from level in their sight, in degrees
     */
    public HoleLook aimedAt(Vec3 toViewer, float lean, float roll) {
        Vec3 view = toViewer.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : toViewer.normalize();
        Vec3 up = new Vec3(0, 1, 0).subtract(view.scale(view.y));
        // From straight above or below any direction is as good.
        up = up.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, -1) : up.normalize();
        Vec3 side = view.cross(up);
        double r = Math.toRadians(roll);
        Vec3 rolled = up.scale(Math.cos(r)).add(side.scale(Math.sin(r)));
        double l = Math.toRadians(lean);
        Vec3 axis = rolled.scale(Math.cos(l)).add(view.scale(Math.sin(l)));
        return new HoleLook(
                radius,
                disk,
                (float) Math.toDegrees(Math.acos(Math.clamp(axis.y, -1, 1))),
                (float) Math.toDegrees(Math.atan2(axis.x, axis.z)),
                speed,
                hot,
                mid,
                cool,
                dust,
                reach,
                openTicks,
                closeTicks);
    }
}
