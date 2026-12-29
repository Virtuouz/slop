package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.client.ClientSettings;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/** Moves the bones of one boss by its {@link Trail}. Only the picture: no hit knows of it. */
final class Trailing {
    /** From this far on, in blocks, it is less and less to be seen, and then not reckoned. */
    private static final double FADES = 96;

    private static final double GONE = 112;

    /** How long an animation takes to get everything back or let it go, in seconds. */
    private static final double HANDOVER = 0.3;

    private int stage = -1;
    private Trails trails;
    private Trail trail;
    // How much of it is shown, 0 to 1.
    private double share;
    private double lastTime;

    // Of the model that was drawn last; another one of the same look has other bones.
    @Nullable private Bones bones;
    // What each bone and those above it do, in this frame.
    private final Map<GeoBone, Matrix4f> carried = new IdentityHashMap<>();

    /**
     * What the bones of a model are to a trail.
     *
     * @param ways for each link from its joint to the next, in the model
     * @param first whether a link begins a chain
     */
    private record Bones(
            List<GeoBone> links,
            List<Vector3f> ways,
            List<Boolean> first,
            List<GeoBone> loose,
            List<GeoBone> body) {
        GeoBone any() {
            return links.isEmpty() ? loose.getFirst() : links.getFirst();
        }
    }

    /**
     * Bends the pose that the bones have now.
     *
     * @param all what trails of this model, in any stage
     * @param animation the one that the body plays
     */
    void apply(
            Trails all,
            BossModel model,
            Entity entity,
            int stage,
            String animation,
            float drawScale,
            float partialTick) {
        Vec3 at = entity.getPosition(partialTick);
        double away =
                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        if (away >= GONE || !ClientSettings.get().trailing()) {
            this.stage = -1;
            bones = null;
            return;
        }
        if (!begin(all.at(stage), stage, name -> model.getBone(name).orElse(null))) {
            return;
        }
        // The game's own time, so that it stands still with the game.
        double time = (entity.tickCount + partialTick) / 20.0;
        double step = Math.clamp(time - lastTime, 0, HANDOVER) / HANDOVER;
        share = Math.clamp(share + (trails.isStill(animation) ? -step : step), 0, 1);
        lastTime = time;

        float yaw =
                entity instanceof LivingEntity living
                        ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                        : entity.getViewYRot(partialTick);
        float size = drawScale / 16;
        if (entity instanceof LivingEntity living) {
            size *= living.getScale();
        }
        Matrix4f world = new Matrix4f().rotateY((180 - yaw) * Mth.DEG_TO_RAD).scale(size);
        double near = Math.clamp((GONE - away) / (GONE - FADES), 0, 1);
        bend(world, at, entity.onGround(), time, share * near);
    }

    /** Whether there is anything to bend at this stage in this model. */
    boolean begin(Trails trails, int stage, Function<String, GeoBone> model) {
        if (stage != this.stage) {
            this.stage = stage;
            this.trails = trails;
            trail = new Trail(trails);
            share = 1;
            bones = null;
        }
        if (trails.isEmpty()) {
            return false;
        }
        if (bones == null || model.apply(bones.any().getName()) != bones.any()) {
            bones = bones(model);
        }
        return bones != null;
    }

    /**
     * Bends the pose for one frame.
     *
     * @param world turns and sizes the model as it is drawn
     * @param shown how much of it, 0 to 1
     */
    void bend(Matrix4f world, Vec3 at, boolean onGround, double time, double shown) {
        carried.clear();
        Trail.Off[] off = trail.show(time, pose(world, at, onGround));
        if (shown > 0) {
            put(off, world, shown);
        }
    }

