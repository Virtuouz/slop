package io.github.virtuouz.slop.combat.impl.body;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Where a body is drawn: where the player is, but for a movement of two turned to the other one and
 * a little nearer or further, so that hands reach. Only drawn so: the player isn't moved.
 *
 * @param yaw which way it faces, in degrees as the game counts
 * @param shift how far from the player it is drawn, level and in blocks
 * @param meeting where the other one is as seen from there, or null without one
 */
public record Staging(float yaw, Vector3f shift, @Nullable Meeting meeting) {
    /** Nobody is drawn further from where they are, in blocks. */
    public static final float MOST = 0.4F;

    /** The model's pixels in a block, as the game draws a player. */
    public static final float PIXELS = 16 / 0.9375F;

    // Two who hold hands have them so far in front, in pixels: arms that pull are hardly longer.
    private static final float HOLD = 9;

    // Of a body that lies along its look, this much behind and before its middle is the trunk.
    private static final float BEHIND = -0.15F;
    private static final float BEFORE = 0.5F;
    // Eyes this high are those of somebody who lies, whose head is so far in front, and from
    // the second on of somebody who doesn't.
    private static final float LOW = 0.5F;
    private static final float HIGH = 1.2F;
    private static final float HEAD = 0.75F;

    /**
     * The other one.
     *
     * @param way from the player to them, in blocks
     * @param yaw which way they face, in degrees
     * @param eyes how high their eyes are over their feet, in blocks
     */
    public record Other(Vector3f way, float yaw, float eyes) {}

    /**
     * @param p a pose's numbers, see {@link BodyChannel}
     * @param yaw which way the player's body faces
     * @param side 1 for a right-handed player, -1 for a left-handed one
     * @param scale how large the player is
     * @param room how far there is room to be drawn elsewhere, 0 to 1
     */
    public static Staging of(
            double[] p, float yaw, int side, float scale, float room, @Nullable Other other) {
        if (other == null) {
            return new Staging(yaw, new Vector3f(), null);
        }
        float face = Math.clamp((float) p[BodyChannel.FACE.at()], 0, 1);
        float clasp =
                Math.clamp(
                        (float) Math.max(p[BodyChannel.CLASP.at()], p[BodyChannel.CLASP.at() + 1]),
                        0,
                        1);
        float lies = Math.clamp((HIGH - other.eyes) / (HIGH - LOW), 0, 1);
        Vector3f body = trunk(other, lies);
        float far = (float) Math.hypot(body.x, body.z);
        // Right on top of each other there is no way to face.
        float known = Math.clamp(far / 0.2F, 0, 1);
        float to = (float) Math.toDegrees(Math.atan2(-body.x, body.z));
        float turned = yaw + (float) Math.IEEEremainder(to - yaw, 360) * face * known;
        float good = Meeting.AHEAD / PIXELS * scale;
        // Two who hold each other's hand share the way.
        float alone = far - good;
        float shared = far / 2 - HOLD / PIXELS * scale;
        float by = Math.clamp(alone + (shared - alone) * clasp, -MOST, MOST) * face * room * known;
        Vector3f shift = new Vector3f(body.x, 0, body.z);
        shift.mul(far < 1.0E-3F ? 0 : by / far);
        Vector3f eyes = new Vector3f(other.way).add(0, other.eyes, 0);
        eyes.fma(HEAD * lies, ahead(other.yaw));
        return new Staging(
                turned,
                shift,
                new Meeting(
                        seen(body, shift, turned, side, scale),
                        seen(new Vector3f(other.way).mul(0.5F), shift, turned, side, scale),
                        seen(eyes, shift, turned, side, scale)));
    }

    /** The place on somebody's trunk that is nearest to the player. */
    private static Vector3f trunk(Other other, float lies) {
        Vector3f ahead = ahead(other.yaw);
        float along = -(other.way.x * ahead.x + other.way.z * ahead.z);
        return ahead.mul(Math.clamp(along, BEHIND, BEFORE) * lies).add(other.way);
    }

    private static Vector3f ahead(float yaw) {
        double a = Math.toRadians(yaw);
        return new Vector3f((float) -Math.sin(a), 0, (float) Math.cos(a));
    }

    private static Vector3f seen(Vector3f at, Vector3f from, float yaw, int side, float scale) {
        Vector3f way = new Vector3f(at).sub(from).mul(PIXELS / scale);
        Vector3f ahead = ahead(yaw);
        return new Vector3f(
                side * (-way.x * ahead.z + way.z * ahead.x),
                way.y,
                way.x * ahead.x + way.z * ahead.z);
    }
}
