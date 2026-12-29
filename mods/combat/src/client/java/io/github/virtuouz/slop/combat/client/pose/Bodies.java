package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.body.BodyChannel;
import io.github.virtuouz.slop.combat.impl.body.BodyClock;
import io.github.virtuouz.slop.combat.impl.body.BodyFile;
import io.github.virtuouz.slop.combat.impl.body.Figure;
import io.github.virtuouz.slop.combat.impl.body.Staging;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.core.api.body.BodyMoves;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Players whose whole body does what a mod says through {@link BodyMoves}, on top of everything
 * else a body does. Only looks: where a player is, what hits them and their view stay as they are.
 */
public final class Bodies {
    // Ground is looked for this far before and behind the middle of somebody who lies, and this
    // far above and below. In blocks.
    private static final double BEFORE = 0.75;
    private static final double BEHIND = 0.8;
    private static final double ABOVE = 1.05;
    private static final double BELOW = 0.95;
    private static final float STEEPEST = 0.7F;

    private static final Map<Integer, State> PLAYERS = new HashMap<>();
    @Nullable private static ClientLevel level;
    private static double ticks;

    private Bodies() {}

    private static final class State {
        final BodyClock clock = new BodyClock();
        boolean moves;
        @Nullable Entity other;
        // How high their eyes are. The game has them lie down and stand up in one moment.
        float eyes;
        float eyesBefore;
        // How the ground runs, and how much room there is to be drawn elsewhere.
        float slope;
        float slopeBefore;
        float raised;
        float raisedBefore;
        float room;
        float roomBefore;

        // Many places ask for it in every frame.
        @Nullable Shown shown;
        double shownAt = Double.NaN;
        float shownYaw;
    }

    /**
     * A body in one moment.
     *
     * @param amount how much of it shows, 0 to 1
     * @param slope how far it tilts up in front, in radians
     * @param raised how far it is lifted for that, in blocks
     */
    record Shown(double[] pose, Staging staging, float amount, float slope, float raised) {}

    /** Once a tick, before anything new begins in it. */
    static void tick(ClientLevel now) {
        if (now != level) {
            level = now;
            PLAYERS.clear();
        }
        ticks++;
        boolean drawn = ClientSettings.get().drawnAnimations();
        for (AbstractClientPlayer player : now.players()) {
            BodyMoves.Move move = drawn ? BodyMoves.of(player) : null;
            BodyFile file = move == null || cannot(player) ? null : BodyFiles.get(move.id());
            State state = PLAYERS.get(player.getId());
            if (state == null) {
                if (file == null) {
                    continue;
                }
                state = new State();
                PLAYERS.put(player.getId(), state);
            }
            if (file != null && !state.moves) {
                // Nobody goes on striking on the ground, or stays in the middle of a dash.
                PlayerPoses.cancel(player);
            }
            state.moves = file != null;
            tick(player, state, move, file);
        }
        if (!PLAYERS.isEmpty()) {
            PLAYERS.entrySet()
                    .removeIf(one ->
                            !one.getValue().clock.shows() || now.getEntity(one.getKey()) == null);
        }
    }

    private static boolean cannot(Player player) {
        return player.isPassenger()
                || player.isSleeping()
                || player.isFallFlying()
                || player.isSpectator();
    }

