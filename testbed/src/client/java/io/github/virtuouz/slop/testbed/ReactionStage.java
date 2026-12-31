package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Client doubles facing +Z. Move the entities too, so their shadows follow the flight. */
public final class ReactionStage {
    private static final Map<LivingEntity, ReactionStage> actors = new IdentityHashMap<>();
    private final Vec3 mark;
    private ActorReaction motion = new ActorReaction();
    private static int clock;

    private final Map<ModelPart, Bend> saved = new IdentityHashMap<>();

    public static void restore(LivingEntity actor) {
        var stage = actors.get(actor);
        if (stage == null) return;
        stage.saved.forEach(Bending::set);
        stage.saved.clear();
    }

    private void save(ModelPart... parts) {
        for (var part : parts) saved.put(part, Bending.of(part));
    }

    private ReactionStage(LivingEntity actor) {
        mark = actor.position();
    }

    static void command(Minecraft game, int player, String line, int tick) {
        String[] args = line.split(" ");
        if (args[1].equals("pair")) {
            var zombie = new Zombie(game.level);
            zombie.setId(-30000);
            zombie.absMoveTo(Double.parseDouble(args[2]), -60, Double.parseDouble(args[3]), 0, 0);
            zombie.setYHeadRot(0);
            zombie.setYBodyRot(0);
            zombie.setNoAi(true);
            game.level.addEntity(zombie);
            var other = (LivingEntity) game.level.getEntity(player);
            actors.put(other, new ReactionStage(other));
            actors.put(zombie, new ReactionStage(zombie));
        } else if (args[1].equals("reset")) {
            actors.values().forEach(a -> a.motion = new ActorReaction());
        } else {
            actors.forEach((entity, a) -> {
                a.motion.hit(
                        tick,
                        Double.parseDouble(args[1]),
                        Double.parseDouble(args[2]),
                        Double.parseDouble(args[3]),
                        Double.parseDouble(args[4]),
                        line.endsWith(" fatal"));
                entity.hurtTime = 8;
            });
        }
    }

    static void tick(int tick) {
        clock = tick;
        actors.forEach((entity, a) -> {
            entity.setPos(a.mark.add(a.motion.sample(tick).offset()));
            entity.setOldPosAndRot();
            entity.setPos(a.mark.add(a.motion.sample(tick + 1).offset()));
        });
    }

    private static float rad(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    public static void draw(
            LivingEntity actor, EntityModel<?> model, PoseStack stack, float partial) {
        var stage = actors.get(actor);
        if (stage == null || !(model instanceof HumanoidModel<?> body)) return;
        stage.save(body.rightArm, body.leftArm, body.rightLeg, body.leftLeg);
        if (body instanceof PlayerModel<?> skin)
            stage.save(skin.rightSleeve, skin.leftSleeve, skin.rightPants, skin.leftPants);
        double[] p = stage.motion.sample(clock + partial).pose();
        var chest = new Quaternionf().rotationZYX(rad(p[4]), rad(p[5]), rad(p[3]));
        stack.translate(0, .75 + p[2], 0);
        stack.mulPose(chest);
        stack.translate(0, -.75, 0);
        body.head.setRotation(rad(p[6]), rad(-p[5] * .45), 0);
        body.hat.copyFrom(body.head);
        arm(body.rightArm, p, 7, 1);
        arm(body.leftArm, p, 10, -1);
        leg(body.rightLeg, p, 13, chest, 1);
        leg(body.leftLeg, p, 15, chest, -1);
        if (body instanceof PlayerModel<?> skin) {
            skin.rightSleeve.copyFrom(body.rightArm);
            skin.leftSleeve.copyFrom(body.leftArm);
            skin.rightPants.copyFrom(body.rightLeg);
            skin.leftPants.copyFrom(body.leftLeg);
        }
    }

    private static void arm(ModelPart part, double[] p, int index, int side) {
        part.setRotation(rad(p[index]), 0, rad(side * p[index + 1]));
        Bending.set(part, new Bend(rad(p[index + 2]), 6, 0));
    }

    private static void leg(ModelPart part, double[] p, int index, Quaternionf chest, int side) {
        var local =
                new Quaternionf(chest)
                        .conjugate()
                        .rotateY(rad(side * Math.max(0, -p[index] - 40) * .20))
                        .rotateZ(rad(side * p[index + 1] * .16))
                        .rotateX(rad(p[index]));
        var angles = local.getEulerAnglesZYX(new Vector3f());
        part.setRotation(angles.x, angles.y, angles.z);
        Bending.set(part, new Bend(rad(p[index + 1]), 6, 0));
    }
}
