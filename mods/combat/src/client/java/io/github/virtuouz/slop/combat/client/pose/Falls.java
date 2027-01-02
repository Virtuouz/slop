package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.weapon.dagger.DaggerFall;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Quarter-tick reactions from #1228. The server moves the hips. See art/falls.py. */
public final class Falls {
    private Falls() {}

    private enum Clip {
        BACK,
        FRONT,
        SWEEP,
        THROWN,
        HAMMER,
        PAIRED,
        ZOMBIE,
        SKELETON,
        THROUGH,
        ROLL_BACK,
        LEFT,
        RIGHT,
        RUN;
        float[][] frames;
        final boolean[] folded = new boolean[2];

        static {
            try (var in =
                    new DataInputStream(
                            new GZIPInputStream(
                                    Falls.class.getResourceAsStream(
                                            "/assets/slop_combat/falls.gz")))) {
                for (var c : values()) {
                    c.frames = new float[in.readUnsignedShort()][60];
                    for (var row : c.frames)
                        for (int j = 0; j < 60; j++) row[j] = in.readShort() / 8192f;
                    // Some authored elbows fold past pi. Interpolating the signed hinge
                    // across that seam would throw the wrist through a full circle.
                    for (int i = 1; i < c.frames.length; i++)
                        for (int side = 0; side < 2; side++) {
                            int k = 54 + 5 * side;
                            if (Math.abs(c.frames[i][k] - c.frames[i - 1][k]) > Math.PI)
                                c.folded[side] = true;
                        }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private record Roll(Clip clip, long start, double ticks, float facing) {}

    private static final Map<Player, Roll> rolls = new WeakHashMap<>();
    private static final Map<LivingEntity, Knockdown.Motion> last = new WeakHashMap<>();

    public static void roll(Player p, double x, double z, double length) {
        var m = Knockdown.motion(p);
        if (m == null) m = last.remove(p);
        if (m == null) return;
        double a = Math.toRadians(m.facing());
        double side = x * Math.cos(a) + z * Math.sin(a);
        Clip clip =
                m.phase() == Knockdown.Phase.FALL
                        ? Clip.THROUGH
                        : Math.abs(side) < .5
                                ? Clip.ROLL_BACK
                                : side < 0 ? Clip.RIGHT : p.isSprinting() ? Clip.RUN : Clip.LEFT;
        rolls.put(p, new Roll(clip, p.tickCount, length, m.facing()));
    }

    public static boolean rolling(Player p) {
        var r = rolls.get(p);
        if (r == null) return false;
        if (p.tickCount - r.start < r.ticks) return true;
        rolls.remove(p);
        return false;
    }

    public static boolean supported(LivingEntity b) {
        return b instanceof Player || b instanceof Zombie || b instanceof AbstractSkeleton;
    }

    private static final Map<LivingEntity, FallJoin> joins = new WeakHashMap<>();

    public static float facing(LivingEntity b, float yaw, float partial) {
        var m = Knockdown.motion(b);
        var drawing = FallJoin.Drawing.STAND;
        if (m != null) {
            drawing = FallJoin.Drawing.FALL;
            yaw = m.facing();
        } else if (b instanceof Player p && rolling(p)) {
            drawing = FallJoin.Drawing.ROLL;
            yaw = rolls.get(p).facing;
        } else if (b.hurtTime > 0 || b instanceof Zombie && b.swinging)
            drawing = FallJoin.Drawing.HIT;
        return joins.computeIfAbsent(b, k -> new FallJoin())
                .face(drawing, (double) b.tickCount + partial, yaw);
    }

    private static Clip clip(LivingEntity b, Knockdown.Motion m) {
        if (b instanceof Zombie) return Clip.ZOMBIE;
        if (b instanceof AbstractSkeleton) return Clip.SKELETON;
        return switch (m.from()) {
            case LEFT, RIGHT -> Clip.SWEEP;
            case BACK -> Clip.FRONT;
            case FRONT ->
                    m.strength() > 1.5
                            ? Clip.THROWN
                            : b.getMainHandItem().is(Items.MACE)
                                    ? Clip.HAMMER
                                    : !b.getOffhandItem().isEmpty() ? Clip.PAIRED : Clip.BACK;
        };
    }

    private record Frame(Clip clip, int index, float fraction, boolean flip, boolean roll) {
        float key(int frame, int channel) {
            var frames = clip.frames;
            float value = frames[frame][channel];
            // The tuck plays at almost twice the drawn rate. Sample the arm
            // turn across half a live tick to keep the elbow's arc continuous.
            if (roll && channel >= 50 && frame >= 2 && frame + 2 < frames.length)
                return .5f * value
                        + .25f * (frames[frame - 2][channel] + frames[frame + 2][channel]);
            return value;
        }

        float at(int i) {
            float a = key(index, i);
            return fraction == 0 ? a : a + (key(index + 1, i) - a) * fraction;
        }

        Vector3f point(int i) {
            return new Vector3f((flip ? -16 : 16) * at(i), 24 + 16 * at(i + 1), 16 * at(i + 2));
        }

        Quaternionf turn(int i) {
            return new Quaternionf(
                            at(i),
                            flip ? -at(i + 1) : at(i + 1),
                            flip ? -at(i + 2) : at(i + 2),
                            at(i + 3))
                    .normalize();
        }

        void limb(ModelPart arm, ModelPart leg, int i, int side, boolean pairedDaggers) {
            int index = i == 14 ? 50 : 55;
            if (clip.folded[i == 14 ? 0 : 1]) {
                // Follow the keyed hand and elbow throughout this reach.
                ThirdPerson.place(
                        arm,
                        Skeleton.arm(point(i), point(i + 6), point(i + 3).sub(point(i)), side),
                        1);
            } else {
                // Follow the authored arm rotation even at full extension. Re-solving
                // a nearly straight elbow from a quantized pole can flip its plane.
                Quaternionf rotation = turn(index);
                Vector3f shoulder = point(i).sub(rotation.transform(new Vector3f(side, 0, 0)));
                ThirdPerson.place(
                        arm, new Limb(shoulder, rotation, new Bend(at(index + 4), 4, 0)), 1);
            }
            var hip = point(i + 9);
            var sole = point(i + 15);
            if (pairedDaggers) sole = DaggerFall.sole(hip, sole);
            ThirdPerson.place(
                    leg, Limb.reach(hip, sole, 12, 6, false, point(i + 12).sub(hip), 0), 1);
        }
    }

    /**
     * The chest travels first. Keep the thrown shoulder and hip sockets, but let the arms hang and
     * lower the boots to skim the supporting surface.
     */
    public static void drag(HumanoidModel<?> h, float weight) {
        Frame f = new Frame(Clip.THROWN, 9, 0, false, false);
        float sink = Math.min(-f.at(30), -f.at(48)) - .17f;
        for (int i : new int[] {14, 32}) {
            boolean left = i == 14;
            var arm = left ? h.leftArm : h.rightArm;
            var leg = left ? h.leftLeg : h.rightLeg;
            var shoulder = f.point(i).add(0, 16 * sink, 0);
            var hip = f.point(i + 9).add(0, 16 * sink, 0);
            ThirdPerson.place(
                    arm,
                    new Limb(
                            shoulder,
                            new Quaternionf().rotationXYZ(-.49f, 0, left ? -.19f : .19f),
                            new Bend(.24f, 4, 0)),
                    weight);
            ThirdPerson.place(
                    leg,
                    Limb.reach(
                            hip,
                            f.point(i + 15).add(0, 16 * sink, 0),
                            12,
                            6,
                            false,
                            f.point(i + 12).sub(f.point(i + 9)),
                            0),
                    weight);
        }
        ThirdPerson.place(
                h.body, new Limb(f.point(0).add(0, 16 * sink, 0), f.turn(3), Bend.NONE), weight);
        ThirdPerson.place(
                h.head, new Limb(f.point(7).add(0, 16 * sink, 0), f.turn(10), Bend.NONE), weight);
        h.hat.copyFrom(h.head);
    }

    public static boolean pose(LivingEntity b, HumanoidModel<?> h, float partial) {
        var join = joins.get(b);
        if (join == null || !b.isAlive()) return false;
        boolean posed = sample(b, h, partial, join);
        if (!join.draw(h, (double) b.tickCount + partial) && !posed) return false;
        h.hat.copyFrom(h.head);
        if (h instanceof PlayerModel<?> p) ThirdPerson.layers(p);
        return true;
    }

    private static boolean sample(
            LivingEntity b, HumanoidModel<?> h, float partial, FallJoin join) {
        var m = Knockdown.motion(b);
        float tick;
        boolean flip = false;
        Clip c;
        if (m != null) {
            last.put(b, m);
            tick = join.tick(m, b.level().getGameTime(), (double) b.tickCount + partial);
            c = clip(b, m);
            flip = c == Clip.SWEEP && m.from() == Knockdown.From.LEFT;
        } else {
            last.remove(b);
            if (!(b instanceof Player p) || !rolling(p)) return false;
            var r = rolls.get(p);
            c = r.clip;
            float t = (float) Math.clamp((b.tickCount - r.start + partial) / r.ticks, 0, 1);
            float from = c == Clip.THROUGH ? 5 : 7;
            tick = from + (21.5f - from) * t;
        }

        float index = Math.clamp(tick * 4, 0, c.frames.length - 1);
        int i = (int) index;
        Frame f = new Frame(c, i, index - i, flip, m == null);
        ThirdPerson.place(h.body, new Limb(f.point(0), f.turn(3), Bend.NONE), 1);
        ThirdPerson.place(h.head, new Limb(f.point(7), f.turn(10), Bend.NONE), 1);
        f.limb(h.leftArm, h.leftLeg, flip ? 32 : 14, 1, false);
        f.limb(
                h.rightArm,
                h.rightLeg,
                flip ? 14 : 32,
                -1,
                (c == Clip.PAIRED || c == Clip.THROWN)
                        && b instanceof Player p
                        && WaitingPose.paired(p)
                        && net.minecraft.core.registries.BuiltInRegistries.ITEM
                                .getKey(p.getMainHandItem().getItem())
                                .getPath()
                                .equals("dagger"));

        return true;
    }
}
