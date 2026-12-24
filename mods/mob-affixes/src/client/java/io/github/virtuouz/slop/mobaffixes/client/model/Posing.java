package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.body.BodyPose;
import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * The head, the warnings and the parts that come and go. All mobs of a look share its bones, so
 * each of these is set for every mob every time.
 */
final class Posing {
    private static final float MOST_TURN = 45;
    private static final float TURN_PER_TICK = 0.15F;
    // The centipede's segments that lie on the ground.
    private static final int FIRST_SEGMENT = 4;
    private static final int SEGMENTS = 8;

    /** Where a tracking head is, and how far it has left the normal pose. */
    private static final class Gaze {
        private float yaw;
        private float pitch;
        private float weight;
        private float time;
    }

    private final LookSpec look;
    private final Set<String> hiddenUnlessShown = new HashSet<>();
    private final Set<String> managed = new HashSet<>();
    private final Map<Entity, Gaze> gazes = new WeakHashMap<>();
    // Filled again for each mob, so that no new sets are made every frame.
    private final Set<String> shown = new HashSet<>();
    private final Set<String> hidden = new HashSet<>();

    Posing(LookSpec look) {
        this.look = look;
        look.warnings().values().forEach(stages -> stages.forEach(hiddenUnlessShown::addAll));
        look.parts().values().forEach(part -> hiddenUnlessShown.addAll(part.show()));
        managed.addAll(hiddenUnlessShown);
        look.parts().values().forEach(part -> managed.addAll(part.hide()));
    }

    void apply(
            Function<String, GeoBone> bones, Entity entity, AnimationState<BossAnimations> state) {
        head(bones, entity, state);
        body(bones, entity, state.getPartialTick());
        if (!managed.isEmpty()) {
            parts(bones, entity, state.getPartialTick());
        }
    }

    /**
     * Lays the trailing segments of a long body, {@code seg_4} on, along the way the server says it
     * went, and lowers {@code lift}. No animation may move these. Models without them are left as
     * they are.
     */
    private void body(Function<String, GeoBone> bones, Entity entity, float partialTick) {
        BodyPose body = VisibleBosses.body(entity);
        GeoBone lift = bones.apply("lift");
        // Model units are pixels of a mob at the size the model is drawn at.
        float pixels =
                entity instanceof LivingEntity living ? 16 * look.size() / living.getScale() : 16;
        if (lift != null) {
            lift.setPosY(body == null ? 0 : -body.drop() * pixels);
        }
        List<Vec3> path = body == null ? List.of() : body.path();
        float turned =
                entity instanceof LivingEntity living
                        ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                        : 0;
        for (int i = 0; i < SEGMENTS; i++) {
            GeoBone bone = bones.apply("seg_" + (FIRST_SEGMENT + i));
            if (bone == null) {
                return;
            }
            if (i + 1 >= path.size()) {
                bone.setPosX(0);
                bone.setPosY(0);
                bone.setPosZ(0);
                continue;
            }
            // Into the model's space, which turns with the body and faces -z.
            Vec3 joint = path.get(i).yRot(turned * Mth.DEG_TO_RAD).scale(pixels);
            Vec3 back = path.get(i + 1).yRot(turned * Mth.DEG_TO_RAD).scale(pixels);
            // GeckoLib mirrors x, both of positions and of pivots.
            bone.setPosX((float) (joint.x - bone.getPivotX()));
            bone.setPosY((float) joint.y);
            bone.setPosZ((float) (-joint.z - bone.getPivotZ()));
            Vec3 way = joint.subtract(back);
            bone.setRotY((float) Mth.atan2(-way.x, way.z));
            bone.setRotX((float) Mth.atan2(way.y, way.horizontalDistance()));
        }
    }

    private void parts(Function<String, GeoBone> bones, Entity entity, float partialTick) {
        shown.clear();
        hidden.clear();
        for (Map.Entry<String, LookSpec.Part> part : look.parts().entrySet()) {
            if (MobStates.is(entity, part.getKey())) {
                shown.addAll(part.getValue().show());
                hidden.addAll(part.getValue().hide());
            }
        }
        warn(entity, partialTick);
        for (String name : managed) {
            GeoBone bone = bones.apply(name);
            if (bone != null) {
                bone.setHidden(
                        hidden.contains(name)
                                || hiddenUnlessShown.contains(name) && !shown.contains(name));
            }
        }
    }

