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
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Client doubles with private baked parts. Never put them in the level or pose a bystander. */
final class MobActors {
    private static final Map<String, MobActors> CAST = new LinkedHashMap<>();
    private static int clock;
    private final Mob mob;
    private final HumanoidModel<?> model;
    private final Clip clip;
    private final Vec3 origin;
    private final float yaw;
    private final int start;
    private final boolean thin;
    private final boolean trails;

    private MobActors(Minecraft game, String[] args) {
        thin =
                switch (args[2]) {
                    case "skeleton" -> true;
                    case "zombie" -> false;
                    default -> throw new IllegalArgumentException(args[2]);
                };
        mob =
                thin
                        ? new net.minecraft.world.entity.monster.Skeleton(
                                EntityType.SKELETON, game.level)
                        : new Zombie(game.level);
        model =
                thin
                        ? new SkeletonModel<>(
                                game.getEntityModels().bakeLayer(ModelLayers.SKELETON))
                        : new ZombieModel<>(game.getEntityModels().bakeLayer(ModelLayers.ZOMBIE));
        model.young = false;
        clip = MobDance.load(args[3]);
        origin =
                new Vec3(
                        Double.parseDouble(args[4]),
                        Double.parseDouble(args[5]),
                        Double.parseDouble(args[6]));
        yaw = (float) Math.toRadians(-Double.parseDouble(args[7]));
        start = clock - Integer.parseInt(args[8]);
        if (args[9].equals("dual")) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_SWORD));
        } else if (!args[9].equals("bare")) throw new IllegalArgumentException(args[9]);
        trails = args.length > 10 && args[10].equals("trails");
    }

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (context.consumers() == null) return;
            double now = clock + context.tickCounter().getGameTimeDeltaPartialTick(false);
            for (var actor : CAST.values()) {
                if (actor.mob.level() == context.world()) actor.draw(context, now - actor.start);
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
        else CAST.put(args[1], new MobActors(game, args));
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

    private void draw(WorldRenderContext context, double time) {
        double t = Math.clamp(time, 0, clip.ticks());
        Stance.Solved pose = Drawing.joints(clip, t, false);
        place(model.head, pose.neck(), pose.head(), Bend.NONE);
        model.hat.copyFrom(model.head);
        place(model.body, pose.neck(), pose.chest(), pose.waist());
        limb(model.rightArm, pose.main());
        limb(model.leftArm, pose.other());
        limb(model.rightLeg, pose.mainLeg());
        limb(model.leftLeg, pose.otherLeg());
        var game = Minecraft.getInstance();
        var dispatcher = game.getEntityRenderDispatcher();
        Vec3 feet = world(pose.hips());
        mob.setPos(feet.x, origin.y, feet.z);
        int light = dispatcher.getPackedLightCoords(mob, 1);
        var texture = dispatcher.getRenderer(mob).getTextureLocation(mob);
        PoseStack stack = context.matrixStack();
        stack.pushPose();
        Vec3 relative = origin.subtract(context.camera().getPosition());
        stack.translate(relative.x, relative.y + 1.5, relative.z);
        stack.mulPose(new Quaternionf().rotationY(yaw));
        stack.scale(1, -1, -1);
        model.renderToBuffer(
                stack,
                context.consumers().getBuffer(model.renderType(texture)),
                light,
                OverlayTexture.NO_OVERLAY);
        sword(context, pose.main(), -1, mob.getMainHandItem(), light);
        sword(context, pose.other(), 1, mob.getOffhandItem(), light);
        stack.popPose();
        if (trails && !mob.getMainHandItem().isEmpty() && time <= clip.ticks()) {
            trail(context, t, -1);
            trail(context, t, 1);
        }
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

    private Vec3 world(Vector3f pixel) {
        return origin.add(new Vec3(pixel.x / 16, 1.5 - pixel.y / 16, -pixel.z / 16).yRot(yaw));
    }

    private Vec3 tip(double t, int side) {
        var pose = Drawing.joints(clip, t, false);
        Limb arm = side < 0 ? pose.main() : pose.other();
        return world(grip(arm, side).add(arm.end().transform(new Vector3f(0, 0, -12))));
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
