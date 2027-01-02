package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.combat.impl.weapon.Tether;
import io.github.virtuouz.slop.combat.impl.weapon.harpoon.AirHooks;
import java.util.WeakHashMap;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Support follows the pin. Speed trails the boots until descent brings them in front. */
public final class SwingPose {
    public static boolean braced(Player p) {
        return weight(p) > .35f && !finishing(p, 0);
    }

    private static final WeakHashMap<Player, SwingPose> poses = new WeakHashMap<>();
    private static final WeakHashMap<Player, SwingPose> darts = new WeakHashMap<>();

    // Switching weapons must not transfer a hanging pose or a release velocity.
    private static WeakHashMap<Player, SwingPose> poses(Player player) {
        return WaitingPose.carriedGun(player) ? poses : darts;
    }

    private Stance pose;
    private float weight, free, lift;
    private Vector3f boots;
    private final Quaternionf turn = new Quaternionf();
    private int speedTick;
    private net.minecraft.world.phys.Vec3 prior, speed, lastPin;
    private double time;

    static Stance target(Player p) {
        return poses(p).get(p).pose;
    }

    static float weight(Player player) {
        var state = poses(player).get(player);
        return state == null || !WaitingPose.carriesTether(player) ? 0 : state.weight;
    }

    static boolean suspended(Player player) {
        var state = poses(player).get(player);
        return state != null && state.weight == 1 && WaitingPose.carriesTether(player);
    }

    static boolean finishing(Player player, float partial) {
        if (!WaitingPose.carriedGun(player)) return false;
        double age =
                player.level().getGameTime()
                        + partial
                        - player.getAttachedOrElse(AirHooks.FINISH, -100L);
        return age >= 0 && age < 18;
    }

