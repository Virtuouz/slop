package io.github.virtuouz.slop.combat.client.pose;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.SupportBake;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.BladeGround;
import io.github.virtuouz.slop.combat.impl.pose.Channel;
import io.github.virtuouz.slop.combat.impl.pose.Frame;
import io.github.virtuouz.slop.combat.impl.pose.Gait;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.RollPose;
import io.github.virtuouz.slop.combat.impl.pose.RollPose.Part;
import io.github.virtuouz.slop.combat.impl.pose.Shaft;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The body as others see it, and oneself from outside. The hitbox stays as it is. */
public final class ThirdPerson {
    // A hand is this far from its shoulder, in the model's pixels.
    private static final float ARM = 10;

    // The synced support index only carries gameplay fields. Use the matching client bake.
    private record Bake(Clip clip, Optional<Support> support) {}

    private static final HashMap<ResourceLocation, Bake> BAKES = new HashMap<>();

    public static boolean bigMove(Run run) {
        if (run.plan().profile().version() != 2) return false;
        Clip clip = Clips.get(run.part().clip());
        Support support = clip == null ? null : support(run, clip);
        return support != null && support.art().cosmetic().containsKey("big");
    }

    @Nullable
    static Support support(Run run, Clip clip) {
        return support(run, clip, run.plan().profile());
    }

