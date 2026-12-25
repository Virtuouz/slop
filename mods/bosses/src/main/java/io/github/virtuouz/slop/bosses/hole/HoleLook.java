package io.github.virtuouz.slop.bosses.hole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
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
 * @param colors of the disk and the dust
 * @param dust how many streaks of dust are drawn in
 * @param reach how far out the dust starts, in blocks
 * @param openTicks how long it takes to open
 * @param closeTicks how long it takes to collapse; its last glow follows
 * @param uneven how unevenly the disk turns and how much it rocks, from not at all at 0 to 1
 */
public record HoleLook(
        float radius,
        float disk,
        float tilt,
        float heading,
        float speed,
        Colors colors,
        int dust,
        float reach,
        int openTicks,
        int closeTicks,
        float uneven) {
    /** How long the short glow after the collapse takes to fade. */
    public static final int GLOW_TICKS = 30;

    /**
     * @param hot the inner disk and the thin ring
     * @param mid the middle of the disk
     * @param cool its outer edge
     * @param lift how bright the faintest parts are, as a share of {@code cool}. Darker colors need
     *     more of it to stay visible against a dark sky.
     * @param dustFar the dust where it starts
     * @param dustMid the dust on its way in; close by it has the color {@code hot}
     * @param accent a second color, for sparks in the dust and a lip on the disk's inner edge
     * @param accentAmount how much of it there is, from none at 0 to 1
     */
    public record Colors(
            int hot,
            int mid,
            int cool,
            float lift,
            int dustFar,
            int dustMid,
            int accent,
            float accentAmount) {
        // Celophane's violet robe, lavender hair and gold jewelry.
        static final Colors DOOM =
                new Colors(0xF6EEFF, 0xC98FFF, 0x5518AC, 0.6F, 0xB59CF2, 0xEADDFF, 0xE0A540, 1);

        static final MapCodec<Colors> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        color("hot", DOOM.hot).forGetter(Colors::hot),
                                        color("mid", DOOM.mid).forGetter(Colors::mid),
                                        color("cool", DOOM.cool).forGetter(Colors::cool),
                                        number("lift", 0, 1, DOOM.lift).forGetter(Colors::lift),
                                        color("dust_far", DOOM.dustFar).forGetter(Colors::dustFar),
                                        color("dust_mid", DOOM.dustMid).forGetter(Colors::dustMid),
                                        color("accent", DOOM.accent).forGetter(Colors::accent),
                                        number("accent_amount", 0, 1, DOOM.accentAmount)
                                                .forGetter(Colors::accentAmount))
                                .apply(i, Colors::new));
    }

    /**
     * The hole of Celophane's Doom: violet, with gold like her jewelry. Its tilt and the reach of
     * its dust are for the fight to set.
     */
    public static final HoleLook DOOM =
            new HoleLook(6, 4.5F, 12, 0, 1, Colors.DOOM, 220, 36, 60, 30, 0);

    /** The same without the gold. */
    public static final HoleLook DOOM_PLAIN =
            DOOM.withColors(
                    new Colors(
                            0xF6EEFF, 0xC98FFF, 0x5518AC, 0.6F, 0xB59CF2, 0xEADDFF, 0xE0A540, 0));

    /** As the pictures of black holes usually show one. */
    public static final HoleLook ORANGE =
            DOOM.withColors(
                    new Colors(
                            0xFFF0D0, 0xF08A24, 0x6E1008, 0.35F, 0xA8988F, 0xF08A24, 0xE0A540, 0));

    public static final Codec<HoleLook> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    number("radius", 0.25F, 64, DOOM.radius)
                                            .forGetter(HoleLook::radius),
                                    number("disk", 1.5F, 8, DOOM.disk).forGetter(HoleLook::disk),
                                    number("tilt", -180, 180, DOOM.tilt).forGetter(HoleLook::tilt),
                                    number("heading", -360, 360, DOOM.heading)
                                            .forGetter(HoleLook::heading),
                                    number("speed", -8, 8, DOOM.speed).forGetter(HoleLook::speed),
                                    Colors.CODEC.forGetter(HoleLook::colors),
                                    whole("dust", 0, 1024, DOOM.dust).forGetter(HoleLook::dust),
                                    number("reach", 0, 128, DOOM.reach).forGetter(HoleLook::reach),
                                    whole("open_ticks", 1, 1200, DOOM.openTicks)
                                            .forGetter(HoleLook::openTicks),
                                    whole("close_ticks", 1, 1200, DOOM.closeTicks)
                                            .forGetter(HoleLook::closeTicks),
                                    number("uneven", 0, 1, 0).forGetter(HoleLook::uneven))
                            .apply(i, HoleLook::new));

    private static MapCodec<Float> number(String name, float min, float max, float usual) {
        return Codec.floatRange(min, max).optionalFieldOf(name, usual);
    }

    private static MapCodec<Integer> whole(String name, int min, int max, int usual) {
        return Codec.intRange(min, max).optionalFieldOf(name, usual);
    }

    private static MapCodec<Integer> color(String name, int usual) {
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
                colors,
                dust,
                reach,
                openTicks,
                closeTicks,
                uneven);
    }

    public HoleLook withColors(Colors with) {
        return new HoleLook(
                radius,
                disk,
                tilt,
                heading,
                speed,
                with,
                dust,
                reach,
                openTicks,
                closeTicks,
                uneven);
    }

    public HoleLook withUneven(float by) {
        return new HoleLook(
                radius, disk, tilt, heading, speed, colors, dust, reach, openTicks, closeTicks, by);
    }

    /** The seconds of turning after this many: they stall and catch up when it is uneven. */
    public double turningSeconds(double seconds) {
        return seconds + uneven * (0.3 * Math.sin(2.1 * seconds) + 0.12 * Math.sin(4.7 * seconds));
    }

    /** The look as it is at this moment, its disk rocking when it is uneven. */
    public HoleLook rocked(double seconds) {
        if (uneven <= 0) {
            return this;
        }
        return new HoleLook(
                radius,
                disk,
                tilt + (float) (uneven * 9 * Math.sin(1.7 * seconds)),
                heading + (float) (uneven * 7 * Math.sin(1.1 * seconds)),
                speed,
                colors,
                dust,
                reach,
                openTicks,
                closeTicks,
                uneven);
    }
}
