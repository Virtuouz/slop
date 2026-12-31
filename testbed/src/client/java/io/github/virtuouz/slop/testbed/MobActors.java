package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.core.client.look.Facets;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PiglinModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Client doubles with private baked parts. Never put them in the level or pose a bystander. */
final class MobActors {
    private static final Map<String, Fighter> CAST = new LinkedHashMap<>();
    private static int clock;
    private final Mob mob;
    private final HumanoidModel<?> model;
    private final boolean thin;
    private final SocketKit kit;
    private final HumanoidArmorModel<?> armor;

    MobActors(Minecraft game, MobCast.Role role) {
        thin = role.body().equals("skeleton");
        kit = role.kit();
        var layers = game.getEntityModels();
        armor =
                role.iron()
                        ? new HumanoidArmorModel<>(layers.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR))
                        : null;
        switch (role.body()) {
            case "skeleton" -> {
                mob =
                        new net.minecraft.world.entity.monster.Skeleton(
                                EntityType.SKELETON, game.level);
                model = new SkeletonModel<>(layers.bakeLayer(ModelLayers.SKELETON));
            }
            case "zombie" -> {
                mob = new Zombie(game.level);
                model = new ZombieModel<>(layers.bakeLayer(ModelLayers.ZOMBIE));
            }
            case "brute" -> {
                mob = new PiglinBrute(EntityType.PIGLIN_BRUTE, game.level);
                model = new PiglinModel<>(layers.bakeLayer(ModelLayers.PIGLIN_BRUTE));
            }
            default -> throw new IllegalArgumentException(role.body());
        }
        model.young = false;
    }

    private record Fighter(
            MobActors actor, Clip clip, Vec3 origin, float yaw, int start, boolean trails) {
        private static Fighter parse(Minecraft game, String[] args) {
            var actor = new MobActors(game, new MobCast.Role(args[2], null, false));
            var mob = actor.mob;
            var clip = MobDance.load(args[3]);
            var origin =
                    new Vec3(
                            Double.parseDouble(args[4]),
                            Double.parseDouble(args[5]),
                            Double.parseDouble(args[6]));
            float yaw = (float) Math.toRadians(-Double.parseDouble(args[7]));
            int start = clock - Integer.parseInt(args[8]);
            if (args[9].equals("dual")) {
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_SWORD));
            } else if (!args[9].equals("bare")) throw new IllegalArgumentException(args[9]);
            boolean trails = args.length > 10 && args[10].equals("trails");
            return new Fighter(actor, clip, origin, yaw, start, trails);
        }

        private void draw(WorldRenderContext context, double time) {
            double t = Math.clamp(time, 0, clip.ticks());
            actor.show(context, Drawing.joints(clip, t, false), origin, yaw, 0, -1);
            if (trails && !actor.mob.getMainHandItem().isEmpty() && time <= clip.ticks()) {
                trail(context, t, -1);
                trail(context, t, 1);
            }
        }

        private Vec3 world(Vector3f pixel) {
            return origin.add(new Vec3(pixel.x / 16, 1.5 - pixel.y / 16, -pixel.z / 16).yRot(yaw));
        }

        private Vec3 tip(double t, int side) {
            var pose = Drawing.joints(clip, t, false);
            Limb arm = side < 0 ? pose.main() : pose.other();
            return world(actor.grip(arm, side).add(arm.end().transform(new Vector3f(0, 0, -12))));
        }

        /** Resample history so a seek or a repeated frame gives the same streak. */
        private void trail(WorldRenderContext context, double t, int side) {
            var facets = new Facets(context);
            Vec3 last = tip(t, side);
            for (int i = 1; i <= 8 && t >= i * .125; i++) {
                Vec3 next = tip(t - i * .125, side);
                if (next.distanceTo(last) < .055) break;
                facets.shaft(
                        last,
                        next,
                        .004 * (9 - i),
                        .004 * (8 - i),
                        Facets.shade(0xdaf5ff, 1 - i * .08));
                last = next;
            }
        }
    }

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (context.consumers() == null) return;
            double now = clock + context.tickCounter().getGameTimeDeltaPartialTick(false);
            for (var fighter : CAST.values()) {
                if (fighter.actor.mob.level() == context.world())
                    fighter.draw(context, now - fighter.start);
            }
        });
    }

    static void tick() {
        clock++;
    }

    static boolean run(Minecraft game, String line) {
        if (!line.startsWith("fighter ")) return false;
        String[] args = line.split(" +");
        if (args[2].equals("remove")) CAST.remove(args[1]);
        else CAST.put(args[1], Fighter.parse(game, args));
        return true;
    }

    private static void place(ModelPart part, Vector3f at, Quaternionf turn, Bend bend) {
        var angles = Limb.angles(turn);
        part.setPos(at.x, at.y, at.z);
        part.setRotation(angles.x, angles.y, angles.z);
        Bending.set(part, bend);
    }

    private void limb(ModelPart part, Limb limb) {
        Bend bend = limb.bend();
        if (thin && bend.wrist() != null) bend = limb.wrist(bend.wrist(), 0).bend();
        place(part, limb.at(), limb.turn(), bend);
    }

    void show(
            WorldRenderContext context,
            Stance.Solved pose,
            Vec3 origin,
            float yaw,
            double fall,
            int release) {
        place(model.head, pose.neck(), pose.head(), Bend.NONE);
        model.hat.copyFrom(model.head);
        place(model.body, pose.neck(), pose.chest(), pose.waist());
        limb(model.rightArm, pose.main());
        limb(model.leftArm, pose.other());
        limb(model.rightLeg, pose.mainLeg());
        limb(model.leftLeg, pose.otherLeg());
        var game = Minecraft.getInstance();
        var dispatcher = game.getEntityRenderDispatcher();
        Vec3 feet = origin.add(new Vec3(pose.hips().x / 16, 0, -pose.hips().z / 16).yRot(yaw));
        mob.setPos(feet.x, origin.y, feet.z);
        int light = dispatcher.getPackedLightCoords(mob, 1);
        var texture = dispatcher.getRenderer(mob).getTextureLocation(mob);
        PoseStack stack = context.matrixStack();
        stack.pushPose();
        Vec3 relative = origin.subtract(context.camera().getPosition());
        stack.translate(relative.x, relative.y + 1.5, relative.z);
        stack.mulPose(new Quaternionf().rotationY(yaw));
        if (fall > 0) {
            double u = Math.min(1, fall * 1.6);
            double turn = u * u * (3 - 2 * u);
            double pivot = pose.hips().y / 16;
            stack.translate(0, -pivot - (1.5 - pivot - .25) * turn, 0);
            stack.mulPose(new Quaternionf().rotationZ((float) (turn * Math.PI * .5)));
            stack.translate(0, pivot, 0);
        }
        stack.scale(1, -1, -1);
        if (model instanceof PiglinModel<?> pig) {
            pig.jacket.copyFrom(model.body);
            pig.leftSleeve.copyFrom(model.leftArm);
            pig.rightSleeve.copyFrom(model.rightArm);
            pig.leftPants.copyFrom(model.leftLeg);
            pig.rightPants.copyFrom(model.rightLeg);
        }
        model.renderToBuffer(
                stack,
                context.consumers().getBuffer(model.renderType(texture)),
                light,
                OverlayTexture.NO_OVERLAY);
        if (armor != null) {
            armor.young = false;
            armor.head.copyFrom(model.head);
            armor.body.copyFrom(model.body);
            armor.hat.visible = false;
            limb(armor.rightArm, pose.main());
            limb(armor.leftArm, pose.other());
            armor.leftLeg.visible = false;
            armor.rightLeg.visible = false;
            armor.renderToBuffer(
                    stack,
                    context.consumers()
                            .getBuffer(
                                    armor.renderType(
                                            ResourceLocation.withDefaultNamespace(
                                                    "textures/models/armor/iron_layer_1.png"))),
                    light,
                    OverlayTexture.NO_OVERLAY);
        }
        if (kit == null) {
            sword(context, pose.main(), -1, mob.getMainHandItem(), light);
            sword(context, pose.other(), 1, mob.getOffhandItem(), light);
        } else {
            for (var mount : kit.mounts().entrySet()) {
                var part = mount.getKey();
                if (part == SocketKit.Part.ARROW && release >= 5) continue;
                int side = mount.getValue() == SocketKit.Socket.RIGHT ? -1 : 1;
                Limb arm = side < 0 ? pose.main() : pose.other();
                var fist = grip(arm, side).div(16);
                var turn = arm.end();
                if (part == SocketKit.Part.ARROW) {
                    // Pass through the bow grip. After release leave the retreating hand.
                    var bow = grip(pose.other(), 1).div(16);
                    if (release >= 0) {
                        fist = bow.add(0, 0, .6f - release * .8f);
                        turn = new Quaternionf();
                    } else {
                        turn =
                                new Quaternionf()
                                        .rotationTo(
                                                new Vector3f(0, 0, -1), bow.sub(fist).normalize());
                    }
                }
                stack.pushPose();
                stack.translate(fist.x, fist.y, fist.z);
                stack.mulPose(turn);
                switch (part) {
                    case RIM, BOW -> {}
                    case BRACER -> stack.translate(0, -.18, 0);
                    default -> stack.mulPose(new Quaternionf().rotationX((float) Math.PI / 2));
                }
                SocketModels.draw(part, stack, context.consumers(), light);
                stack.popPose();
            }
        }
        stack.popPose();
    }

    private Vector3f grip(Limb arm, int side) {
        return Skeleton.fist(thin ? arm.wrist(arm.bend().wrist(), 0) : arm, thin ? 0 : side);
    }

    private void sword(WorldRenderContext context, Limb arm, int side, ItemStack item, int light) {
        if (item.isEmpty()) return;
        var stack = context.matrixStack();
        stack.pushPose();
        var fist = grip(arm, side).div(16);
        stack.translate(fist.x, fist.y, fist.z);
        stack.mulPose(arm.end());
        // Put the diagonal of the flat item along the local forward axis.
        stack.translate(0, 0, -.32);
        stack.mulPose(
                new Quaternionf().rotationY((float) Math.PI / 2).rotateZ((float) -Math.PI / 4));
        stack.scale(.72f, .72f, .72f);
        Minecraft.getInstance()
                .getItemRenderer()
                .renderStatic(
                        item,
                        ItemDisplayContext.NONE,
                        light,
                        OverlayTexture.NO_OVERLAY,
                        stack,
                        context.consumers(),
                        mob.level(),
                        0);
        stack.popPose();
    }
}