    @Nullable
    static Support support(Run run, Clip clip, Profile profile) {
        var id = profile.rules().orElseThrow().nodes().get(run.node()).motion().support();
        Bake cached = BAKES.get(id);
        if (cached == null || cached.clip() != clip) {
            var file = id.withPath(path -> "slop_combat/support/" + path + ".json");
            try (var reader =
                    net.minecraft.client.Minecraft.getInstance()
                            .getResourceManager()
                            .openAsReader(file)) {
                Support support =
                        Support.CODEC
                                .parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))
                                .getOrThrow();
                SupportBake.validate(support, clip, run.plan().paths().get(run.node()));
                cached = new Bake(clip, Optional.of(support));
            } catch (IOException | RuntimeException bad) {
                SlopCombat.LOGGER.warn("Cannot draw support {} for {}", file, run.plan().id(), bad);
                cached = new Bake(clip, Optional.empty());
            }
            BAKES.put(id, cached);
        }
        return cached.support().orElse(null);
    }

    // The middle of the fist, from where the game puts an item.
    static final Vector3f FIST = new Vector3f(0, -0.125F, 0.0625F);

    private static boolean handOnly;
    // The same aim and lengths for the samples between pictures.
    private static float aimYaw, aimPitch, mainLength, otherLength;
    // The body drawn last, and its skeleton: the items in its hands are drawn right after it.
    @Nullable private static LivingEntity drawn;
    @Nullable private static Skeleton skeleton;
    // Where that body's chest went from where the game's own pose has it, or null.
    @Nullable private static Matrix4f chest;
    // How far a cape swings out from that chest, beyond what the game does.
    private static float swingOut;
    // What the body drawn last tumbles around, before the model is turned upside down.
    private static final Vector3f axis = new Vector3f(1, 0, 0);
    // Models whose parts were moved in ways that vanilla never moves back.
    private static final Set<PlayerModel<?>> MOVED = Collections.newSetFromMap(new WeakHashMap<>());

    private ThirdPerson() {}

    /** Vanilla draws the own bare arm with the same model, which the pose must leave alone. */
    public static void handOnly(boolean drawing) {
        handOnly = drawing;
    }

    /** After the model has taken vanilla's pose. */
    public static void pose(PlayerModel<?> model, LivingEntity entity, float partialTick) {
        if (MOVED.remove(model)) {
            model.head.x = 0;
            model.head.z = 0;
            model.head.zRot = 0;
            model.body.x = 0;
            model.body.z = 0;
            model.body.zRot = 0;
            model.rightLeg.x = -1.9F;
            model.leftLeg.x = 1.9F;
        }
        for (ModelPart part : limbs(model)) {
            Bending.set(part, Bend.NONE);
        }
        drawn = entity;
        skeleton = null;
        chest = null;
        swingOut = 0;
        if (handOnly || !(entity instanceof Player player)) {
            return;
        }
        // A recovery clip already contains the tuck. Blend it back into the unrolled model.
        if (Falls.rolling(player)) return;
        Matrix4f before = placed(model.body);
        // An attack may turn the head around with the body.
        float yaw = model.head.yRot;
        float pitch = model.head.xRot;
        weapon(model, player, partialTick);
        MovePoses.forget();
        // What a body gets out of fades over the move that it has begun by then.
        var rest = MovePoses.guardPose.sample(player, partialTick);
        if (rest == null) rest = WaitingPose.pairedStance(player, partialTick);
        if (rest == null) rest = WaitingPose.sample(player, partialTick);
        rest = LancePose.guard(player, rest);
        if (!Bodies.moves(player)
                && (rest != null
                        || MovePoses.shows(player)
                        || MovePoses.wounded(player, partialTick)
                        || PlayerPoses.guardFrame(player, partialTick) != null)
                && MovePoses.pose(
                        model, player, blades(model, player), yaw, pitch, partialTick, rest)) {
            MOVED.add(model);
            chest = placed(model.body).mul(before.invert(new Matrix4f()));
            swingOut = 0;
        }
        if (Bodies.pose(model, player, yaw, pitch, partialTick)) {
            MOVED.add(model);
            chest = placed(model.body).mul(before.invert());
            swingOut = 0;
        }
        var fall = FallPose.of(player, partialTick);
        if (fall != null) tuck(model, fall.tuck(), true);
        // Without a pose too: the second skin layer has already copied the bends of the player
        // drawn before.
        layers(model);
    }

    /** How the weapons are turned in the model now, the main hand's first. */
    private static Quaternionf[] blades(PlayerModel<?> model, Player player) {
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        boolean pair = skeleton != null && DualWielding.of(player).isPresent();
        return new Quaternionf[] {
            skeleton != null
                    ? MovePoses.weapon(skeleton.blade(), skeleton.flat())
                    : MovePoses.usual(
                            left ? model.leftArm : model.rightArm,
                            ItemGrip.of(player, player.getMainHandItem(), held(left), left)),
            pair
                    ? MovePoses.weapon(skeleton.otherBlade(), skeleton.otherFlat())
                    : MovePoses.usual(
                            left ? model.rightArm : model.leftArm,
                            ItemGrip.of(player, player.getOffhandItem(), held(!left), !left))
        };
    }

    private static void weapon(PlayerModel<?> model, Player player, float partialTick) {
        PlayerPoses.Shown shown = PlayerPoses.of(player, partialTick);
        if (shown == null) {
            return;
        }
        Matrix4f before = placed(model.body);
        float upright = model.body.xRot;
        if (shown.body() != null) {
            whole(model, player, shown.body(), partialTick);
        }
        if (!player.isFallFlying() && !player.isVisuallySwimming()) {
            arms(model, player, shown, partialTick);
        }
        if (shown.roll() >= 0) {
            boolean bends = shown.body() != null;
            tuck(model, (float) RollPose.tuck(shown.roll()), bends);
            if (skeleton != null && shown.body() != null) {
                float tuck = (float) RollPose.tuck(shown.roll());
                if (shown.body().holding() == Holding.BOTH) {
                    hug(model, player, shown.body(), tuck);
                } else {
                    besides(player, tuck);
                }
            }
        }
        chest = placed(model.body).mul(before.invert());
        if (shown.body() != null && shown.roll() < 0) {
            // The game lifts a cape with speed, however the back it lies on leans.
            double speed = shown.body().step().speed() * shown.body().step().moving();
            float wind = (float) Math.min(1, speed / 0.28);
            swingOut = -0.8F * Math.max(0, model.body.xRot - upright) * wind;
        }
    }

    static void layers(PlayerModel<?> model) {
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    private static List<ModelPart> limbs(PlayerModel<?> model) {
        return List.of(model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg);
    }

    private static Matrix4f placed(ModelPart part) {
        return new Matrix4f()
                .translation(part.x / 16, part.y / 16, part.z / 16)
                .rotate(turned(part));
    }

    static Quaternionf turned(ModelPart part) {
        return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
    }

    /**
     * Before something on the back is drawn, for the body drawn last.
     *
     * @param hangs whether it swings freely, as a cape
     */
    public static void followChest(LivingEntity wearer, PoseStack poseStack, boolean hangs) {
        if (chest != null && wearer == drawn) {
            poseStack.mulPose(chest);
            if (hangs) {
                poseStack.mulPose(Axis.XP.rotation(swingOut));
            }
        }
    }

    /** A body with drawn animations, on top of the game's own pose. */
    private static void whole(
            PlayerModel<?> model, Player player, PlayerPoses.Body body, float partialTick) {
        if (body.amount() <= 0) {
            return;
        }
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        boolean slim =
                player instanceof AbstractClientPlayer client
                        && client.getSkin().model() == PlayerSkin.Model.SLIM;
        double[] pose = body.pose();
        float legs = (float) body.legs();
        ItemStack other = player.getOffhandItem();
        ItemGrip main = ItemGrip.of(player, player.getMainHandItem(), held(side < 0), side < 0);
        aimYaw = (float) Math.IEEEremainder(model.head.yRot, Math.PI * 2);
        aimPitch = Math.clamp(model.head.xRot, -1.4F, 1.4F);
        mainLength = 16 * main.length();
        otherLength = body.holding() == Holding.PAIR ? length(player, other, side > 0) : 0;
        Skeleton all = sample(body, side, slim);
        double drag = Math.clamp(pose[Channel.DRAG.at()], 0, 1) * (1 - body.step().air()) * legs;
        if (drag > 0 && main.outline().isPresent()) {
            drag(player, all, main, -side * (slim ? 0.5F : 1), partialTick, (float) drag);
        }
        skeleton = all;
        float how = (float) body.amount();
        // Seen from outside the head goes around with the body, by the shortest way.
        float spin = side * (float) Math.toRadians(pose[Channel.SPIN.at()]);
        model.head.yRot += wrap(spin) * how;
        model.head.x += (all.neck().x - model.head.x) * how;
        model.head.y += (all.neck().y - model.head.y) * how;
        model.head.z += (all.neck().z - model.head.z) * how;
        place(model.body, new Limb(all.neck(), all.chest(), all.waist()), how);
        place(side > 0 ? model.rightArm : model.leftArm, all.hand(), how);
        Limb free =
                other.isEmpty() && body.holding() == Holding.ONE
                        ? body.contextual()
                                ? all.balance(pose, side)
                                : all.balance(
                                        pose,
                                        side,
                                        body.step(),
                                        (double) player.tickCount + partialTick)
                        : all.other();
        place(side > 0 ? model.leftArm : model.rightArm, free, how);
        place(side > 0 ? model.leftLeg : model.rightLeg, all.front(), how * legs);
        place(side > 0 ? model.rightLeg : model.leftLeg, all.rear(), how * legs);
        MOVED.add(model);
    }

    private static Skeleton sample(PlayerPoses.Body body, int side, boolean slim) {
        return Skeleton.of(
                body.pose(),
                body.step(),
                side,
                aimYaw,
                aimPitch,
                slim,
                (float) body.legs(),
                body.holding(),
                mainLength,
                otherLength,
                body.contextual());
    }

    /** Follow the collision shapes under the blade, also between the player and its end. */
    private static void drag(
            Player player, Skeleton all, ItemGrip item, float aside, float partial, float how) {
        Vector3f blade = all.blade();
        Vector3f along = new Vector3f(blade.x, 0, blade.z);
        if (along.lengthSquared() < 1E-6F) {
            return;
        }
        along.normalize();
        float yaw = -Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 way = new Vec3(along.x, 0, -along.z).yRot(yaw);
        Vec3 feet = player.getPosition(partial);
        double pixel = player.getScale() / Gait.PIXELS;
        Vector3f fist = Skeleton.fist(all.hand(), aside);
        double up = (24.016 - fist.y) * pixel - (player.isCrouching() ? player.getScale() / 8 : 0);
        Vec3 grip = feet.add(new Vec3(fist.x * pixel, up, -fist.z * pixel).yRot(yaw));
        var outline = item.outline().orElseThrow();
        double width = 16 * item.length() * pixel / outline.length();
        Vec3 end = grip.add(way.scale(Math.min(8, 1.5 * width)));
        AABB area =
                new AABB(grip.x, feet.y - 2, grip.z, end.x, feet.y + 1.25, end.z).inflate(0.001);
        double angle =
                BladeGround.angle(
                        outline,
                        width,
                        grip,
                        way,
                        player.level().getBlockCollisions(player, area),
                        -0.3);
        all.flat().lerp(new Vector3f(-along.z, 0, along.x), how).normalize();
        blade.lerp(along.mul((float) Math.cos(angle)).add(0, -(float) Math.sin(angle), 0), how)
                .normalize();
    }

    /** A held weapon's length in the model's pixels. */
    private static float length(Player player, ItemStack stack, boolean left) {
        return 16 * ItemGrip.of(player, stack, held(left), left).length();
    }

    private static ItemDisplayContext held(boolean left) {
        return left
                ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    static void place(ModelPart part, Limb limb, float how) {
        part.x += (limb.at().x - part.x) * how;
        part.y += (limb.at().y - part.y) * how;
        part.z += (limb.at().z - part.z) * how;
        Vector3f turn = Limb.angles(turned(part).slerp(limb.turn(), how));
        part.setRotation(turn.x, turn.y, turn.z);
        Bending.set(part, limb.bend().times(how));
    }

    private static void arms(
            PlayerModel<?> model, Player player, PlayerPoses.Shown shown, float partialTick) {
        Frame frame = shown.frame();
        Frame other = shown.off();
        if (frame == null && other == null || player.isUsingItem()) {
            return;
        }
        float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        ModelPart main = side > 0 ? model.rightArm : model.leftArm;
        ModelPart off = side > 0 ? model.leftArm : model.rightArm;
        // The body turns, and the shoulders with it, as in vanilla's own swing. The off hand's
        // weapon turns it the other way, so two that strike at once leave it square.
        model.body.yRot = side * (turn(frame) - turn(other));
        model.rightArm.x = -(float) Math.cos(model.body.yRot) * 5;
        model.rightArm.z = (float) Math.sin(model.body.yRot) * 5;
        model.leftArm.x = -model.rightArm.x;
        model.leftArm.z = -model.rightArm.z;
        // The weapon that leans furthest in sets the stance.
        boolean mirrored = frame == null || other != null && lean(other) > lean(frame);
        Frame leading = mirrored ? other : frame;
        if (!player.isCrouching() && !player.isPassenger()) {
            stance(
                    model,
                    player,
                    leading,
                    mirrored ? -side : side,
                    (float) leading.weight(),
                    partialTick);
        }
        if (frame != null) {
            float weight = (float) frame.weight();
            Vector3f aim = looking(model, frame.arm(), side);
            point(main, aim, weight);
            if (shown.twoHanded()) {
                // The other hand takes the grip just behind the first.
                Vector3f hand = new Vector3f(aim).mul(ARM - 1).add(main.x, main.y, main.z);
                point(off, hand.sub(off.x, off.y, off.z).normalize(), weight);
            }
        }
        if (other != null) {
            point(off, looking(model, other.arm(), -side), (float) other.weight());
        }
    }

    private static float turn(Frame frame) {
        return frame == null ? 0 : (float) (Math.toRadians(frame.twist()) * frame.weight());
    }

    private static double lean(Frame frame) {
        return frame.lean() * frame.weight();
    }

    /**
     * The upper body bends from the hips, and whoever stands still steps into a hard hit with the
     * front foot. Walking legs are left to walk.
     */
    private static void stance(
            PlayerModel<?> model,
            Player player,
            Frame frame,
            float side,
            float weight,
            float partialTick) {
        float bend = (float) Math.toRadians(frame.lean()) * weight;
        float still = Math.clamp(1 - 4 * player.walkAnimation.speed(partialTick), 0, 1);
        float step = (float) Math.clamp(frame.lean() / 24, 0, 1) * weight * still;
        // Legs apart, the hips come down so that the feet stay on the ground.
        float drop = 12 * (1 - (float) Math.cos(0.45F * step));
        float forward = -12 * (float) Math.sin(bend);
        float down = 12 * (1 - (float) Math.cos(bend)) + drop;
        float x = forward * (float) Math.sin(model.body.yRot);
        float z = forward * (float) Math.cos(model.body.yRot);
        model.body.xRot += bend;
        for (ModelPart part : new ModelPart[] {model.head, model.body}) {
            part.x = x;
            part.z = z;
            part.y += down;
        }
        for (ModelPart part : new ModelPart[] {model.rightArm, model.leftArm}) {
            part.x += x;
            part.z += z;
            part.y += down;
        }
        MOVED.add(model);
        // The foot across from the weapon goes in front.
        ModelPart front = side > 0 ? model.leftLeg : model.rightLeg;
        ModelPart rear = side > 0 ? model.rightLeg : model.leftLeg;
        front.xRot += (-0.5F - front.xRot) * step;
        rear.xRot += (0.4F - rear.xRot) * step;
        front.z -= step;
        front.y += drop;
        rear.y += drop;
    }

    /** A direction of the pose, as the model counts: turned the way the head is. */
    private static Vector3f looking(PlayerModel<?> model, Vec3 direction, float side) {
        float pitch = Math.clamp(model.head.xRot, -1.0F, 1.0F);
        return ItemGrip.vector(direction, -side, -1, -1).rotateX(pitch).rotateY(model.head.yRot);
    }

    /** Turns an arm, which hangs straight down at rest, toward {@code aim}. */
    private static void point(ModelPart arm, Vector3f aim, float weight) {
        float x = -(float) Math.acos(Math.clamp(aim.y, -1.0F, 1.0F));
        float y = aim.x * aim.x + aim.z * aim.z < 1.0E-6F ? 0 : (float) Math.atan2(-aim.x, -aim.z);
        arm.xRot += wrap(x - arm.xRot) * weight;
        arm.yRot += wrap(y - arm.yRot) * weight;
        arm.zRot -= arm.zRot * weight;
    }

    private static float wrap(float angle) {
        return (float) Math.IEEEremainder(angle, Math.PI * 2);
    }

    /** Draws the limbs in, from whatever pose the body is in and back into it. */
    private static void tuck(PlayerModel<?> model, float tuck, boolean bends) {
        bend(model.head, Part.HEAD, tuck, bends);
        bend(model.body, Part.BODY, tuck, bends);
        bend(model.rightArm, Part.RIGHT_ARM, tuck, bends);
        bend(model.leftArm, Part.LEFT_ARM, tuck, bends);
        bend(model.rightLeg, Part.RIGHT_LEG, tuck, bends);
        bend(model.leftLeg, Part.LEFT_LEG, tuck, bends);
        MOVED.add(model);
    }

    private static void bend(ModelPart part, Part which, float how, boolean bends) {
        RollPose.Limb limb = RollPose.limb(which, 1, bends);
        // Tucked, nothing of vanilla's walking is left: at a roll's speed the legs would race.
        part.x += (limb.x() - part.x) * how;
        part.y += (limb.y() - part.y) * how;
        part.z += (limb.z() - part.z) * how;
        part.xRot += wrap(limb.xRot() - part.xRot) * how;
        part.yRot -= wrap(part.yRot) * how;
        part.zRot += wrap(limb.zRot() - part.zRot) * how;
        Bend before = Bending.of(part).times(1 - how);
        Bend after = limb.bend().times(how);
        Bending.set(
                part,
                new Bend(
                        before.angle() + after.angle(),
                        after.straight() ? before.joint() : after.joint(),
                        before.twist(),
                        before.wrist(),
                        before.aside()));
    }

    /** A rolling body's weapon lies along the line it tumbles around, clear of the ground. */
    private static void besides(Player player, float tuck) {
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        Vector3f line = new Vector3f(axis.x, 0, -axis.z);
        if (line.dot(-side, 0, 0.5F) < 0) {
            line.negate();
        }
        skeleton.blade().lerp(line, tuck).normalize();
        skeleton.flat().lerp(new Vector3f(0, 1, 0), tuck).normalize();
        skeleton.otherBlade().lerp(line, tuck).normalize();
        skeleton.otherFlat().lerp(new Vector3f(0, 1, 0), tuck).normalize();
    }

    /** Both hands keep a weapon in front of the shins, also along the line of the tumbling. */
    private static void hug(
            PlayerModel<?> model, Player player, PlayerPoses.Body body, float tuck) {
        int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        ModelPart main = side > 0 ? model.rightArm : model.leftArm;
        ModelPart other = side > 0 ? model.leftArm : model.rightArm;
        Vector3f line = new Vector3f(axis.x, 0, -axis.z);
        if (line.dot(-side, 0, -0.5F) < 0) {
            line.negate();
        }
        Vector3f blade = skeleton.blade().lerp(line, tuck).normalize();
        skeleton.flat().lerp(new Vector3f(0, 1, 0), tuck).normalize();
        float length = length(player, player.getMainHandItem(), side < 0);
        Shaft shaft = Shaft.of(body.pose(), length, 1);
        Vector3f hand = new Vector3f(0, 9.5F, -8.6F - 1.6F * Math.abs(line.z));
        hand.fma(-shaft.other() / 2, line);
        reach(main, hand, side, tuck);
        // The other hand never leaves the weapon, wherever the first one is on its way.
        Vector3f shoulder = new Vector3f(other.x, other.y, other.z);
        Vector3f there = shaft.reach(fist(main, -side), blade, shoulder, Skeleton.ARM - 0.2F, 1);
        float how = (float) (body.pose()[Channel.HOLD.at() + 2] * body.amount());
        reach(other, there, -side, how);
    }

    private static void reach(ModelPart arm, Vector3f hand, int side, float how) {
        Vector3f shoulder = new Vector3f(arm.x, arm.y, arm.z);
        Vector3f elbow = new Vector3f(-0.8F * side, 0.5F, 0.6F);
        place(arm, Skeleton.arm(shoulder, hand, elbow, -side), how);
    }

    /** Where the middle of an arm's fist is. */
    static Vector3f fist(ModelPart arm, float aside) {
        Vector3f end = Bending.of(arm).move(new Vector3f(aside, Skeleton.ARM, 0));
        return turned(arm).transform(end).add(arm.x, arm.y, arm.z);
    }

    /**
     * The roll's somersault, after the entity was turned to face {@code bodyYaw}. Armor, cape, held
     * items and elytra turn with it.
     */
    public static void tumble(Player player, PoseStack poseStack, float bodyYaw, float partial) {
        if (Falls.rolling(player) || io.github.virtuouz.slop.combat.impl.Knockdown.active(player))
            return;
        var fall = FallPose.of(player, partial);
        if (fall != null) {
            var turn = new Quaternionf().rotationZYX(fall.bank(), 0, fall.pitch());
            var corners = RollPose.corners(fall.tuck(), true);
            var middle = RollPose.middle(corners);
            poseStack.translate(middle.x, RollPose.height(corners, middle, turn), middle.z);
            poseStack.mulPose(turn);
            poseStack.translate(-middle.x, -middle.y, -middle.z);
            return;
        }
        PlayerPoses.Shown shown = PlayerPoses.of(player, partial);
        if (shown == null || shown.roll() < 0 || player.isPassenger() || player.isFallFlying()) {
            return;
        }
        Vector3f toward =
                new Vector3f((float) shown.rollX(), 0, (float) shown.rollZ())
                        .rotateY(-(float) Math.toRadians(180 - bodyYaw));
        axis.set(toward.z, 0, -toward.x).normalize();
        Quaternionf turn =
                new Quaternionf()
                        .rotationAxis((float) Math.toRadians(RollPose.turn(shown.roll())), axis);
        // Around its own middle, and always down on the ground.
        List<Vector3f> corners =
                RollPose.corners(RollPose.tuck(shown.roll()), shown.body() != null);
        Vector3f middle = RollPose.middle(corners);
        poseStack.translate(middle.x, RollPose.height(corners, middle, turn), middle.z);
        poseStack.mulPose(turn);
        poseStack.translate(-middle.x, -middle.y, -middle.z);
    }

    /**
     * Before the main hand's item is drawn: turns it about the grip so that its blade points where
     * the pose says.
     */
    public static void holdItem(
            PlayerModel<?> model,
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            float partialTick) {
        if (!(entity instanceof Player player) || stack.isEmpty()) {
            return;
        }
        boolean moves = MovePoses.holds(player);
        if (!moves && Bodies.of(player, partialTick) == null) {
            holdWeapon(model, player, stack, context, arm, poseStack, buffers, partialTick);
            return;
        }
        PoseStack usual = new PoseStack();
        usual.mulPose(poseStack.last().pose());
        holdWeapon(model, player, stack, context, arm, usual, buffers, partialTick);
        Matrix4f weapon = new Matrix4f(poseStack.last().pose()).invert().mul(usual.last().pose());
        if (moves) {
            MovePoses.holdItem(model, player, stack, context, arm, poseStack, buffers, weapon);
        } else {
            Bodies.holdItem(model, player, stack, context, arm, poseStack, weapon, partialTick);
        }
        LancePose.item(player, stack, context, arm, poseStack);
    }

    private static void holdWeapon(
            PlayerModel<?> model,
            Player player,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            float partialTick) {
        if (player.isUsingItem()) {
            return;
        }
        PlayerPoses.Shown shown = PlayerPoses.of(player, partialTick);
        if (shown == null) {
            return;
        }
        PlayerPoses.Body body = shown.body();
        boolean drawnHere =
                arm == player.getMainArm() || body != null && body.holding() == Holding.PAIR;
        if (body != null && player == drawn && skeleton != null && drawnHere) {
            drawnItem(model, player, stack, context, arm, poseStack, buffers, shown);
            return;
        }
        Frame frame = arm == player.getMainArm() ? shown.frame() : shown.off();
        if (frame == null) {
            if (shown.flash() > 0) {
                ItemGrip item = ItemGrip.of(player, stack, context, arm == HumanoidArm.LEFT);
                Flash.held(poseStack, buffers, item, .55F, shown.flash());
            }
            return;
        }
        boolean left = arm == HumanoidArm.LEFT;
        float side = left ? -1 : 1;
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        ModelPart part = left ? model.leftArm : model.rightArm;
        // How the hand is turned in the model, to count the blade's direction from there.
        Quaternionf hand =
                new Quaternionf()
                        .rotationZYX(part.zRot, part.yRot, part.xRot)
                        .mul(Axis.XP.rotationDegrees(-90))
                        .mul(Axis.YP.rotationDegrees(180))
                        .conjugate();
        Vector3f blade = hand.transform(looking(model, frame.tool(), side));
        Vector3f face = hand.transform(looking(model, frame.toolFace(), side));
        Quaternionf turn = new Quaternionf().slerp(item.turn(blade, face), (float) frame.weight());
        Vector3f grip = item.grip();
        if (shown.flash() > 0) {
            Vector3f at = new Vector3f(blade).mul(0.45F).add(grip);
            Flash.draw(poseStack, buffers, at, 0.45F, (float) shown.flash());
        }
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(turn);
        poseStack.translate(-grip.x, -grip.y, -grip.z);
    }

    /** How an item in the hand at the end of this arm is turned in the model. */
    static Quaternionf hand(ModelPart arm) {
        Bend bend = Bending.of(arm);
        return bend.end(turned(arm))
                .mul(Axis.XP.rotationDegrees(-90))
                .mul(Axis.YP.rotationDegrees(180));
    }

    /** The weapon in the fist, whatever its size and its model's own place are. */
    private static void drawnItem(
            PlayerModel<?> model,
            Player player,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource buffers,
            PlayerPoses.Shown shown) {
        PlayerPoses.Body body = shown.body();
        double flash = shown.flash();
        boolean left = arm == HumanoidArm.LEFT;
        ModelPart part = left ? model.leftArm : model.rightArm;
        Quaternionf hand = hand(part).conjugate();
        float how = (float) body.amount();
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        boolean main = arm == player.getMainArm();
        Vector3f blade = new Vector3f(main ? skeleton.blade() : skeleton.otherBlade());
        hand.transform(blade);
        Vector3f flat = hand.transform(new Vector3f(main ? skeleton.flat() : skeleton.otherFlat()));
        // The forearm comes from the back here, and points forward. With both hands on the weapon
        // it stays where they have it.
        boolean both = body.holding() == Holding.BOTH;
        float along =
                both || item.outline().isPresent()
                        ? -skeleton.held() / 16
                        : Skeleton.slide(-blade.z);
        Vector3f fist = new Vector3f(blade).mul(along).add(FIST);
        Vector3f grip = new Vector3f(item.grip()).lerp(fist, how);
        if (flash > 0) {
            Vector3f at = new Vector3f(blade).mul(0.45F).add(grip);
            Flash.draw(poseStack, buffers, at, 0.45F, (float) flash);
        }
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(new Quaternionf().slerp(item.turn(blade, flat), how));
        poseStack.translate(-item.grip().x, -item.grip().y, -item.grip().z);
        if (shown.roll() < 0 && how == 1 && player instanceof AbstractClientPlayer client) {
            boolean slim = client.getSkin().model() == PlayerSkin.Model.SLIM;
            int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            PlayerPoses.trail(
                    player,
                    main,
                    false,
                    item,
                    poseStack,
                    buffers,
                    at -> {
                        Skeleton s = sample(at, side, slim);
                        Limb limb = main ? s.hand() : s.other();
                        Vector3f direction = main ? s.blade() : s.otherBlade();
                        Vector3f face = main ? s.flat() : s.otherFlat();
                        float aside = (left ? 1 : -1) * (slim ? .5F : 1);
                        Vector3f origin =
                                Skeleton.fist(limb, aside).div(16).fma(-s.held() / 16, direction);
                        return new Matrix4f()
                                .translation(origin)
                                .rotate(item.turn(direction, face))
                                .translate(-item.grip().x, -item.grip().y, -item.grip().z);
                    });
        }
    }
}
