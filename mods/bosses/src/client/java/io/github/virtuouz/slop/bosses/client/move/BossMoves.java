package io.github.virtuouz.slop.bosses.client.move;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.combat.MoveView;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Draws a boss where the combat engine has it. While a move runs, its clip is the whole body, asked
 * for the very moment the engine is at. As one move leads into another, both go on while she passes
 * from the first into the second: the blade goes the short way, the hands stay on it, and the feet
 * take steps.
 */
public final class BossMoves {
    /** What a boss's model and moves are like. All its moves are in a folder of its name. */
    public record Shape(float units, float pixels, String weapon, Vector3f middle) {}

    // Units to a block, her model's pixels to a unit, and the middle of her scythe's turning.
    static final Map<String, Shape> SHAPES =
            Map.of("aveline", new Shape(16 / 1.27F, 4, "scythe", new Vector3f(0, 11, -9)));

    /** So long a move goes on under what comes after it, in ticks. */
    static final double FADES = 8;

    /** What a move leaves on the floor is gone after so many ticks. */
    static final double LEFT = 160;

    private static final float STEP = 3;

    // With both feet so many blocks over the floor it takes no steps.
    private static final double ALOFT = 0.5;

    // A hand on the shaft is no farther from it than this, in the model's units. A claw is large.
    private static final float HOLDS = 8;
    private static final Map<Boss, BossMoves> ALL = new WeakHashMap<>();

    private final Shape shape;
    private final List<Played> played = new ArrayList<>();
    @Nullable Model model;
    // The weapon's bone and those that carry it, from the outermost on.
    private List<GeoBone> carriers = List.of();

    /** Where bones and clips come from. The bones are shared by all bosses of a kind. */
    public record Model(
            Function<String, GeoBone> bone,
            Function<String, MoveClip> clip,
            Function<ResourceLocation, MoveScene> scene) {}

    BossMoves(Shape shape) {
        this.shape = shape;
    }

    public static void forget() {
        ALL.clear();
        MoveScene.forget();
    }

    /** Whether a move of it, or what one left behind, is still to be drawn. */
    public static boolean isSeen(Boss boss) {
        BossMoves moves = ALL.get(boss);
        return moves != null && !moves.played.isEmpty();
    }

    static Map<Boss, BossMoves> all() {
        return ALL;
    }

    @Nullable
    static BossMoves of(Boss boss) {
        return ALL.get(boss);
    }

    Shape shape() {
        return shape;
    }

    List<Played> played() {
        return played;
    }

    static double clock(Boss boss, float partialTick) {
        return boss.tickCount + (double) partialTick;
    }

    // What goes on

    /** Hears of what the engine does. As often as one likes. */
    void look(Boss boss, float partialTick) {
        look(
                MoveView.of(boss).orElse(null),
                boss.kind().name() + "/",
                clock(boss, partialTick),
                partialTick);
    }

    void look(@Nullable MoveView.Shown view, String folder, double clock, float partialTick) {
        Played last = played.isEmpty() ? null : played.getLast();
        if (view == null
                || !view.move().getNamespace().equals(SlopBosses.MOD_ID)
                || !view.move().getPath().startsWith(folder)) {
            if (last != null && !last.isOver()) {
                last.end = clock;
            }
        } else {
            double now = view.now(partialTick);
            double tick = view.tick(now);
            if (tick < 0) {
                // The next one begins later in this tick. Until then the last one goes on.
                return;
            }
            Vec3 at = view.at("stand", Vec3.ZERO, now);
            Vec3 ahead = view.at("stand", new Vec3(0, 0, 1), now);
            if (at == null || ahead == null) {
                return;
            }
            Vec3 way = ahead.subtract(at);
            Played.Stand stand =
                    new Played.Stand(at, (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG));
            if (last == null || last.isOver() || last.action != view.action()) {
                Played next = begin(view.move(), view.action(), folder, stand);
                next.start = clock - tick;
                if (last != null) {
                    last.end = Math.min(last.end, next.start);
                    next.turned = last.turned + last.scene.turned(last.end - last.start);
                }
                played.add(next);
                last = next;
            }
            last.stand = stand;
            last.start = clock - tick;
            double passed = view.passage(now);
            if (passed > 0 && passed < 1) {
                last.takes = tick / unsmooth(passed);
            } else if (passed == 0) {
                last.takes = Math.max(last.takes, 1);
            }
        }
        played.removeIf(one -> one.isOver() && clock - one.end > LEFT);
    }

