package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.client.effect.MoveTrails;
import io.github.virtuouz.slop.combat.client.effect.Picture;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.clip.HaftPlant;
import io.github.virtuouz.slop.combat.impl.clip.Halt;
import io.github.virtuouz.slop.combat.impl.clip.Playing;
import io.github.virtuouz.slop.combat.impl.clip.Ready;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.GroundContact;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Profile.Response;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.impl.move.travel.Stride;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Inertia;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Players in the moves of {@link ClientRuns}: the body follows the blade, never the other way
 * round. Comes after everything else that poses a player with a weapon, and blends in from it and
 * out into it, whatever it is.
 */
public final class MovePoses {
    // From the model's pixels to blocks, upside down as the game draws it.
    private static final Matrix4f MODEL =
            new Matrix4f()
                    .scale(-0.9375F, -0.9375F, 0.9375F)
                    .translate(0, -1.501F, 0)
                    .scale(1 / 16F);
    private static final float FLOOR = 24.016F;
    // Turning back into the game's own facing takes this many ticks.
    private static final double TURN = 3;
    // Faster than its step by this, in blocks a tick, a body begins to walk, and walks.
    private static final double STROLLS = 0.03;
    private static final double WALKS = 0.12;
    // What is hit is slimmer than the box that counts. So much later the blade is really in it.
    private static final double INSIDE = 0.4;

    private static final Map<Integer, State> PLAYERS = new HashMap<>();

    private MovePoses() {}

    static final class State {
        final Playing playing = new Playing(MovePoses::blendLimit);
        Stand before;
        Stand now;
        final Halt halt = new Halt();
        @Nullable WeaponPin.Contact contact;
        // How much the legs walk by themselves.
        float walkBefore;
        float walk;
        // Menus turn the player to where they want them for a moment.
        float bodyYaw;

        // The clip's own stance as it was drawn last, and what a jump of it makes up for.
        final HaftPlant haft = new HaftPlant();
        double plantStart = Double.NaN;
        int plantAction;
        final Drawing.Plant right = new Drawing.Plant();
        final Drawing.Plant left = new Drawing.Plant();
        final Inertia<Stance> body = new Inertia<>(Stance::mended);
        final Inertia<Stance.Solved> joints = new Inertia<>(Stance.Solved::shifted);
        final Inertia<Limb> balance = new Inertia<>(Stance.Solved::shiftArm);
        final OwnMoves.State own = new OwnMoves.State();
        // The same for the way it faces.
        double yaw;
        double yawOff;
        double yawSince;
        @Nullable Playing.Now yawOf;

        State(Stand stand) {
            before = stand;
            now = stand;
        }
    }