    private static void tick(
            AbstractClientPlayer player,
            State state,
            @Nullable BodyMoves.Move move,
            @Nullable BodyFile file) {
        double yaw = Math.toRadians(player.yBodyRot);
        double x = player.getX() - player.xo;
        double z = player.getZ() - player.zo;
        double ahead = -x * Math.sin(yaw) + z * Math.cos(yaw);
        double far = Math.hypot(x, z) / player.getScale();
        // Nobody crawls that far in a tick: they were put elsewhere.
        far = far > 1 ? 0 : far;
        state.clock.tick(
                ticks,
                file,
                file == null ? 0 : ticks - move.ticks(),
                file == null ? 0 : move.gone(),
                ahead < -0.01 ? -far : far);
        if (file != null) {
            if (state.other != move.other() && move.other() != null) {
                state.eyes = move.other().getEyeHeight();
            }
            state.other = move.other();
        }
        state.eyesBefore = state.eyes;
        if (state.other != null) {
            state.eyes += (state.other.getEyeHeight() - state.eyes) * 0.15F;
        }
        state.shownAt = Double.NaN;
        if (!state.clock.shows()) {
            return;
        }
        double[] pose = state.clock.at(ticks);
        state.slopeBefore = state.slope;
        state.raisedBefore = state.raised;
        float slope = 0;
        float raised = 0;
        if (pose[BodyChannel.GROUND.at()] > 0 && !player.isInWater()) {
            double scale = player.getScale();
            double front = ground(player, -Math.sin(yaw), Math.cos(yaw), BEFORE * scale);
            double back = ground(player, Math.sin(yaw), -Math.cos(yaw), BEHIND * scale);
            double length = (BEFORE + BEHIND) * scale;
            slope = Math.clamp((float) Math.atan2(front - back, length), -STEEPEST, STEEPEST);
            raised = (float) Math.max(0, (front * BEHIND + back * BEFORE) / (BEFORE + BEHIND));
        }
        state.slope += (slope - state.slope) * 0.3F;
        state.raised += (raised - state.raised) * 0.3F;
        state.roomBefore = state.room;
        boolean moves = pose[BodyChannel.FACE.at()] > 0 && state.other != null;
        float room = moves && roomBeside(player, state, pose) ? 0.2F : -0.2F;
        state.room = Math.clamp(state.room + room, 0, 1);
    }

    /** How high the ground is over the player's feet at a place beside them, 0 if there is none. */
    private static double ground(Player player, double x, double z, double far) {
        Vec3 from = player.position().add(x * far, ABOVE * player.getScale(), z * far);
        BlockHitResult hit =
                player.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        from.add(0, -(ABOVE + BELOW) * player.getScale(), 0),
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.isInside()
                ? 0
                : hit.getLocation().y - player.getY();
    }

    /** Whether the player could stand where they would be drawn: no wall and no edge between. */
    private static boolean roomBeside(Player player, State state, double[] pose) {
        Vector3f by = staging(player, state, pose, player.yBodyRot, 1, 1).shift();
        AABB box = player.getBoundingBox().deflate(0.02);
        AABB way = box.expandTowards(by.x, 0, by.z);
        // What bears them there, looked for under their middle.
        AABB under =
                new AABB(player.position(), player.position())
                        .move(by.x, -0.1, by.z)
                        .inflate(0.05, 0.1, 0.05);
        return player.level().noCollision(player, way)
                && (!player.onGround() || !player.level().noCollision(player, under));
    }