    /** The bones of this model, or null if it isn't the one the file was made for. */
    @Nullable
    private Bones bones(Function<String, GeoBone> model) {
        Bones found =
                new Bones(
                        new ArrayList<>(),
                        new ArrayList<>(),
                        new ArrayList<>(),
                        new ArrayList<>(),
                        new ArrayList<>());
        for (Trails.Chains kind : trails.chains()) {
            for (List<String> chain : kind.bones()) {
                GeoBone before = null;
                for (String name : chain) {
                    GeoBone bone = model.apply(name);
                    if (bone == null || before != null && bone.getParent() != before) {
                        return null;
                    }
                    if (before != null) {
                        found.ways.add(pivot(bone).sub(pivot(before)));
                    }
                    found.first.add(before == null);
                    found.links.add(bone);
                    before = bone;
                }
                found.ways.add(
                        kind.tip() > 0 || chain.size() < 2
                                ? new Vector3f(0, (float) -Math.max(kind.tip(), 1), 0)
                                : found.ways.getLast());
            }
        }
        for (Trails.Floating kind : trails.floating()) {
            for (String name : kind.bones()) {
                found.loose.add(model.apply(name));
            }
        }
        for (Trails.Limb limb : trails.body()) {
            found.body.add(model.apply(limb.from()));
            found.body.add(model.apply(limb.to()));
        }
        return found.loose.contains(null) || found.body.contains(null) ? null : found;
    }

    private Trail.Pose pose(Matrix4f world, Vec3 at, boolean onGround) {
        int links = bones.links.size();
        Vector3d[] joints = new Vector3d[links + bones.loose.size()];
        Vector3d[] ways = new Vector3d[links];
        Quaterniond[] turns = new Quaterniond[bones.loose.size()];
        for (int i = 0; i < joints.length; i++) {
            GeoBone bone = i < links ? bones.links.get(i) : bones.loose.get(i - links);
            Matrix4f moved = carried(bone, world);
            joints[i] = joint(bone, world, at);
            if (i < links) {
                ways[i] = new Vector3d(moved.transformDirection(bones.ways.get(i), new Vector3f()));
            } else {
                turns[i - links] = turn(moved);
            }
        }
        Vector3d[][] body = new Vector3d[bones.body.size() / 2][];
        for (int i = 0; i < body.length; i++) {
            body[i] =
                    new Vector3d[] {
                        joint(bones.body.get(2 * i), world, at),
                        joint(bones.body.get(2 * i + 1), world, at)
                    };
        }
        return new Trail.Pose(
                joints, ways, turns, body, onGround ? at.y : Double.NEGATIVE_INFINITY);
    }

    /** What a bone and those above it do, in the world. */
    private Matrix4f carried(GeoBone bone, Matrix4f world) {
        Matrix4f known = carried.get(bone);
        if (known == null) {
            known = Aim.move(new Matrix4f(above(bone, world)), bone);
            carried.put(bone, known);
        }
        return known;
    }

    private Matrix4f above(GeoBone bone, Matrix4f world) {
        return bone.getParent() == null ? world : carried(bone.getParent(), world);
    }

    private Vector3d joint(GeoBone bone, Matrix4f world, Vec3 at) {
        Vector3f moved = carried(bone, world).transformPosition(pivot(bone));
        return new Vector3d(moved).add(at.x, at.y, at.z);
    }

    private static Vector3f pivot(GeoBone bone) {
        return new Vector3f(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ());
    }

    private static Quaterniond turn(Matrix4f carried) {
        return new Quaterniond(carried.getUnnormalizedRotation(new Quaternionf())).normalize();
    }

    private void put(Trail.Off[] off, Matrix4f world, double share) {
        int links = bones.links.size();
        Matrix4f before = new Matrix4f();
        for (int i = 0; i < off.length; i++) {
            GeoBone bone = i < links ? bones.links.get(i) : bones.loose.get(i - links);
            boolean carriedAlong = i < links && !bones.first.get(i);
            Matrix4f parent = carriedAlong ? before : above(bone, world);
            Quaterniond above = turn(parent);
            Quaterniond own =
                    above.conjugate(new Quaterniond())
                            .mul(new Quaterniond().slerp(off[i].turn(), share))
                            .mul(above)
                            .mul(SmoothJoins.turn(bone));
            Vector3d angles = SmoothJoins.angles(own);
            bone.updateRotation((float) angles.x, (float) angles.y, (float) angles.z);
            if (i >= links) {
                Vector3f way = off[i].way().mul(share, new Vector3d()).get(new Vector3f());
                parent.invert(new Matrix4f()).transformDirection(way);
                bone.updatePosition(
                        bone.getPosX() - way.x, bone.getPosY() + way.y, bone.getPosZ() + way.z);
            } else {
                before = Aim.move(new Matrix4f(parent), bone);
            }
            // Or GeckoLib would take it for part of the next frame's animation.
            bone.resetStateChanges();
        }
    }
}