    static Stance apply(Player player, float partial, Stance base) {
        if (!WaitingPose.carriesTether(player)) return base;
        var t = Tether.of(player);
        if (t != null && t.pin().y < player.getY() + 1.9 && player.onGround()) return base;
        var state = poses(player).computeIfAbsent(player, k -> new SwingPose());
        double now = player.tickCount + partial;
        float dt = Math.clamp((float) (now - state.time), 0, 1);
        state.time = now;
        double shot =
                player.level().getGameTime()
                        + partial
                        - player.getAttachedOrElse(AirHooks.FINISH, -100L);
        if (shot >= 0 && shot < 18 && t == null && WaitingPose.carriedGun(player)) {
            float phase = (float) Math.clamp(Math.min(shot / 6, (16 - shot) / 9), 0, 1);
            state.weight = phase * phase * (3 - 2 * phase);
            float recoil = (float) Math.max(0, Math.min((shot - 7) / 2, (14 - shot) / 5));
            int side = Bodies.side(player);
            var aim = base.around(.40f * side).looking(.46f - .59f * recoil);
            // Keep the firing elbow out as the grip passes under the shoulder.
            var hand = aim.main();
            var brace =
                    new Stance.Hand(
                            hand.fist(),
                            new Vector3f(-side, .22f, .36f),
                            hand.weapon(),
                            new Quaternionf(hand.weapon()));
            float back = (float) Math.sin(Math.PI * Math.clamp((shot - 4) / 5, 0, 1));
            float catchUp = (float) Math.sin(Math.PI * Math.clamp((shot - 10) / 5, 0, 1));
            state.pose =
                    aim.hands(brace, aim.other())
                            .feet(
                                    aim.mainFoot().moved(0, -1.65f * back, 2 * back),
                                    aim.otherFoot()
                                            .moved(
                                                    0,
                                                    -1.65f * catchUp - .65f * back,
                                                    -1.2f * back));
            return base.mix(state.pose, state.weight);
        }
        boolean airborne = state.weight > 0 && !player.onGround();
        state.weight =
                Math.clamp(state.weight + (t != null ? dt / 6 : airborne ? 0 : -dt / 8), 0, 1);
        if (t != null || airborne) {

            int side = Bodies.side(player);

            if (state.speed == null || state.speedTick != player.tickCount) {
                state.speedTick = player.tickCount;
                state.prior = state.speed == null ? player.getDeltaMovement() : state.speed;
                state.speed = player.getDeltaMovement();
            }
            var v = state.prior.lerp(state.speed, partial);
            state.free = t == null ? state.free + dt : 0;
            state.lift = t == null ? 0 : state.lift + dt;
            var inv = new Matrix4f(MovePoses.IN_WORLD).invert();
            var hips = new Vector3f(0, 12, 0);
            // The rendered cable can outlast the server latch by a fraction of a tick.
            // Keep the arms in line until the end starts travelling back.
            if (t != null) state.lastPin = t.pin();
            // Carry the angular velocity past release, then brake it before reversing.
            boolean loaded = t != null || (state.free < 1.5f && state.lastPin != null);
            var local =
                    loaded
                            ? inv.transformPosition(
                                            state.lastPin
                                                    .subtract(player.getPosition(partial))
                                                    .toVector3f())
                                    .sub(hips)
                            : new Vector3f(0, -1, -.55f);
            var axis = new Vector3f(local).normalize();
            var want = new Quaternionf().rotationTo(new Vector3f(0, -1, 0), axis);
            float difference = 2 * (float) Math.acos(Math.min(1, Math.abs(want.dot(state.turn))));
            // Unweight the shoulders before curling. Do not reverse at full speed.
            float rate =
                    t != null
                            ? (state.lift < 2 && airborne ? .18f : .72f)
                            : loaded
                                    ? .17f * (1.5f - state.free)
                                    : Math.min(.16f, .12f * (state.free - 1.5f));
            state.turn.slerp(want, Math.min(1, dt * rate / Math.max(.001f, difference)));
            var chest = new Quaternionf(state.turn);
            var up = chest.transform(new Vector3f(0, -1, 0));
            var across = chest.transform(new Vector3f(side, 0, 0));
            var front = chest.transform(new Vector3f(0, 0, -1));
            var shoulders = new Vector3f(hips).fma(10, up);
            var main = new Vector3f(shoulders).fma(8.35f, up).fma(-3.55f, across);
            var support = new Vector3f(shoulders).fma(8.35f, up).fma(3.55f, across);
            var weapon = Stance.turned(up, across);
            var right = new Stance.Hand(main, new Vector3f(across).negate().sub(front), weapon);
            var left = new Stance.Hand(support, new Vector3f(across).add(front), weapon);
            var drift = inv.transformDirection(v.toVector3f()).mul(.05859375f);
            float curl = (float) Math.sin(Math.PI * Math.min(1, state.free / 6));
            float reach =
                    t == null ? Math.min(1, state.free / 5) : (float) Math.clamp(-v.y * 1.7, 0, 1);
            var feet =
                    new Vector3f(hips)
                            .add(0, 9 - 3 * curl, 0)
                            .fma(-6 + 11 * reach, drift)
                            .add(0, 0, -3 * curl);
            // A change of tension reaches the boots after it reaches the hands.
            if (state.boots == null || state.weight == 0) state.boots = feet;
            else state.boots.lerp(feet, (float) (1 - Math.exp(-dt * .78)));
            feet = state.boots;
            var knee = new Vector3f(0, 0, -1);
            var a = new Stance.Foot(new Vector3f(feet).add(-2.5f * side, 0, 1), knee);
            var b = new Stance.Foot(new Vector3f(feet).add(2.5f * side, 0, -1), knee);
            state.pose =
                    new Stance(
                            hips,
                            chest,
                            chest,
                            new Quaternionf(chest).rotateX(-.67f),
                            right,
                            left,
                            a,
                            b);
        }
        return state.weight == 0 || state.pose == null ? base : base.mix(state.pose, state.weight);
    }
}