    private static Staging staging(
            Player player, State state, double[] pose, float yaw, float room, float partial) {
        Staging.Other other = null;
        if (state.other != null && !state.other.isRemoved()) {
            Vec3 way = state.other.getPosition(partial).subtract(player.getPosition(partial));
            float eyes = Mth.lerp(partial, state.eyesBefore, state.eyes);
            float turned =
                    state.other instanceof LivingEntity living
                            ? Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot)
                            : state.other.getViewYRot(partial);
            other = new Staging.Other(way.toVector3f(), turned, eyes);
        }
        return Staging.of(pose, yaw, side(player), player.getScale(), room, other);
    }

    static int side(Player player) {
        return player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
    }

    static boolean slim(Player player) {
        return player instanceof AbstractClientPlayer client
                && client.getSkin().model() == PlayerSkin.Model.SLIM;
    }

    /** Whether a mod says something of the body now, not only of what is still fading. */
    static boolean moves(Player player) {
        State state = PLAYERS.get(player.getId());
        return state != null && state.moves;
    }

    /** The player's body now, or null where no mod says anything of it. */
    @Nullable
    static Shown of(Entity entity, float partial) {
        State state = PLAYERS.isEmpty() ? null : PLAYERS.get(entity.getId());
        if (state == null || !(entity instanceof Player player) || !state.clock.shows()) {
            return null;
        }
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        double now = ticks + partial;
        if (!(Math.abs(now - state.shownAt) < 1.0E-4) || yaw != state.shownYaw) {
            state.shownAt = now;
            state.shownYaw = yaw;
            double[] pose = state.clock.at(now);
            float room = Mth.lerp(partial, state.roomBefore, state.room);
            float lies = (float) Math.clamp(pose[BodyChannel.GROUND.at()], 0.0, 1.0);
            state.shown =
                    new Shown(
                            pose,
                            staging(
                                    player,
                                    state,
                                    pose,
                                    yaw,
                                    room * room * (3 - 2 * room),
                                    partial),
                            (float) state.clock.amount(now),
                            Mth.lerp(partial, state.slopeBefore, state.slope) * lies,
                            Mth.lerp(partial, state.raisedBefore, state.raised) * lies);
        }
        return state.shown;
    }

    /** How far from the player the body is drawn, with its name and its shadow. In blocks. */
    public static Vec3 shift(Entity entity, float partial) {
        Shown shown = of(entity, partial);
        if (shown == null || shown.staging.shift().lengthSquared() == 0) {
            return Vec3.ZERO;
        }
        return new Vec3(shown.staging.shift()).scale(shown.amount);
    }

    // As the player drawn now was placed before the game turned them.
    private static final Matrix4f PLACED = new Matrix4f();
    private static final Matrix3f NORMALS = new Matrix3f();

    /** Before the game turns a player to where they face, lays them down or tips them over. */
    public static void placed(PoseStack poseStack) {
        PLACED.set(poseStack.last().pose());
        NORMALS.set(poseStack.last().normal());
    }

    /**
     * After it: whoever does a move faces it, and the drawn body lies, kneels and falls by itself.
     */
    public static void turn(Player player, PoseStack poseStack, float bodyYaw, float partial) {
        Shown shown = of(player, partial);
        if (shown == null || shown.amount == 0) {
            MovePoses.turn(player, poseStack, PLACED, NORMALS, bodyYaw, partial);
            return;
        }
        Matrix4f usual = new Matrix4f(PLACED).invert().mul(poseStack.last().pose());
        float lies = player.getSwimAmount(partial);
        if (player.isVisuallySwimming() && lies > 0) {
            // The game moves whoever lies down in one step, but tips them over slowly. Until they
            // lie, that would sink them into the ground.
            usual.translate(0, 1 - lies, -0.3F * (1 - lies));
        }
        // Someone who sneaks is drawn a little lower, which the pose doesn't know.
        float up = shown.raised + (player.isCrouching() ? 0.125F : 0);
        Vector3f at =
                usual.getTranslation(new Vector3f()).lerp(new Vector3f(0, up, 0), shown.amount);
        Quaternionf turn =
                usual.getUnnormalizedRotation(new Quaternionf())
                        .slerp(
                                Axis.YP
                                        .rotationDegrees(180 - shown.staging.yaw())
                                        .rotateX(shown.slope),
                                shown.amount);
        poseStack.last().pose().set(PLACED).translate(at).rotate(turn);
        poseStack.last().normal().set(NORMALS).rotate(turn);
    }

    /** Before the game poses the model: as if the player stood, however they lie. */
    public static void stand(PlayerModel<?> model, LivingEntity entity, float partial) {
        if (of(entity, partial) != null) {
            model.swimAmount = 0;
        }
    }

    // The body drawn last. The items in its hands are drawn right after it.
    @Nullable private static LivingEntity drawn;
    @Nullable private static Figure figure;

    /**
     * After everything else has posed the model.
     *
     * @param look how far the player looks to the right of their body, in radians
     * @param down how far they look down
     * @return whether it changed anything
     */
    static boolean pose(
            PlayerModel<?> model, Player player, float look, float down, float partial) {
        drawn = null;
        if (BowMotion.body(model, player, look, down, partial)) {
            return true;
        }
        Shown shown = of(player, partial);
        if (shown == null || shown.amount == 0) {
            return false;
        }
        int side = side(player);
        float body = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        float off = (float) Math.toRadians(body - shown.staging.yaw());
        float yaw = (float) Math.IEEEremainder(look + off, Math.PI * 2);
        Figure all =
                Figure.of(
                        shown.pose,
                        side,
                        slim(player),
                        yaw,
                        Math.clamp(down, -1.4F, 1.4F),
                        shown.staging.meeting());
        float how = shown.amount;
        ThirdPerson.place(model.head, new Limb(all.body().at(), all.head(), Bend.NONE), how);
        ThirdPerson.place(model.body, all.body(), how);
        ThirdPerson.place(side > 0 ? model.rightArm : model.leftArm, all.hand(), how);
        ThirdPerson.place(side > 0 ? model.leftArm : model.rightArm, all.other(), how);
        ThirdPerson.place(side > 0 ? model.rightLeg : model.leftLeg, all.foot(), how);
        ThirdPerson.place(side > 0 ? model.leftLeg : model.rightLeg, all.otherFoot(), how);
        drawn = player;
        figure = all;
        return true;
    }

    /**
     * Before an item in a hand is drawn, after the hand was found: holds it as the pose does.
     *
     * @param usual what everything else does to it there
     */
    static void holdItem(
            PlayerModel<?> model,
            Player player,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack poseStack,
            Matrix4f usual,
            float partial) {
        Shown shown = of(player, partial);
        if (drawn != player || figure == null || shown == null) {
            poseStack.mulPose(usual);
            return;
        }
        double[] pose = shown.pose;
        float how = shown.amount;
        if (arm != player.getMainArm()) {
            poseStack.mulPose(usual);
            float size = 1 + ((float) pose[BodyChannel.OTHER_ITEM.at()] - 1) * how;
            size = Math.clamp(size, 0.001F, 1);
            Vector3f fist = ThirdPerson.FIST;
            poseStack.translate(fist.x, fist.y, fist.z);
            poseStack.scale(size, size, size);
            poseStack.translate(-fist.x, -fist.y, -fist.z);
            return;
        }
        boolean left = arm == HumanoidArm.LEFT;
        ModelPart part = left ? model.leftArm : model.rightArm;
        Quaternionf hand = ThirdPerson.hand(part).conjugate();
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        float laid = (float) Math.clamp(pose[BodyChannel.LAID.at()], 0.0, 1.0);
        Vector3f blade = hand.transform(new Vector3f(figure.blade()));
        Vector3f flat = hand.transform(new Vector3f(figure.flat()));
        // Whatever isn't long lies in the fist as always.
        float turned = points(player, stack) ? 1 : laid;
        Vector3f fist = new Vector3f(blade).mul(Skeleton.slide(-blade.z)).add(ThirdPerson.FIST);
        Vector3f grip = new Vector3f(item.grip()).lerp(fist, turned);
        if (laid > 0) {
            float aside = (left ? 1 : -1) * (slim(player) ? 0.5F : 1);
            Vector3f there = new Vector3f(figure.laid()).sub(ThirdPerson.fist(part, aside)).div(16);
            grip.lerp(hand.transform(there).add(ThirdPerson.FIST), laid);
        }
        Quaternionf turn = new Quaternionf().slerp(item.turn(blade, flat), turned);
        // Where the item's own beginning goes, counted like the usual way.
        Vector3f at = grip.sub(turn.transform(new Vector3f(item.grip())));
        Vector3f from = usual.getTranslation(new Vector3f());
        Quaternionf before = usual.getUnnormalizedRotation(new Quaternionf());
        from.lerp(at, how);
        poseStack.translate(from.x, from.y, from.z);
        poseStack.mulPose(before.slerp(turn, how));
    }

    /** Whether an item has a blade or a shaft that points somewhere. */
    static boolean points(Player player, ItemStack stack) {
        return stack.has(DataComponents.TOOL)
                || Movesets.of(player.level().registryAccess(), stack).isPresent();
    }
}