    private Played begin(ResourceLocation move, int action, String folder, Played.Stand stand) {
        MoveClip clip = model.clip.apply("fight_" + move.getPath().substring(folder.length()));
        return new Played(move, action, model.scene.apply(move), clip, stand);
    }

    /** The share of the way that was smoothed to this. */
    static double unsmooth(double share) {
        return 0.5 - Math.sin(Math.asin(1 - 2 * share) / 3);
    }

    static float smooth(double share) {
        double part = Math.clamp(share, 0.0, 1.0);
        return (float) (part * part * (3 - 2 * part));
    }

    // The weapon

    /** Where a thing is in the world, and how it is turned. */
    record Held(Vec3 at, Quaternionf turn) {
        Held toward(Held to, float part) {
            return new Held(at.lerp(to.at, part), new Quaternionf(turn).slerp(to.turn, part));
        }
    }

    /** Where a move has the weapon at a moment, by the middle of its turning. */
    private Held held(Played one, double clock) {
        return held(shape, carriers, one, clock);
    }

    static Held held(Shape shape, List<GeoBone> carriers, Played one, double clock) {
        return held(shape, carriers, middle(shape, carriers.getLast()), one, clock);
    }

    /**
     * @param spot what of the last bone, in the model's pixels
     */
    private static Held held(
            Shape shape, List<GeoBone> carriers, Vector3f spot, Played one, double clock) {
        double tick = clock - one.start;
        Matrix4f pose = new Matrix4f();
        for (GeoBone bone : carriers) {
            pose = one.clip.at(bone.getName(), tick).under(pose, bone);
        }
        Vector3f middle = new Vector3f(spot);
        pose.transformPosition(middle).div(shape.pixels).add(one.stepped(tick));
        Matrix4f world = one.stand.from(one.stand.at(), shape.units);
        Vector3f at = world.transformPosition(middle);
        return new Held(
                one.stand.at().add(at.x, at.y, at.z),
                world.getUnnormalizedRotation(new Quaternionf())
                        .mul(pose.getUnnormalizedRotation(new Quaternionf())));
    }

    /** The weapon as it is drawn at a moment, also between two moves, or null if in no move. */
    @Nullable
    Held weapon(double clock) {
        for (int i = played.size() - 1; i >= 0; i--) {
            Played one = played.get(i);
            if (one.start > clock) {
                continue;
            }
            Played before = i == 0 ? null : before(one, played.get(i - 1));
            return before == null
                    ? held(one, clock)
                    : held(before, clock).toward(held(one, clock), late(one, clock));
        }
        return null;
    }

    /** The same for what else of the body leaves light in a move, by that move alone. */
    Held limb(Played one, MoveScene.Limb limb, double clock) {
        List<GeoBone> chain = carriers(model, limb.bone());
        Vector3f spot =
                limb.point() == null
                        ? Limbs.pivot(chain.getLast())
                        : new Vector3f(limb.point()).mul(shape.pixels);
        return held(shape, chain, spot, one, clock);
    }

    /** Where a joint of the body is in a move. */
    Held joint(Played one, String bone, double clock) {
        List<GeoBone> chain = carriers(model, bone);
        return held(shape, chain, Limbs.pivot(chain.getLast()), one, clock);
    }

    /** How many turns the blade has made up to a moment. */
    float turned(double clock) {
        for (Played one : played.reversed()) {
            if (one.start <= clock) {
                return one.turned + one.scene.turned(clock - one.start);
            }
        }
        return played.getFirst().turned;
    }

    /** Which way the lower side of the weapon runs along the floor, in the model's directions. */
    Vector3f sweeps(Played one, double tick) {
        Matrix4f pose = new Matrix4f();
        for (GeoBone bone : carriers) {
            pose = one.clip.at(bone.getName(), tick).under(pose, bone);
        }
        Vector3f axis = pose.transformDirection(new Vector3f(1, 0, 0));
        Vector3f way = new Vector3f(-axis.z, 0, axis.x);
        return way.lengthSquared() < 0.01F ? new Vector3f(0, 0, 1) : way.normalize();
    }

    /** Whether a move still went on as another began. */
    @Nullable
    private static Played before(Played one, @Nullable Played last) {
        return last != null && one.start - last.end < FADES ? last : null;
    }