    /** After {@link ClientRuns}, whose tick has to be over first. */
    public static void register() {
        MoveCues.register();
        MoveTrails.provide(
                new Picture() {
                    @Override
                    public double time(Player player, float partial) {
                        return MovePoses.time(state(player), partial);
                    }

                    @Override
                    public void hold(Player player, double at, double amount) {
                        contact(player, at, amount);
                    }
                });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level != null && !client.isPaused()) {
                tick(client.level);
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> PLAYERS.clear());
        WorldRenderEvents.AFTER_ENTITIES.register(MovePoses::loose);
    }

    private static void tick(ClientLevel level) {
        for (Player player : level.players()) {
            Seen seen = ClientRuns.of(player.getId());
            // Keep the tumble while the roll alone owns the feet.
            if (seen != null && seen.run().dodge() != null) PlayerPoses.stopRoll(player);
            else if (seen != null && seen.run().response(Response.ROLL)) seen = null;
            State state = PLAYERS.get(player.getId());
            if (state == null) {
                if (seen == null) {
                    continue;
                }
                state = new State(seen.stand());
                PLAYERS.put(player.getId(), state);
            }
            tick(player, state, seen);
        }
        PLAYERS.entrySet()
                .removeIf(one ->
                        one.getValue().playing.idle() || level.getEntity(one.getKey()) == null);
    }

    private static void tick(Player player, State state, @Nullable Seen seen) {
        if (!player.isAlive() || player.isSleeping()) {
            state.playing.clear();
            return;
        }
        boolean busy = PlayerPoses.busy(player) || player.isUsingItem();
        state.playing.tick(ClientRuns.now(), seen == null ? null : seen.run(), busy);
        state.before = state.now;
        state.now =
                seen == null
                        ? new Stand(player.position(), player.getYRot(), player.getXRot())
                        : seen.stand();
        state.bodyYaw = player.yBodyRot;
        if (seen != null && player.isLocalPlayer()) {
            // The game's indicator fills until the next move may begin, as it does for a swing.
            float full = player.getCurrentItemAttackStrengthDelay();
            ((LivingEntityAccessor) player)
                    .slop_combat$setAttackStrengthTicker(
                            Ready.ticks(seen.run(), ClientRuns.now(), full));
        }
        // What the step doesn't explain the legs walk.
        double x = player.getX() - player.xo;
        double z = player.getZ() - player.zo;
        if (seen != null) {
            Run run = seen.run();
            long now = ClientRuns.now();
            Vec3 step =
                    run.stepped(now)
                            .subtract(run.stepped(Math.max(run.start(), now - 1)))
                            .yRot((float) -Math.toRadians(seen.stand().yaw()));
            x -= step.x;
            z -= step.z;
        }
        double speed = Math.hypot(x, z) / player.getScale();
        boolean flies = seen != null && seen.run().part().flight().isPresent();
        double walk = Math.clamp((speed - STROLLS) / (WALKS - STROLLS), 0.0, 1.0);
        if (seen != null && !seen.run().step().isEmpty()) {
            // A pass travels in world space as the body turns. None of it is walking,
            // even when the straight fallback stops short.
            Run run = seen.run();
            boolean gliding =
                    run.part().pass().isPresent() && Stride.carries(run, ClientRuns.now());
            // A step that a wall or an enemy held up is no walk back.
            if (gliding
                    || Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) < 0.02) {
                walk = 0;
            }
        }
        if (!player.onGround() && !flies && !player.getAbilities().flying) {
            walk = seen != null && freeFeet(seen.run()) ? 0 : 1;
        }
        state.walkBefore = state.walk;
        state.walk += (float) Math.clamp(walk - state.walk, -0.34, 0.34);
    }

    // Let a fast turn finish picking up the previous pose before the blade comes around.
    private static double blendLimit(Run run) {
        if (run.dodge() != null && run.dodge().drawn()) return 0;
        var rules = run.plan().profile().rules();
        if (rules.isEmpty()) return Double.POSITIVE_INFINITY;
        Clip clip = Clips.get(run.part().clip());
        Support support = clip == null ? null : ThirdPerson.support(run, clip);
        Double end = support == null ? null : support.art().cosmetic().get("blend_end");
        boolean contextual = !rules.get().binding().stance().rows().isEmpty();
        if (end == null) return contextual ? Playing.INTO : Double.POSITIVE_INFINITY;
        return run.time(end - run.part().from()) - run.start();
    }

    // A drawn tuck belongs to the jump even when the move supplies no launch.
    private static boolean freeFeet(Run run) {
        if (run.dodge() != null && run.dodge().drawn()) return true;
        if (run.plan().profile().version() != 2) return false;
        Clip clip = Clips.get(run.part().clip());
        Support support = clip == null ? null : ThirdPerson.support(run, clip);
        return support != null
                && support.art().freeFeet(run.part().from() + run.tick(ClientRuns.now()));
    }

    /**
     * The attack key is down and a heavy attack is on its way: the body stands in its first frame.
     * Call it every tick while it is so. A run that begins with this one goes on from there.
     *
     * @param first the run that letting go would begin, as {@link Run#begin} makes it
     */
    public static void hold(Player player, Run first) {
        PLAYERS.computeIfAbsent(
                        player.getId(),
                        id ->
                                new State(
                                        new Stand(
                                                player.position(),
                                                player.getYRot(),
                                                player.getXRot())))
                .playing
                .hold(ClientRuns.now(), first);
    }

    /**
     * The same with whatever heavy move the weapon has now, if it has one.
     *
     * @param keys where the player steers
     */
    public static void hold(Player player, Steering keys) {
        Wish.of(player, Graph.Input.HEAVY, keys, false, false)
                .flatMap(ask ->
                        MoveData.plan(player.level().registryAccess(), ask.move())
                                .flatMap(plan ->
                                        Run.begin(0, plan, ask, ClientRuns.now(), leap -> true)))
                .ifPresentOrElse(first -> hold(player, first), () -> release(player));
    }

    /** The attack key isn't down any more, or leads nowhere. */
    public static void release(Player player) {
        State state = PLAYERS.get(player.getId());
        if (state != null) {
            state.playing.hold(ClientRuns.now(), null);
        }
    }

    /** Whether a player shows any of a move. */
    public static boolean shows(Player player) {
        return PLAYERS.containsKey(player.getId());
    }

    @Nullable
    static State state(LivingEntity player) {
        return PLAYERS.isEmpty() ? null : PLAYERS.get(player.getId());
    }

    /** The moment that this picture shows of a body: now, or a little earlier after a hit. */
    static double time(@Nullable State state, float partial) {
        double now = ClientRuns.now() - 1 + partial;
        return state == null ? now : now - state.halt.behind(now);
    }

    /** The weapon hit something now, by a message that doesn't say when. */
    static void bite(Player player, float partial, double amount) {
        State state = state(player);
        if (state != null) {
            state.halt.bite(ClientRuns.now() - 1 + partial, amount);
        }
    }

    /**
     * What the weapon hit holds it for a moment. Nothing else waits, least of all the server. The
     * server is a little ahead of the picture, so the blade first goes on until it is there.
     *
     * @param at when it hit, in ticks since the start of the node, as the server's message says
     * @param amount 0 not at all, 1 fully
     */
    private static void contact(Player player, double at, double amount) {
        State state = state(player);
        Seen seen = ClientRuns.of(player.getId());
        if (state != null && seen != null) {
            float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            double now = ClientRuns.now() - 1 + partial;
            Overlap overlap = Overlap.of(seen.run());
            if (overlap != null && overlap.pin() != null) return;
            state.halt.bite(Math.max(now, seen.run().start() + at + INSIDE), amount);
        }
    }

    static void pin(Player player, Run run, double time, int impact, @Nullable Visit visit) {
        State state = state(player);
        Overlap overlap = Overlap.of(run);
        if (state == null || overlap == null || overlap.pin() == null || overlap.pin().at() >= 0)
            return;
        if (visit != null && !visit.equals(ClientRuns.visit(player))) return;
        if (state.contact != null
                && state.contact.matches(run, visit)
                && time < state.contact.time() + overlap.pin().ticks() * state.contact.impact())
            return;
        if (impact < 0) impact = GroundContact.impact(player, run, Graph.Side.MAIN, false);
        state.contact = new WeaponPin.Contact(run, time, impact, null, visit);
    }

    @Nullable
    static WeaponPin.Contact contact(
            Player player, State state, Run run, WeaponPin pin, double time) {
        Seen seen = ClientRuns.of(player.getId());
        if (seen == null) return null;
        state.contact = pin.current(player, seen, run, time, state.contact);
        return state.contact;
    }

    static Stand stand(State state, float partial) {
        return state.before.toward(state.now, partial);
    }

    static float walk(State state, float partial) {
        return Mth.lerp(partial, state.walkBefore, state.walk);
    }

    // Where the player drawn now is: from the model to blocks from their place, and what the move
    // did to that.
    @Nullable private static Player placed;
    private static final Matrix4f IN_WORLD = new Matrix4f();
    private static float turnedBy;
    private static float facing;
    private static float placedPartial;
    // Whether the player is drawn in a menu and not where they are.
    private static boolean paper;

    /**
     * After the game turned a player, laid them down or tipped them over: whoever does a move
     * stands upright and faces where the move goes.
     *
     * @param before the pose as it was before all that
     * @param normals the same for its normals
     */
    static void turn(
            Player player,
            PoseStack poseStack,
            Matrix4f before,
            Matrix3f normals,
            float bodyYaw,
            float partial) {
        placed = null;
        State state = state(player);
        double time = time(state, partial);
        Playing.Now now = state == null ? null : state.playing.at(time);
        if (now == null) {
            return;
        }
        Matrix4f usual = new Matrix4f(before).invert().mul(poseStack.last().pose());
        paper = player.yBodyRot != state.bodyYaw;
        double toward =
                switch (now.kind()) {
                    case RUNS -> stand(state, partial).yaw();
                    case HELD -> player.getViewYRot(partial);
                    case RESTS -> bodyYaw;
                };
        if (player.isPassenger() || paper) {
            // Somebody who rides turns above the hips only.
            toward = bodyYaw;
        } else {
            toward = faced(state, now, time, toward);
        }
        float how = (float) now.weight();
        Vector3f at = usual.getTranslation(new Vector3f()).mul(1 - how);
        Quaternionf turn =
                usual.getUnnormalizedRotation(new Quaternionf())
                        .slerp(Axis.YP.rotationDegrees((float) (180 - toward)), how);
        // Model space looks down -Z. Conjugate the feet-space turn by a half turn.
        if (now.kind() == Playing.Kind.RUNS && now.run().dodge() != null && !paper) {
            var root = now.run().rotation(now.sample(time));
            var local =
                    new Quaternionf(
                            (float) -root.x, (float) root.y, (float) -root.z, (float) root.w);
            float pivot = .9F * player.getScale();
            at.add(turn.transform(local.transform(new Vector3f(0, -pivot, 0)).add(0, pivot, 0)));
            turn.mul(local);
        }
        poseStack.last().pose().set(before).translate(at).rotate(turn);
        poseStack.last().normal().set(normals).rotate(turn);
        placed = player;
        placedPartial = partial;
        IN_WORLD.translation(at).rotate(turn).mul(MODEL);
        Vector3f ahead = turn.transform(new Vector3f(0, 0, -1));
        facing = (float) Math.atan2(-ahead.x, ahead.z);
        turnedBy = (float) Math.toRadians(bodyYaw) - facing;
    }

    /** The way it faces, without a jump where another movement begins. */
    private static double faced(State state, Playing.Now now, double time, double toward) {
        Playing.Now last = state.yawOf;
        if (last == null) {
            state.yawOff = 0;
        } else if (last.kind() != now.kind() || last.run().action() != now.run().action()) {
            state.yawOff = Mth.wrapDegrees(state.yaw - toward);
            state.yawSince = time;
        }
        double left = Math.clamp(1 - (time - state.yawSince) / TURN, 0.0, 1.0);
        double yaw = toward + state.yawOff * left * left * (3 - 2 * left);
        state.yaw = yaw;
        state.yawOf = now.weight() > 0 ? now : null;
        return yaw;
    }

    // The body drawn last. The items in its hands are drawn right after it.
    @Nullable private static LivingEntity drawn;
    private static Stance stance;
    private static float amount;
    private static float slide;
    private static boolean pair;
    private static boolean plate;

    static void forget() {
        drawn = null;
    }

    /** Whether the items of this body are held by a move. */
    static boolean holds(LivingEntity entity) {
        return drawn == entity;
    }

    /**
     * After every other pose of a weapon.
     *
     * @param blade where the weapons point now, main hand first: how to turn them
     * @param look how far the player looks to the right of their body, in radians
     * @param down how far they look down
     * @return whether it changed anything
     */
    static boolean pose(
            PlayerModel<?> model,
            Player player,
            Quaternionf[] blade,
            float look,
            float down,
            float about) {
        State state = state(player);
        // What the model is told of the time is only roughly right.
        float partial = placed == player ? placedPartial : about;
        double time = time(state, partial);
        Playing.Now now = state == null ? null : state.playing.at(time);
        var guard = PlayerPoses.guardFrame(player, partial);
        if (guard == null && (now == null || now.weight() <= 0)) {
            return false;
        }
        if (placed != player) {
            // Another mod draws the player its own way.
            IN_WORLD.rotationY((float) Math.toRadians(180 - player.yBodyRot)).mul(MODEL);
            facing = (float) Math.toRadians(player.yBodyRot);
            turnedBy = 0;
            paper = true;
        }
        int side = Bodies.side(player);
        boolean slim = Bodies.slim(player);
        ModelPart main = side > 0 ? model.rightArm : model.leftArm;
        ModelPart other = side > 0 ? model.leftArm : model.rightArm;
        ModelPart mainLeg = side > 0 ? model.rightLeg : model.leftLeg;
        ModelPart otherLeg = side > 0 ? model.leftLeg : model.rightLeg;
        float aside = slim ? 0.5F : 1;
        Limb near = limb(mainLeg);
        Limb far = limb(otherLeg);
        Limb trunk = limb(model.body);
        Stance base =
                new Stance(
                        new Vector3f(near.at()).lerp(far.at(), 0.5F),
                        trunk.end(),
                        trunk.turn(),
                        ThirdPerson.turned(model.head),
                        Stance.hand(limb(main), -side * aside, blade[0]),
                        Stance.hand(limb(other), side * aside, blade[1]),
                        Stance.foot(near),
                        Stance.foot(far));
        slide = 0;
        plate = guard != null && guard.shield();
        if (guard != null) {
            Stance pose = guard.body(side < 0).looking(Math.clamp(down, -.26F, .26F));
            pose =
                    pose.on(
                            pose.hips(),
                            pose.pelvis(),
                            new Quaternionf().rotationYXZ(look, down, 0).mul(pose.head()));
            base = base.mix(pose, guard.weight(), guard.weight());
            if (now == null || now.weight() <= 0) {
                var result = base.solve(side, slim, plate, 0, 0);
                into(model.head, new Limb(result.neck(), result.head(), Bend.NONE), 1);
                into(model.body, new Limb(result.neck(), result.chest(), result.waist()), 1);
                into(main, result.main(), 1);
                into(other, result.other(), 1);
                into(mainLeg, result.mainLeg(), 1);
                into(otherLeg, result.otherLeg(), 1);
                drawn = player;
                stance = base;
                pair = plate;
                amount = guard.weight();
                return true;
            }
        }
        Run run = now.run();
        boolean armed = run.plan().track(run.node(), Graph.Side.OFF.track()) != null;
        boolean rides = player.isPassenger();
        Stance drawing = drawing(player, state, now, base, side, armed, look, down, partial, time);
        boolean running = now.kind() == Playing.Kind.RUNS;
        Clip clip = run.plan().profile().version() == 2 ? Clips.get(run.part().clip()) : null;
        boolean exact = run.dodge() != null && run.dodge().drawn() && clip != null;
        Support support =
                !exact
                                && clip != null
                                && !paper
                                && !rides
                                && now.kind() != Playing.Kind.HELD
                                && Math.abs(player.getScale() - 1) < .01
                        ? ThirdPerson.support(run, clip)
                        : null;
        if (support != null) {
            var shift = Drawing.place(support, clip, now.tick(), run.ask().mirrored());
            drawing =
                    drawing.on(
                                    new Vector3f(drawing.hips()).add(shift),
                                    drawing.pelvis(),
                                    drawing.head())
                            .feet(
                                    drawing.mainFoot().moved(shift.x, shift.y, shift.z),
                                    drawing.otherFoot().moved(shift.x, shift.y, shift.z));
        }
        boolean locked = running && support != null && now.locksHands(time);
        // Approach the same socket that will be locked at the end of the load.
        if (running && support != null && now.change() != 0 && !locked) {
            Seen seen = ClientRuns.of(player.getId());
            if (seen != null) {
                Vec3 origin = player.getPosition(partial).add(offset(player));
                drawing =
                        sockets(
                                drawing,
                                seen,
                                now,
                                time,
                                support,
                                origin,
                                new Matrix4f(IN_WORLD).invert());
            }
        }
        boolean planted = support != null && running && !support.art().freeFeet(now.tick());
        Inertia.Shift<Stance> blend = planted ? Stance::caught : Stance::mended;
        boolean symmetric = Drawing.halfTurn(support);
        if (symmetric) {
            blend = (at, from, to, leftOver) -> at.catchHaft(from, to, leftOver, planted);
        }
        if (run.part().pass().isPresent()) {
            blend =
                    symmetric
                            ? (at, from, to, leftOver) ->
                                    intoPass(at, from.nearHaft(to), to, leftOver)
                            : MovePoses::intoPass;
        }
        Overlap overlap = clip != null && now.kind() != Playing.Kind.HELD ? Overlap.of(run) : null;
        // Feed the incoming spring through the same join as the outgoing, constrained pose.
        boolean joining = running && !locked && now.change() != 0 && now.weight() == 1;
        if (joining && overlap != null)
            drawing =
                    overlap.body(
                            run, clip, now.tick(), 1, drawing, player.getOffhandItem().isEmpty());
        Stance shown = state.body.at(now.change(), time, state.playing.blendEnd(), drawing, blend);
        float how = (float) now.weight();
        float legs = rides ? 0 : how;
        Stance all = base.mix(symmetric && how < 1 ? shown.nearHaft(base) : shown, how, legs);
        int mainEdge = 0, otherEdge = 0;
        boolean shared = false;
        if (support != null) {
            Vec3 origin = player.getPosition(partial).add(offset(player));
            Matrix4f back = new Matrix4f(IN_WORLD).invert();
            Stand accepted = stand(state, partial);
            Predicate<Vec3> floor =
                    point ->
                            player.onGround()
                                    && player.level()
                                            .getBlockCollisions(
                                                    player,
                                                    new AABB(point, point).inflate(.025, .06, .025))
                                            .iterator()
                                            .hasNext();
            boolean mirror = run.ask().mirrored();
            if (running
                    && support.art().cosmetic().containsKey("world_feet")
                    && (state.plantStart != run.start() || state.plantAction != run.action())) {
                state.left.clear();
                state.right.clear();
                state.plantStart = run.start();
                state.plantAction = run.action();
            }
            if (!running) {
                all =
                        all.feet(
                                state.right.keep(origin, back, floor, all.mainFoot()),
                                state.left.keep(origin, back, floor, all.otherFoot()));
            } else {
                all =
                        all.feet(
                                state.right.place(
                                        support,
                                        "right",
                                        now.tick(),
                                        mirror,
                                        accepted,
                                        origin,
                                        back,
                                        floor,
                                        all.mainFoot()),
                                state.left.place(
                                        support,
                                        "left",
                                        now.tick(),
                                        mirror,
                                        accepted,
                                        origin,
                                        back,
                                        floor,
                                        all.otherFoot()));
            }
            mainEdge = state.right.edge();
            otherEdge = state.left.edge();
            Seen seen = ClientRuns.of(player.getId());
            Vec3 correction =
                    running && seen != null
                            ? state.haft.correction(support.art(), seen, now, time)
                            : null;
            if (correction == null) {
                state.haft.clear();
            } else {
                locked = true;
                origin = origin.subtract(correction);
            }
            if (locked && seen != null) {
                shared = support.art().sockets().containsKey(Graph.Side.OFF);
                all = sockets(all, seen, now, time, support, origin, back);
            }
        } else if (!paper) {
            state.haft.clear();
            state.right.clear();
            state.left.clear();
        }
        if (!joining && overlap != null)
            all = overlap.body(run, clip, now.tick(), how, all, player.getOffhandItem().isEmpty());
        if (running && overlap != null && support != null) {
            WeaponPin pin = overlap.pin();
            if (pin != null && run.track("main") != null) {
                var hit = contact(player, state, run, pin, time);
                if (hit != null && hit.stand() != null && pin.amount(hit, time) > 0) {
                    float shift = Drawing.slide(run.track("main_grip"), now.tick());
                    all =
                            all.hands(
                                    hit.anchor(
                                            all.main(),
                                            player.getPosition(partial).add(offset(player)),
                                            new Matrix4f(IN_WORLD).invert(),
                                            shift,
                                            pin.amount(hit, time)),
                                    all.other());
                    locked = true;
                }
            }
            var off = support.art().sockets().get(Graph.Side.OFF);
            if (off != null && off.track().equals("main") && how == 1) {
                all = WeaponPin.grip(all, support, now.tick(), run.ask().mirrored());
                shared = true;
                locked = true;
            }
        }
        if (exact && running) {
            how = 1;
            all = drawing;
        }
        if (!paper && how == 1) state.body.shown(time, all);
        Stance.Solved solved =
                exact && running
                        ? Drawing.joints(clip, now.tick(), run.ask().mirrored())
                        : all.solve(side, slim, armed || shared, mainEdge, otherEdge);
        // The foot solver can replace the new clip's anchor in a single frame.
        // Carry the actual joint rotations through that change too.
        if (!paper) {
            var continued =
                    state.joints.at(
                            now.change(),
                            time,
                            state.playing.blendEnd(),
                            solved,
                            Stance.Solved::shifted);
            if (locked || exact) state.joints.shown(time, solved);
            else solved = continued;
        }
        if (support != null) {
            state.right.solved(solved.mainLeg());
            state.left.solved(solved.otherLeg());
        }
        // Early on, what little the two ways of building a body differ by fades in as well.
        float built = Math.min(1, 4 * how);
        into(model.head, new Limb(solved.neck(), solved.head(), Bend.NONE), built);
        into(model.body, new Limb(solved.neck(), solved.chest(), solved.waist()), built);
        into(main, solved.main(), locked ? 1 : built);
        if (clip != null
                && support != null
                && !armed
                && !shared
                && support.art().cosmetic().containsKey("balance_arm")) {
            // The shoulder follows the solved trunk. Reaching back to the drawn fist would
            // cock the empty elbow again. An occupied hand keeps its item pose.
            Limb arm = limb(other);
            if (player.getOffhandItem().isEmpty()) {
                boolean mirrored = run.ask().mirrored();
                Limb free = Drawing.balance(clip, now.tick(), mirrored, aside);
                if (overlap != null)
                    free =
                            overlap.balance(
                                    now.tick(),
                                    free,
                                    t -> Drawing.balance(clip, t, mirrored, aside));
                Limb mixed =
                        state.balance.at(
                                now.change(),
                                time,
                                state.playing.blendEnd(),
                                free,
                                Stance.Solved::shiftArm);
                arm = arm.mix(mixed, how);
            }
            into(other, new Limb(solved.other().at(), arm.turn(), arm.bend()), built);
        } else {
            into(other, solved.other(), shared ? 1 : built);
        }
        if (!rides || solved.hips().distance(all.hips()) > 0.01F) {
            // A leg that was straight would snap at the knee as soon as the hips sink a little.
            into(mainLeg, solved.mainLeg(), running && mainEdge != 0 ? 1 : how);
            into(otherLeg, solved.otherLeg(), running && otherEdge != 0 ? 1 : how);
        }
        drawn = player;
        stance = all;
        amount = locked ? 1 : how;
        slide = Drawing.slide(run.track("main_grip"), now.tick()) / .9375F;
        pair = armed;
        return true;
    }

    private static Stance sockets(
            Stance pose,
            Seen seen,
            Playing.Now now,
            double time,
            Support support,
            Vec3 origin,
            Matrix4f back) {
        var sockets = support.art().sockets();
        return pose.hands(
                Drawing.place(
                        seen, now, time, sockets.get(Graph.Side.MAIN), pose.main(), origin, back),
                Drawing.place(
                        seen, now, time, sockets.get(Graph.Side.OFF), pose.other(), origin, back));
    }

    /** Lift the leading foot when the previous cut left it behind the player. */
    private static Stance intoPass(Stance now, Stance from, Stance to, float left) {
        Stance pose = now.mended(from, to, left);
        float stride = from.otherFoot().sole().z - to.otherFoot().sole().z;
        float lift = Math.clamp((stride - 2) / 3, 0, 2) * 4 * left * (1 - left);
        return lift > 0 ? pose.feet(pose.mainFoot(), pose.otherFoot().moved(0, -lift, 0)) : pose;
    }

    /** The move's own stance, with fists and weapons on their path. */
    private static Stance drawing(
            Player player,
            State state,
            Playing.Now now,
            Stance base,
            int side,
            boolean armed,
            float look,
            float down,
            float partial,
            double time) {
        Run run = now.run();
        boolean mirrored = run.ask().mirrored();
        Clip clip = Clips.get(run.part().clip());
        boolean runs = now.kind() == Playing.Kind.RUNS;
        double tilt = run.part().tilt();
        double pitch = runs ? stand(state, partial).pitch() : player.getViewXRot(partial);
        float tilted = (float) Math.toRadians(Math.clamp(pitch, -tilt, tilt));
        Vector3f feet = new Matrix4f(IN_WORLD).invert().transformPosition(under(player));
        // How far the ground is from where the model has it: up for someone who sneaks.
        float ground = runs && run.dodge() != null ? 0 : feet.y - FLOOR;
        boolean rides = player.isPassenger();
        Stance shown;
        if (clip != null) {
            shown = Drawing.body(clip, run.plan(), run.node(), now.tick(), mirrored);
            if (run.dodge() != null && run.dodge().drawn()) return shown;
            float walk = runs && run.dodge() != null ? 0 : walk(state, partial);
            shown =
                    shown.looking(tilted)
                            .moved(0, rides ? 0 : ground, 0)
                            .feet(
                                    shown.mainFoot().moved(0, ground, 0).mix(base.mainFoot(), walk),
                                    shown.otherFoot()
                                            .moved(0, ground, 0)
                                            .mix(base.otherFoot(), walk));
            if (player.isCrouching()) {
                shown = shown.sunk(1.5F).leaning(0.1F);
            }
        } else {
            Stance held =
                    Drawing.held(base, run.plan(), run.node(), now.tick(), mirrored)
                            .looking(tilted)
                            .moved(0, ground, 0);
            shown = base.hands(held.main(), armed ? held.other() : base.other());
        }
        Quaternionf head =
                new Quaternionf().rotationYXZ(Math.clamp(look + turnedBy, -1.3F, 1.3F), down, 0);
        if (clip != null) {
            head.mul(shown.head());
        }
        if (rides) {
            if (runs && !paper) {
                float off = (float) Math.toRadians(stand(state, partial).yaw()) - facing;
                off = (float) Math.IEEEremainder(off, 2 * Math.PI);
                shown = shown.around(Math.clamp(off, -1.4F, 1.4F));
            }
            shown = shown.on(base.hips(), base.pelvis(), head);
        } else {
            shown = shown.on(shown.hips(), shown.pelvis(), head);
        }
        if (runs && !paper && Math.abs(player.getScale() - 1) < 0.01) {
            Seen seen = ClientRuns.of(player.getId());
            if (seen != null) {
                // Where the body was at the moment that is shown.
                float behind = (float) (ClientRuns.now() - 1 + partial - time);
                Vec3 from = player.getPosition(partial - behind).add(offset(player));
                shown =
                        shown.hands(
                                there(seen, now, Graph.Side.MAIN, shown.main(), from, time),
                                there(seen, now, Graph.Side.OFF, shown.other(), from, time));
            }
        }
        return clip == null ? shown.carrying(side, armed) : shown;
    }

    /** Someone who sneaks is drawn a little lower. */
    private static Vec3 offset(Player player) {
        return player.isCrouching() ? new Vec3(0, -0.125 * player.getScale(), 0) : Vec3.ZERO;
    }

    private static Vector3f under(Player player) {
        return new Vector3f(0, player.isCrouching() ? 0.125F : 0, 0);
    }

    /** Where the path has a hand in the world, as the model of this body counts. */
    private static Stance.Hand there(
            Seen seen, Playing.Now now, Graph.Side side, Stance.Hand hand, Vec3 from, double time) {
        Run run = now.run();
        double sample = now.sample(time);
        String track = side.track();
        Vec3 grip = seen.at(run, track, Vec3.ZERO, time, sample);
        Vec3 along = seen.at(run, track, new Vec3(0, 0, 1), time, sample);
        double roll =
                side == Graph.Side.MAIN ? Drawing.roll(run.track("main_roll"), now.tick()) : 0;
        Vec3 edge = seen.at(run, track, new Vec3(-Math.sin(roll), Math.cos(roll), 0), time, sample);
        if (grip == null || along == null || edge == null) {
            return hand;
        }
        if (side == Graph.Side.MAIN) {
            float shift = Drawing.slide(run.track("main_grip"), now.tick());
            if (shift != 0) {
                Vec3 offset = along.subtract(grip).scale(shift);
                grip = grip.add(offset);
                along = along.add(offset);
                edge = edge.add(offset);
            }
        }
        Matrix4f back = new Matrix4f(IN_WORLD).invert();
        return hand.holding(
                back.transformPosition(grip.subtract(from).toVector3f()),
                Stance.turned(
                        back.transformDirection(along.subtract(grip).toVector3f()),
                        back.transformDirection(edge.subtract(grip).toVector3f())));
    }

    /** Bends included: a knee that is bent already doesn't straighten first. */
    private static void into(ModelPart part, Limb to, float how) {
        ThirdPerson.place(part, limb(part).mix(to, how), 1);
    }

    private static Limb limb(ModelPart part) {
        return new Limb(
                new Vector3f(part.x, part.y, part.z), ThirdPerson.turned(part), Bending.of(part));
    }

    /**
     * Before an item in a hand is drawn, after the hand was found: puts it on its path.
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
            MultiBufferSource buffers,
            Matrix4f usual) {
        boolean main = arm == player.getMainArm();
        if (!main && !pair) {
            // A torch or a shield goes with the hand as always.
            poseStack.mulPose(usual);
            return;
        }
        boolean left = arm == HumanoidArm.LEFT;
        ModelPart part = left ? model.leftArm : model.rightArm;
        Quaternionf hand = ThirdPerson.hand(part).conjugate();
        ItemGrip item = ItemGrip.of(player, stack, context, left);
        if (plate && !main) item = OwnMoves.shieldGrip(item);
        Stance.Hand held = main ? stance.main() : stance.other();
        Quaternionf turn = item.turn(hand.transform(held.blade()), hand.transform(held.flat()));
        Vector3f usually = usual.transformPosition(new Vector3f(item.grip()));
        Vector3f grip = usually.lerp(ThirdPerson.FIST, amount);
        if (main && slide != 0) grip.fma(-slide * amount, hand.transform(held.blade()));
        Vector3f at = grip.sub(turn.transform(new Vector3f(item.grip())));
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(turn);
    }

    /** Whether a hand's weapon is on a way of its own now. */
    public static boolean isLoose(Player player, boolean main) {
        State state = state(player);
        Seen seen = ClientRuns.of(player.getId());
        if (state == null || seen == null) {
            return false;
        }
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return loose(state, time(state, partial), main ? Graph.Side.MAIN : Graph.Side.OFF) != null;
    }

    /** The sample in which a hand's weapon is loose, or null. */
    @Nullable
    private static Playing.Now loose(State state, double time, Graph.Side side) {
        Playing.Now now = state.playing.at(time);
        if (now == null || now.kind() != Playing.Kind.RUNS || now.run().held()) {
            return null;
        }
        Run run = now.run();
        double tick = now.tick() - run.part().from();
        return run.part()
                        .thrown()
                        .filter(thrown ->
                                thrown.hand() == side
                                        && tick >= thrown.leave()
                                        && tick < thrown.back())
                        .isPresent()
                ? now
                : null;
    }

    /** Weapons out of their hands are drawn in the world, for both views alike. */
    private static void loose(WorldRenderContext context) {
        if (PLAYERS.isEmpty() || context.consumers() == null) {
            return;
        }
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
        for (Map.Entry<Integer, State> one : PLAYERS.entrySet()) {
            Seen seen = ClientRuns.of(one.getKey());
            if (seen == null || !(context.world().getEntity(one.getKey()) instanceof Player p)) {
                continue;
            }
            for (Graph.Side side : Graph.Side.values()) {
                double time = time(one.getValue(), partial);
                Playing.Now now = loose(one.getValue(), time, side);
                ItemStack stack =
                        side == Graph.Side.MAIN ? p.getMainHandItem() : p.getOffhandItem();
                if (now != null && !stack.isEmpty()) {
                    loose(context, p, stack, side, seen, now, time);
                }
            }
        }
    }

    private static void loose(
            WorldRenderContext context,
            Player player,
            ItemStack stack,
            Graph.Side side,
            Seen seen,
            Playing.Now now,
            double time) {
        String track = now.run().part().thrown().orElseThrow().track();
        double sample = now.sample(time);
        Vec3 grip = seen.at(now.run(), track, Vec3.ZERO, time, sample);
        Vec3 along = seen.at(now.run(), track, new Vec3(0, 0, 1), time, sample);
        Vec3 edge = seen.at(now.run(), track, new Vec3(0, 1, 0), time, sample);
        if (grip == null || along == null || edge == null) {
            return;
        }
        Quaternionf weapon =
                Stance.turned(along.subtract(grip).toVector3f(), edge.subtract(grip).toVector3f());
        boolean left = (player.getMainArm() == HumanoidArm.LEFT) == (side == Graph.Side.MAIN);
        ItemDisplayContext hand =
                left
                        ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                        : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        ItemGrip item = ItemGrip.of(player, stack, hand, left);
        PoseStack poseStack = new PoseStack();
        Vec3 at = grip.subtract(context.camera().getPosition());
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(
                item.turn(
                        weapon.transform(new Vector3f(0, 0, 1)),
                        weapon.transform(new Vector3f(1, 0, 0))));
        float size = 0.9375F * player.getScale();
        poseStack.scale(size, size, size);
        poseStack.translate(-item.grip().x, -item.grip().y, -item.grip().z);
        Minecraft.getInstance()
                .gameRenderer
                .itemInHandRenderer
                .renderItem(
                        player,
                        stack,
                        hand,
                        left,
                        poseStack,
                        context.consumers(),
                        LevelRenderer.getLightColor(context.world(), BlockPos.containing(grip)));
    }

    /** How a weapon in a hand is turned in the model, as everything else has it. */
    static Quaternionf usual(ModelPart arm, ItemGrip item) {
        Quaternionf hand = ThirdPerson.hand(arm);
        return weapon(
                hand.transform(new Vector3f(item.blade())),
                hand.transform(new Vector3f(item.face())));
    }

    static Quaternionf weapon(Vector3f blade, Vector3f flat) {
        return Stance.turned(blade, new Vector3f(blade).cross(flat));
    }
}