    /** Adds the stages that the wind-up, or a creeper's fuse, has reached. */
    private void warn(Entity entity, float partialTick) {
        BossPoses.Pose pose = VisibleBosses.pose(entity);
        String move = pose == null ? "" : pose.move();
        @Nullable List<List<String>> stages = null;
        float progress = 0;
        if (!move.isEmpty()) {
            stages = look.warnings().getOrDefault(move, look.warnings().get("default"));
            progress = VisibleBosses.windUp(entity, partialTick);
        } else if (entity instanceof Creeper creeper && creeper.getSwelling(partialTick) > 0) {
            stages = look.warnings().get("fuse");
            progress = Math.min(1, creeper.getSwelling(partialTick));
        }
        if (stages != null) {
            for (int i = 0; i < stages.size() && progress >= (float) i / stages.size(); i++) {
                shown.addAll(stages.get(i));
            }
        }
    }

    /** Turns the head to where the mob looks, or to whoever is near while it has nothing to do. */
    private void head(
            Function<String, GeoBone> bones, Entity entity, AnimationState<BossAnimations> state) {
        // A body that lies, such as in its grave, watches nobody.
        if (entity.hasPose(Pose.SLEEPING)) {
            turn(bones.apply("look"), 0, 0);
            return;
        }
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (data == null) {
            return;
        }
        float yaw = Mth.clamp(data.netHeadYaw(), -MOST_TURN, MOST_TURN);
        float pitch = data.headPitch() * 0.6F;
        LookSpec.Tracking tracking = look.tracking();
        // No animation may use this bone, or the tracked one.
        GeoBone head = bones.apply("look");
        if (tracking == null || !tracking.bone().equals("look")) {
            turn(head, yaw, pitch);
        }
        if (tracking == null) {
            return;
        }
        boolean own = tracking.bone().equals("look");
        Gaze gaze = gazes.computeIfAbsent(entity, e -> new Gaze());
        float time = entity.tickCount + state.getPartialTick();
        float step = 1 - (float) Math.pow(1 - TURN_PER_TICK, Math.clamp(time - gaze.time, 0, 10));
        gaze.time = time;
        // On a wall the look is tipped over, where a turn to the side would cock the face.
        boolean free = idle(entity, state) && !MobStates.is(entity, "climbing");
        Player watched = free ? nearest(entity, tracking.range()) : null;
        float targetYaw = 0;
        float targetPitch = 0;
        if (watched != null && entity instanceof LivingEntity living) {
            double x = watched.getX() - entity.getX();
            double y = watched.getEyeY() - entity.getEyeY();
            double z = watched.getZ() - entity.getZ();
            float towards = (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90;
            float body = Mth.rotLerp(state.getPartialTick(), living.yBodyRotO, living.yBodyRot);
            targetYaw =
                    Mth.clamp(-Mth.wrapDegrees(towards - body), -tracking.yaw(), tracking.yaw());
            targetPitch =
                    Mth.clamp(
                            (float) (Mth.atan2(y, Math.sqrt(x * x + z * z)) * Mth.RAD_TO_DEG),
                            -tracking.pitch(),
                            tracking.pitch());
        }
        gaze.yaw += (targetYaw - gaze.yaw) * step;
        gaze.pitch += (targetPitch - gaze.pitch) * step;
        gaze.weight += ((watched == null ? 0 : 1) - gaze.weight) * step;
        // Another bone than the head's starts from its own pose, without the vanilla turn.
        turn(
                bones.apply(tracking.bone()),
                Mth.lerp(gaze.weight, own ? yaw : 0, gaze.yaw),
                Mth.lerp(gaze.weight, own ? pitch : 0, gaze.pitch));
    }

    private static boolean idle(Entity entity, AnimationState<BossAnimations> state) {
        BossPoses.Pose pose = VisibleBosses.pose(entity);
        return !state.isMoving()
                && (pose == null || pose.move().isEmpty())
                && entity instanceof LivingEntity living
                && !living.swinging
                && !living.isDeadOrDying();
    }

    @Nullable
    private static Player nearest(Entity entity, float range) {
        return entity.level()
                .getNearestPlayer(
                        entity.getX(),
                        entity.getY(),
                        entity.getZ(),
                        range,
                        player -> !player.isSpectator() && !player.isInvisible());
    }

    private static void turn(@Nullable GeoBone bone, float yaw, float pitch) {
        if (bone != null) {
            bone.setRotX(bone.getInitialSnapshot().getRotX() + pitch * Mth.DEG_TO_RAD);
            bone.setRotY(bone.getInitialSnapshot().getRotY() + yaw * Mth.DEG_TO_RAD);
        }
    }
}