    /** The hips go first, the weapon last. */
    private static float late(Played one, double clock) {
        double share = one.takes <= 0 ? 1 : (clock - one.start) / one.takes;
        return smooth(share * 1.15 - 0.15);
    }

    // The body

    /** One way the whole body can stand: its bones, and where all of it is in the world. */
    private record Body(Map<GeoBone, Joint> joints, Vec3 at, float yaw, float height) {}

    /**
     * Puts the bones where the fight has them, over what GeckoLib has made of them.
     *
     * @param bones all of the model's
     */
    public static void pose(Boss boss, Model model, Collection<GeoBone> bones, float partialTick) {
        Shape shape = SHAPES.get(boss.kind().name());
        if (shape == null) {
            return;
        }
        BossMoves moves = ALL.computeIfAbsent(boss, any -> new BossMoves(shape));
        moves.pose(boss, model, List.copyOf(bones), partialTick);
    }

    private void pose(Boss boss, Model from, List<GeoBone> bones, float partialTick) {
        if (model == null || model.bone.apply(shape.weapon) != weaponBone()) {
            model = from;
            carriers = carriers(from, shape.weapon);
        }
        look(boss, partialTick);
        if (played.isEmpty() || carriers.isEmpty() || boss.isDeadOrDying()) {
            return;
        }
        double clock = clock(boss, partialTick);
        Played one = played.getLast();
        Frame frame = new Frame(boss, partialTick);
        if (one.isOver()) {
            double share = (clock - one.end) / FADES;
            if (share >= 1) {
                return;
            }
            Body stand = body(frame, bones);
            if (one.left == null) {
                one.left = feet(frame, body(one, bones, one.end));
            }
            float part = smooth(share);
            pass(
                    frame,
                    body(one, bones, clock),
                    stand,
                    part,
                    part,
                    one.left,
                    feet(frame, stand),
                    share);
        } else {
            Body made = body(one, bones, clock);
            double share = one.takes <= 0 ? 1 : (clock - one.start) / one.takes;
            if (share >= 1) {
                put(frame, made, made, 1);
            } else {
                Played last = before(one, played.size() < 2 ? null : played.get(played.size() - 2));
                Body old = last == null ? body(frame, bones) : body(last, bones, clock);
                if (one.entered == null) {
                    one.entered = feet(frame, last == null ? old : body(last, bones, one.start));
                }
                pass(
                        frame,
                        old,
                        made,
                        smooth(share),
                        late(one, clock),
                        one.entered,
                        feet(frame, body(one, bones, one.start + one.takes)),
                        share);
            }
        }
        // Or GeckoLib would take what is set here for part of the next frame's animation.
        bones.forEach(GeoBone::resetStateChanges);
    }

    private static List<GeoBone> carriers(Model from, String name) {
        List<GeoBone> chain = new ArrayList<>();
        for (GeoBone bone = from.bone.apply(name); bone != null; bone = bone.getParent()) {
            chain.addFirst(bone);
        }
        return chain;
    }

    private Vec3[] feet(Frame frame, Body body) {
        put(frame, body, body, 1);
        return feet(frame);
    }

    @Nullable
    private GeoBone weaponBone() {
        return carriers.isEmpty() ? null : carriers.getLast();
    }

    /** Where the game draws the boss: the model's own place. */
    private final class Frame {
        final Vec3 at;
        final float yaw;

        Frame(Boss boss, float partialTick) {
            at = boss.getPosition(partialTick);
            yaw = Mth.rotLerp(partialTick, boss.yBodyRotO, boss.yBodyRot);
        }

        /** From the model's pixels to the world, as seen from its place. */
        Matrix4f world() {
            return new Played.Stand(at, yaw).from(at, shape.units).scale(1 / shape.pixels);
        }

        Vector3f inside(Vec3 place) {
            Vec3 far = place.subtract(at);
            return world().invert()
                    .transformPosition(new Vector3f((float) far.x, (float) far.y, (float) far.z));
        }

        Vec3 outside(Vector3f place) {
            Vector3f far = world().transformPosition(new Vector3f(place));
            return at.add(far.x, far.y, far.z);
        }
    }

    private Body body(Played one, List<GeoBone> bones, double clock) {
        double tick = clock - one.start;
        Map<GeoBone, Joint> joints = new HashMap<>();
        for (GeoBone bone : bones) {
            joints.put(bone, one.clip.at(bone.getName(), tick));
        }
        Joint root = joints.get(carriers.getFirst());
        Vector3f stepped = one.stepped(tick);
        Vector3f way = one.stand.from(one.stand.at(), shape.units).transformPosition(stepped);
        float turn = 2 * (float) Math.atan2(root.turn.y, root.turn.w) * Mth.RAD_TO_DEG;
        return new Body(
                joints,
                one.stand.at().add(way.x, way.y, way.z),
                one.stand.yaw() - turn,
                root.place.y);
    }

    /** As GeckoLib has it. */
    private Body body(Frame frame, List<GeoBone> bones) {
        Map<GeoBone, Joint> joints = new HashMap<>();
        for (GeoBone bone : bones) {
            joints.put(bone, Joint.of(bone));
        }
        Joint root = joints.get(carriers.getFirst());
        float turn = 2 * (float) Math.atan2(root.turn.y, root.turn.w) * Mth.RAD_TO_DEG;
        return new Body(
                joints,
                frame.outside(new Vector3f(-root.place.x, 0, root.place.z)),
                frame.yaw - turn,
                root.place.y);
    }

    private void put(Frame frame, Body from, Body to, float part) {
        GeoBone root = carriers.getFirst();
        to.joints.forEach((bone, joint) -> {
            if (bone != root) {
                (part >= 1 ? joint : from.joints.get(bone).toward(joint, part)).put(bone);
            }
        });
        Vector3f at = frame.inside(from.at.lerp(to.at, part));
        root.updatePosition(-at.x, at.y + Mth.lerp(part, from.height, to.height), at.z);
        float yaw = from.yaw + Mth.wrapDegrees(to.yaw - from.yaw) * part;
        root.updateRotation(0, (frame.yaw - yaw) * Mth.DEG_TO_RAD, 0);
    }

    /** A thing in the model: where it is, in pixels, and how it is turned. */
    private record Stiff(Vector3f at, Quaternionf turn) {
        Stiff toward(Stiff to, float part) {
            return new Stiff(
                    new Vector3f(at).lerp(to.at, part), new Quaternionf(turn).slerp(to.turn, part));
        }

        /** The same as seen from another. */
        Stiff from(Stiff other) {
            Quaternionf back = new Quaternionf(other.turn).conjugate();
            return new Stiff(
                    back.transform(new Vector3f(at).sub(other.at)),
                    new Quaternionf(back).mul(turn));
        }

        Stiff on(Stiff other) {
            return new Stiff(
                    other.turn.transform(new Vector3f(at)).add(other.at),
                    new Quaternionf(other.turn).mul(turn));
        }
    }

    private static Vector3f middle(Shape shape, GeoBone weapon) {
        return new Vector3f(shape.middle).mul(shape.pixels).add(Limbs.pivot(weapon));
    }

    private Stiff weaponNow() {
        GeoBone weapon = carriers.getLast();
        return new Stiff(
                Limbs.carried(weapon).transformPosition(middle(shape, weapon)),
                Limbs.facing(weapon));
    }

    private void putWeapon(Stiff to) {
        GeoBone weapon = carriers.getLast();
        Limbs.face(weapon, to.turn);
        // Its place counts in its parent's own directions.
        Vector3f off = new Vector3f(to.at).sub(weaponNow().at);
        new Quaternionf(Limbs.facing(weapon.getParent())).conjugate().transform(off);
        weapon.updatePosition(
                weapon.getPosX() - off.x, weapon.getPosY() + off.y, weapon.getPosZ() + off.z);
    }

    private GeoBone bone(String name) {
        return model.bone.apply(name);
    }

    private static final String[] SIDES = {"right", "left"};

    private Vec3[] feet(Frame frame) {
        return new Vec3[] {
            frame.outside(Limbs.spot(bone("tip_right"))),
            frame.outside(Limbs.spot(bone("tip_left")))
        };
    }

    /**
     * Between two bodies.
     *
     * @param part how far she has got from one into the other, and {@code late} how far the weapon
     * @param stood where her feet stood at the beginning
     * @param ready where they will stand
     * @param share how much of the time is over
     */
    private void pass(
            Frame frame,
            Body from,
            Body to,
            float part,
            float late,
            Vec3[] stood,
            Vec3[] ready,
            double share) {
        put(frame, from, from, 1);
        Stiff[] old = holds();
        put(frame, to, to, 1);
        Stiff[] next = holds();
        put(frame, from, to, part);
        if (!isAloft(frame, stood) || !isAloft(frame, ready)) {
            step(frame, stood, ready, share, Mth.wrapDegrees(to.yaw - from.yaw));
        }
        Stiff weapon = old[2].toward(next[2], late);
        for (int i = 0; i < 2; i++) {
            // The hands slide along it, from where the one move has them to where the other does.
            Stiff hand = old[i].toward(next[i], part).on(weapon);
            float held = Math.min(holding(old[i]), holding(next[i]));
            if (held < 1) {
                // A hand that has let go swings with her arm and not with the weapon.
                GeoBone free = bone("hand_" + SIDES[i]);
                hand = new Stiff(Limbs.spot(free), Limbs.facing(free)).toward(hand, held);
            }
            Vector3f missing =
                    Limbs.reach(
                            bone("arm_" + SIDES[i]),
                            bone("forearm_" + SIDES[i]),
                            bone("hand_" + SIDES[i]),
                            hand.at);
            Limbs.face(bone("hand_" + SIDES[i]), hand.turn);
            if (i == 0) {
                // Where her arm ends, the weapon comes to the hand.
                weapon = new Stiff(new Vector3f(weapon.at).sub(missing), weapon.turn);
            }
        }
        putWeapon(weapon);
    }

    /** From 0 for a hand that is away from the weapon's shaft to 1 for one that holds it. */
    private float holding(Stiff hand) {
        float x = hand.at.x + shape.middle.x * shape.pixels;
        float z = hand.at.z + shape.middle.z * shape.pixels;
        return 1 - smooth((Math.hypot(x, z) / shape.pixels - HOLDS) / 3);
    }

    /** Both hands as seen from the weapon, and the weapon. */
    private Stiff[] holds() {
        Stiff weapon = weaponNow();
        Stiff[] holds = new Stiff[3];
        for (int i = 0; i < 2; i++) {
            GeoBone hand = bone("hand_" + SIDES[i]);
            holds[i] = new Stiff(Limbs.spot(hand), Limbs.facing(hand)).from(weapon);
        }
        holds[2] = weapon;
        return holds;
    }

    private static boolean isAloft(Frame frame, Vec3[] feet) {
        return Math.min(feet[0].y, feet[1].y) > frame.at.y + ALOFT;
    }

    /** One foot after the other, in twice as many steps if she turns far. */
    private void step(Frame frame, Vec3[] stood, Vec3[] ready, double share, float turn) {
        int pairs =
                Math.abs(turn) > 100
                                || Math.max(
                                                stood[0].distanceTo(ready[0]),
                                                stood[1].distanceTo(ready[1]))
                                        > 2.2
                        ? 2
                        : 1;
        boolean leftFirst = stood[1].distanceToSqr(ready[1]) > stood[0].distanceToSqr(ready[0]);
        Vector3f[] places = new Vector3f[2];
        float drop = 0;
        for (int i = 0; i < 2; i++) {
            boolean first = (i == 1) == leftFirst;
            double steps = share * pairs - (first ? 0 : 0.5);
            // How many of its steps it has done, and how far it is in this one.
            double done = Math.clamp(Math.floor(steps), 0, pairs);
            float now = steps < 0 || done >= pairs ? 0 : smooth((steps - done) * 2);
            Vec3 place = stood[i].lerp(ready[i], Math.min(1, (done + now) / pairs));
            float lift = STEP * Mth.sin(Mth.PI * now) * shape.pixels;
            places[i] = frame.inside(place).add(0, lift, 0);
            // A leg that can't reach would skate. She gives at the hips instead.
            GeoBone leg = bone("leg_" + SIDES[i]);
            Vector3f hip = Limbs.spot(leg);
            float length =
                    Limbs.pivot(leg).distance(Limbs.pivot(bone("shin_" + SIDES[i])))
                            + Limbs.pivot(bone("shin_" + SIDES[i]))
                                    .distance(Limbs.pivot(bone("tip_" + SIDES[i])));
            float aside = hip.distanceSquared(places[i].x, hip.y, places[i].z);
            float most = (float) Math.sqrt(Math.max(0, length * length * 0.995F - aside));
            drop = Math.max(drop, hip.y - places[i].y - most);
        }
        GeoBone hips = bone("hips");
        hips.setPosY(hips.getPosY() - drop);
        for (int i = 0; i < 2; i++) {
            Limbs.reach(
                    bone("leg_" + SIDES[i]),
                    bone("shin_" + SIDES[i]),
                    bone("tip_" + SIDES[i]),
                    places[i]);
        }
    }
}
