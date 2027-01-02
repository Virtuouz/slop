package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.anchor.AnchorLinks;
import io.github.virtuouz.slop.combat.client.effect.MoveTrails;
import io.github.virtuouz.slop.combat.client.effect.Picture;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.clip.DrawnMotion;
import io.github.virtuouz.slop.combat.impl.clip.HaftPlant;
import io.github.virtuouz.slop.combat.impl.clip.Halt;
import io.github.virtuouz.slop.combat.impl.clip.Playing;
import io.github.virtuouz.slop.combat.impl.clip.Ready;
import io.github.virtuouz.slop.combat.impl.clip.SupportBake;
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
import io.github.virtuouz.slop.combat.impl.move.travel.HammerApproach;
import io.github.virtuouz.slop.combat.impl.move.travel.HammerStep;
import io.github.virtuouz.slop.combat.impl.move.travel.Stride;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Inertia;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.combat.impl.weapon.Wounds;
import io.github.virtuouz.slop.combat.impl.weapon.lance.Lance;
import io.github.virtuouz.slop.combat.impl.weapon.spear.SpearJoin;
import io.github.virtuouz.slop.combat.impl.weapon.ultra.GreatswordPose;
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

    /** Optional world-space guard supplied by the playable stand. */
    public interface GuardPose {
        @Nullable
        Stance sample(Player player, float partial);
    }

    public static GuardPose guardPose = (player, partial) -> null;

    /** Clip actually drawn, including hit stop and prediction corrections. */
    @Nullable
    public static Playing.Now rendered(Player player) {
        var current = state(player);
        return current == null ? null : current.rendered;
    }

    /** Time after pickup correction, shared by the rendered joints and the free line. */
    public static double drawnTick(Player player) {
        var current = state(player);
        return current == null ? 0 : current.drawnTick;
    }

    /** Active toe (-2) or heel (+2) on the pose actually shown, including dash variants. */
    public static int plantedEdge(Player player, boolean main) {
        var current = state(player);
        if (current == null) return 0;
        if (current.motion != null) return current.motion.edge(main);
        return (main ? current.right : current.left).edge();
    }

    private static final Map<Player, SpearJoin> SPEARS = new java.util.WeakHashMap<>();
    private static final Map<Player, DrawnMotion> MOTION = new java.util.WeakHashMap<>();

    private static final Map<Player, Inertia<Quaternionf>> FACING = new java.util.WeakHashMap<>();
    private static final Map<Player, Inertia<Vec3>> TRAVEL = new java.util.WeakHashMap<>();
    private static Player guarding;
    private static float guardPartial;

    /** Save the same shoulder as the authoritative hook, before remote movement catches up. */
    public static void hooked(Player player, LivingEntity victim, int action) {
        var state = state(player);
        if (state == null) return;
        var normal = player.position().subtract(victim.position()).multiply(1, 0, 1).normalize();
        state.shoulder = victim.position().add(normal.scale(.44 + victim.getBbWidth() / 2));
        state.hookAction = action;
        state.caught = true;
    }

    static final class State {
        @Nullable private Playing.Now rendered;
        final Playing playing =
                new Playing(
                        MovePoses::blendLimit,
                        run -> run.plan().profile().version() != 2 && authored(run));
        Stand before;
        Stand now;
        @Nullable DrawnMotion motion;
        Vec3 pictureFeet;
        Vec3 braceOrigin;
        Quaternionf pickupHand;
        DrawnMotion.Pickup pickup;
        double pickupStart = Double.NaN;
        double braceStart = Double.NaN;
        Vec3 shoulder;
        int hookAction;
        boolean caught;
        final Vec3[] history = new Vec3[6];
        Inertia<Vec3> travel;
        final boolean[] grounded = new boolean[6];
        Vec3 sampled;
        boolean airborne;
        int boundary;
        int change;
        double settle;
        boolean releasing;
        double weight;
        double delay;

        double drawnTick;
        double pictureTime = Double.NEGATIVE_INFINITY;
        final Stand[] headings = new Stand[history.length + 3];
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
            java.util.Arrays.fill(history, stand.feet());
            java.util.Arrays.fill(headings, stand);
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
        System.arraycopy(state.history, 0, state.history, 1, state.history.length - 1);
        state.history[0] = player.getPosition(0);
        System.arraycopy(state.grounded, 0, state.grounded, 1, state.grounded.length - 1);
        state.grounded[0] = player.onGround();
        System.arraycopy(state.headings, 0, state.headings, 1, state.headings.length - 1);
        state.headings[0] = state.before;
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
    private static double firstContact(Run run) {
        return DrawnMotion.contact(run.plan().id().toString(), run.node());
    }

    private static double blendLimit(Run run) {
        double contact = firstContact(run);
        if (Double.isFinite(contact)) return contact;
        if (run.dodge() != null && run.dodge().drawn()) return 0;
        var rules = run.plan().profile().rules();
        if (rules.isEmpty()) return Double.POSITIVE_INFINITY;
        Clip clip = Clips.get(run.part().clip());
        Support support = clip == null ? null : ThirdPerson.support(run, clip);
        Double end = support == null ? null : support.art().cosmetic().get("blend_end");
        boolean contextual = !rules.get().binding().stance().rows().isEmpty();
        if (end == null) return contextual ? Playing.INTO : Double.POSITIVE_INFINITY;
        // The remaining jump can compress two authored ticks into half a game tick.
        // Give the guard time to turn, still capped by Playing at the first strike.
        if (authored(run)) return Playing.INTO;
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
        if (io.github.virtuouz.slop.combat.client.effect.DartLine.equipped(player)) {
            release(player);
            return;
        }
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

    static boolean wounded(Player player, float partial) {
        long recovery = Wounds.view(player).recovery();
        return Wounds.weight(player, partial) > 0
                || recovery > 0 && player.level().getGameTime() < recovery + 3;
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
        double now = ClientRuns.now() - 1.0 + partial;
        return state == null || !LAYERS.stops() ? now : now - state.halt.behind(now);
    }

    /** The weapon hit something now, by a message that doesn't say when. */
    static void bite(Player player, float partial, double amount) {
        State state = state(player);
        if (state != null) {
            state.halt.bite(ClientRuns.now() - 1.0 + partial, amount);
        }
    }

    /**
     * What the weapon hit holds it for a moment. Nothing else waits, least of all the server. The
     * server is a little ahead of the picture, so the blade first goes on until it is there.
     *
     * @param at when it hit, in ticks since the start of the node, as the server's message says
     * @param amount duration in game ticks
     */
    private static void contact(Player player, double at, double amount) {
        State state = state(player);
        Seen seen = ClientRuns.of(player.getId());
        if (state != null && seen != null) {
            float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            double now = ClientRuns.now() - 1.0 + partial;
            Overlap overlap = Overlap.of(seen.run());
            if (overlap != null && overlap.pin() != null) return;
            double start = Math.max(now, seen.run().start() + at + INSIDE);
            if (authored(seen.run())
                    || io.github.virtuouz.slop.combat.impl.move.engine.Rules.trial(seen.run()))
                state.halt.hold(start, amount);
            else state.halt.bite(start, amount / Halt.STANDS);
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
    static final Matrix4f IN_WORLD = new Matrix4f();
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
        guarding = null;
        State state = state(player);
        double time = time(state, partial);
        Playing.Now now = state == null ? null : state.playing.at(time);
        // The pose pass still draws guard at zero weight. Starting travel a
        // draw earlier would cancel vanilla's crouch offset twice and record
        // that displacement as the velocity of the incoming strike.
        if (now == null
                || now.weight() <= 0 && authored(now.run())
                || SwingPose.finishing(player, partial)) {
            if (LAYERS.joins() && !player.isPassenger()) {
                var guard =
                        new Matrix4f(before)
                                .invert()
                                .mul(poseStack.last().pose())
                                .getUnnormalizedRotation(new Quaternionf());
                FACING.computeIfAbsent(player, k -> new Inertia<>(Stance::mended))
                        .at(0, time, time, guard, Stance::mended);
            }
            if (WaitingPose.blendsStride(player))
                IN_WORLD.set(before).invert().mul(poseStack.last().pose()).mul(MODEL);
            guarding = player;
            guardPartial = partial;
            return;
        }
        Matrix4f usual = new Matrix4f(before).invert().mul(poseStack.last().pose());
        paper = player.yBodyRot != state.bodyYaw;
        boolean trial = authored(now.run()) && !paper && !player.isPassenger();
        // A late contact can ask for an instant already drawn. Playing keeps its
        // last sample in that case. Keep travel and steering on that instant too.
        boolean frozen = trial && state.pictureFeet != null && time <= state.pictureTime + 1e-6;
        if (trial) {
            time = state.pictureTime = Math.max(state.pictureTime, time);
            state.delay = ClientRuns.now() - 1.0 + partial - time;
        }
        float sample = trial ? (float) (time - (ClientRuns.now() - 1)) : partial;
        // A stop can leave the picture several server ticks behind. Sample
        // the same interval as travel instead of extrapolating the last turn.
        int age = Math.min(state.history.length - 2, Math.max(0, (int) Math.ceil(-sample)));
        double u = Math.clamp(sample + age, 0, 1);
        double toward =
                switch (now.kind()) {
                    case RUNS ->
                            age == 0
                                    ? stand(state, sample).yaw()
                                    : state.headings[age - 1]
                                            .toward(
                                                    age == 1
                                                            ? state.before
                                                            : state.headings[age - 2],
                                                    u)
                                            .yaw();
                    case HELD -> player.getViewYRot(partial);
                    case RESTS -> bodyYaw;
                };
        double requested = toward;
        if (trial
                && now.kind() == Playing.Kind.RUNS
                && LAYERS.joins()
                && (Clips.get(now.run().part().clip()).take() != null || poleTracks(now.run()))) {
            // Turn once across the five picture intervals of a pickup. Unwrap
            // each interval locally so heading changes can cross the yaw seam.
            double newer = toward;
            for (int i = 0; i < 4; i++) {
                int j = age + i;
                var next = j == 0 ? state.before : state.headings[j - 1];
                double older = state.headings[j].toward(next, u).yaw();
                requested += Mth.wrapDegrees(older - newer) * (4 - i) / 5;
                newer = older;
            }
        }
        if (player.isPassenger() || paper) {
            // Somebody who rides turns above the hips only.
            toward = bodyYaw;
        } else {
            toward = frozen ? state.yaw : faced(state, now, time, toward);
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
        if (trial) {
            if (!frozen) {
                boolean release = how < state.weight || state.releasing && how == state.weight;
                boolean first = state.pictureFeet == null;
                if (first || state.change != now.change() || release != state.releasing) {
                    state.change = now.change();
                    state.releasing = release;
                    state.boundary++;
                    if (!release) state.airborne = !state.grounded[age];
                    state.settle =
                            time
                                    + (release
                                            ? 3
                                            : DrawnMotion.remaining(
                                                    firstContact(now.run()),
                                                    now.tick() - now.run().part().from(),
                                                    first ? 5 : 4));
                }
                state.weight = how;
                if (first)
                    state.travel =
                            TRAVEL.computeIfAbsent(player, k -> new Inertia<>(MovePoses::shift));
                Vec3 start = age == 0 ? player.getPosition(0) : state.history[age];
                Vec3 goal = age == 0 ? player.getPosition(1) : state.history[age - 1];
                Vec3 prior = state.history[age + 1];
                Vec3 step = goal.subtract(start);
                Vec3 velocity = start.subtract(prior);
                if (state.grounded[age + 1]) velocity = new Vec3(velocity.x, 0, velocity.z);
                // Hermite travel. Use the incoming velocity at the knot and
                // land with no downward velocity, even on a delayed picture.
                Vec3 feet =
                        start.lerp(goal, u)
                                .add(velocity.subtract(step).scale(u * (1 - u) * (1 - u)));
                if (state.grounded[age]) feet = feet.add(0, step.y * u * u * (1 - u), 0);
                if (Clips.get(now.run().part().clip()).take() != null
                        && !now.run().step().isEmpty()
                        && !Lance.drawnClock(now.run().part().clip())) {
                    Vec3 path;
                    if (state.airborne) {
                        Vec3 older = state.history[Math.min(age + 2, state.history.length - 1)];
                        path = DrawnMotion.flightArc(older, prior, start, goal, u);
                    } else {
                        path = DrawnMotion.travelArc(start, velocity, step, u);
                    }
                    feet = feet.lerp(new Vec3(path.x, feet.y, path.z), state.releasing ? how : 1);
                }
                var run = now.run();
                var support =
                        run.plan().profile().version() != 2
                                ? null
                                : ThirdPerson.support(run, Clips.get(run.part().clip()));
                if (support != null) {
                    var clip = Clips.get(run.part().clip());
                    var motion = MOTION.computeIfAbsent(player, k -> new DrawnMotion(LAYERS));
                    Vec3 detail;
                    if (state.airborne && clip.take() != null) {
                        // The guard already carries the initial velocity. Hand over
                        // the root detail at the same rate as the incoming body.
                        double t = Math.clamp(1 - (state.settle - time) / 5, 0, 1);
                        if (state.releasing) t = 1;
                        detail =
                                motion.flightDetail(clip, now.tick(), run.ask().mirrored())
                                        .scale(t * t * (3 - 2 * t));
                    } else {
                        detail = motion.travel(support, now.tick(), run.ask().mirrored());
                    }
                    feet = feet.add(detail.yRot((float) -Math.toRadians(toward)).scale(how));
                }
                double phase = now.tick() - run.part().from();
                double fixed = DrawnMotion.brace(run.plan().id().toString(), run.node(), phase);
                if (fixed > 0 && !release) {
                    if (state.braceStart != run.start()) {
                        state.braceStart = run.start();
                        // A contact on entry can follow a falling run. Its last
                        // fractional picture is still above the new support.
                        state.braceOrigin =
                                state.pictureFeet == null || firstContact(run) <= 1
                                        ? start
                                        : state.pictureFeet;
                    }
                    var delta = run.stepped(run.time(phase)).yRot((float) -Math.toRadians(toward));
                    // On approach the displayed root is still coming from the
                    // last interval. Pay the residual by contact, never in advance.
                    fixed *= DrawnMotion.engage(firstContact(run), phase);
                    var goalFeet = state.braceOrigin.add(delta);
                    // Never draw through a blocked exit or across a hard correction.
                    feet =
                            feet.lerp(
                                    goalFeet,
                                    fixed * DrawnMotion.correction(goalFeet.distanceTo(feet)));
                }
                state.sampled = feet;
                state.pictureFeet =
                        state.travel.at(state.boundary, time, state.settle, feet, MovePoses::shift);
            }
            if (now.run().node().equals("special")
                    && now.run().plan().id().getPath().equals("dagger/special")
                    && now.tick() >= 7
                    && now.tick() < 28) {
                // Aim the leap once. Only a confirmed contact keeps the arm posted.
                if (state.shoulder == null || state.hookAction != now.run().action()) {
                    var forward = new Vec3(0, 0, 1).yRot((float) -Math.toRadians(toward));
                    var target =
                            player
                                    .level()
                                    .getEntitiesOfClass(
                                            LivingEntity.class,
                                            player.getBoundingBox().inflate(1.65),
                                            e ->
                                                    e != player
                                                            && e.isAlive()
                                                            && forward.dot(
                                                                            e.position()
                                                                                    .subtract(
                                                                                            player
                                                                                                    .position()))
                                                                    > 0
                                                            && player.hasLineOfSight(e)
                                                            && !player.isAlliedTo(e))
                                    .stream()
                                    .min(
                                            java.util.Comparator.comparingDouble(
                                                    player::distanceToSqr));
                    state.hookAction = now.run().action();
                    state.caught = false;
                    state.shoulder =
                            target.map(e ->
                                            e.position()
                                                    .subtract(
                                                            forward.scale(
                                                                    .44 + e.getBbWidth() / 2)))
                                    .orElse(state.pictureFeet);
                }
                double end = state.caught ? 24.5 : 11;
                double uHook =
                        Math.clamp(
                                Math.min((now.tick() - 7) / 4, 1 - (now.tick() - end) / 3.5), 0, 1);
                double reach = uHook * uHook * (3 - 2 * uHook);
                state.pictureFeet = state.pictureFeet.lerp(state.shoulder, reach);
                float side = now.run().ask().mirrored() ? 1 : -1;
                at.add(
                        new Vec3(.105 * side, 0, .135)
                                .scale(reach)
                                .yRot((float) -Math.toRadians(toward))
                                .toVector3f());
            }
            // A release of the attack key can reverse the vanilla body turn during
            // pickup. Join the model frame on the same clock as the joints.
            if (LAYERS.joins()
                    && (Clips.get(now.run().part().clip()).take() != null
                            || poleTracks(now.run()))) {
                var target =
                        state.releasing
                                ? usual.getUnnormalizedRotation(new Quaternionf())
                                : Axis.YP.rotationDegrees((float) (180 - requested));
                turn =
                        FACING.computeIfAbsent(player, k -> new Inertia<>(Stance::mended))
                                .at(state.boundary, time, state.settle, target, Stance::mended);
            }
            at.add(
                    state.pictureFeet
                            .subtract(player.getPosition(partial))
                            .subtract(offset(player))
                            .toVector3f());
        }
        // Once airborne, use the same interpolated body frame through the end of the launch clip.
        float hanging = SwingPose.weight(player);
        if (hanging > 0) {
            turn.slerp(usual.getUnnormalizedRotation(new Quaternionf()), hanging);
            at.lerp(usual.getTranslation(new Vector3f()), hanging);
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

    public static Vec3 sampledFeet(Player player, boolean joined) {
        State state = state(player);
        if (state == null || state.pictureFeet == null) return player.position();
        return joined ? state.pictureFeet : state.sampled;
    }

    public static double pictureDelay(Player player) {
        State state = state(player);
        return state == null || state.rendered == null ? 0 : state.delay;
    }

    private static Vec3 shift(Vec3 current, Vec3 to, Vec3 from, float weight) {
        return current.add(to.subtract(from).scale(weight));
    }

    private static boolean poleTracks(Run run) {
        return run.part().clip().getNamespace().equals("sketch")
                && switch (run.plan().id().getPath()) {
                    case "cut",
                            "heavy",
                            "scythe",
                            "scythe_special",
                            "scythe_halo",
                            "scythe_harvest" ->
                            true;
                    default -> false;
                };
    }

    private static boolean authored(Run run) {
        if (run.dodge() != null) return false;
        Clip clip = Clips.get(run.part().clip());
        if (run.plan().profile().version() != 2) return clip != null && clip.take() != null;
        return clip != null
                && clip.body().containsKey("wrist_r")
                && ThirdPerson.support(run, clip) != null;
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
    private static final DrawnMotion.Layers LAYERS =
            new DrawnMotion.Layers(
                    !Boolean.getBoolean("slop.disableJoins"),
                            !Boolean.getBoolean("slop.disableTerrain"),
                    !Boolean.getBoolean("slop.disableLook"),
                            !Boolean.getBoolean("slop.disableStops"));
    private static Vector3f pivot, otherPivot;

    private record LastAxe(Stance.Solved pose, Stance held, double time) {}

    private static final java.util.Map<Player, LastAxe> AXES = new java.util.WeakHashMap<>();
    private static boolean packageGrip;
    @Nullable private static Quaternionf entryHand;
    @Nullable private static Stance.Hand entryTarget;
    private static float entryProgress;
    private static float entrySlide;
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
            float about,
            @Nullable Stance rest) {
        State state = state(player);
        // What the model is told of the time is only roughly right.
        float partial =
                placed == player ? placedPartial : guarding == player ? guardPartial : about;
        double time = time(state, partial);
        Playing.Now now =
                state == null
                                || (rest != null
                                        && (SwingPose.suspended(player)
                                                || SwingPose.finishing(player, partial)))
                        ? null
                        : state.playing.at(time);
        // The latch takes both feet off the ground. Retire the clip before its guard blend.
        var guard = PlayerPoses.guardFrame(player, partial);
        var wounds = Wounds.view(player);
        double elapsed = player.level().getGameTime() + partial - (wounds.recovery() - 12);
        boolean axe =
                net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .getKey(player.getMainHandItem().getItem())
                        .toString()
                        .equals("slop_weapons:battle_axe");
        boolean collapse = axe && wounds.recovery() > 0 && elapsed >= 0 && elapsed < 15;
        boolean idleWound =
                axe && Wounds.weight(player, partial) > 0 && (now == null || now.weight() <= 0);
        if (!collapse
                && !idleWound
                && rest == null
                && guard == null
                && (now == null || now.weight() <= 0)) {
            if (state != null) state.rendered = null;
            return false;
        }
        if (placed != player) {
            // Another mod draws the player its own way.
            if (guarding != player || !WaitingPose.blendsStride(player))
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
        // Root motion can advance the walk animation mid-fade. Keep one destination
        // throughout a cut, even on the frame where the walk threshold is crossed.
        if (now != null && rest == null && guard == null) {
            var id = now.run().plan().id();
            boolean spear =
                    id.getNamespace().equals("slop_combat") && id.getPath().startsWith("spear/");
            // A counter can lift the player. Keep the same guard instead of blending
            // the reversed shaft a second time against the ordinary item transform.
            if ((axe && player.onGround()) || spear)
                rest =
                        io.github.virtuouz.slop.combat.impl.pose.Waiting.opening(
                                Clips.get(
                                        net.minecraft.resources.ResourceLocation.parse(
                                                spear
                                                        ? "slop_combat:spear/main"
                                                        : "slop_combat:battle_axe/main")),
                                side);
        }
        if (collapse || idleWound) {
            if (rest != null) base = rest;
            else {
                var ready =
                        io.github.virtuouz.slop.combat.impl.pose.Waiting.opening(
                                Clips.get(
                                        net.minecraft.resources.ResourceLocation.parse(
                                                "slop_combat:battle_axe/main")),
                                side);
                if (ready != null)
                    base =
                            ready.mix(
                                    base,
                                    0,
                                    Math.clamp(
                                            (player.walkAnimation.speed(partial) - .05F) * 2,
                                            0,
                                            1));
            }
        }
        pivot = otherPivot = null;
        packageGrip = false;
        entryHand = null;
        entryTarget = null;
        slide = 0;
        plate = guard != null && guard.shield();
        if (collapse || idleWound) {
            var previous = AXES.get(player);
            var pose = AxePose.wound(player, base.solve(side, slim, plate), partial);
            stance = base;
            amount = 1;
            if (collapse) {
                var clip =
                        Clips.get(
                                net.minecraft.resources.ResourceLocation.parse(
                                        "slop_combat:battle_axe/collapse"));
                if (clip != null && clip.take() != null) {
                    double t = Math.min(12, elapsed);
                    float w = (float) Math.clamp(Math.min(elapsed / 2, (15 - elapsed) / 3), 0, 1);
                    w = w * w * (3 - 2 * w);
                    if (elapsed < 2 && previous != null && time - previous.time < 4) {
                        pose = previous.pose;
                        stance = previous.held;
                    }
                    var fall = clip.take().pose(t, side < 0);
                    pose = pose.shifted(fall, pose, w);
                    stance = stance.mix(clip.take().item(fall, t, side < 0), w);
                }
            } else AXES.put(player, new LastAxe(pose, stance, time));
            into(model.head, new Limb(pose.neck(), pose.head(), Bend.NONE), 1);
            into(model.body, new Limb(pose.neck(), pose.chest(), pose.waist()), 1);
            into(main, pose.main(), 1);
            into(other, pose.other(), 1);
            into(mainLeg, pose.mainLeg(), 1);
            into(otherLeg, pose.otherLeg(), 1);
            drawn = player;
            pair = false;
            return true;
        }
        Stance.Solved carry = null;
        if (guard == null
                && rest != null
                && net.minecraft.core.registries.BuiltInRegistries.ITEM
                        .getKey(player.getMainHandItem().getItem())
                        .toString()
                        .equals("slop_weapons:ultra_greatsword")) {
            var opening =
                    Clips.get(
                            net.minecraft.resources.ResourceLocation.parse(
                                    "slop_combat:ultra_greatsword/main"));
            if (opening != null && opening.take() != null) {
                var walk = player.walkAnimation;
                carry =
                        GreatswordPose.carry(
                                opening.take().pose(0, side < 0),
                                near,
                                far,
                                walk.speed(partial),
                                walk.position(partial),
                                player.isCrouching());
            }
        }
        if (rest != null || guard != null) {
            float weight = guard == null ? 1 : guard.weight();
            if (guard == null) {
                // Keep the two-handed grip as the walking cycle takes the feet.
                base =
                        WaitingPose.blendsStride(player) || WaitingPose.keepsGrip(player)
                                ? rest.mix(
                                        base,
                                        0,
                                        SwingPose.finishing(player, partial)
                                                ? 0
                                                : WaitingPose.walking(player))
                                : rest;
            } else {
                Stance pose = guard.body(side < 0).looking(Math.clamp(down, -.26F, .26F));
                pose =
                        pose.on(
                                pose.hips(),
                                pose.pelvis(),
                                new Quaternionf().rotationYXZ(look, down, 0).mul(pose.head()));
                base = base.mix(pose, weight, weight);
            }
            if (now == null || now.weight() <= 0) {
                if (state != null) state.rendered = null;
                var standing = base;
                base = SwingPose.apply(player, partial, base);
                var result = carry != null ? carry : standing.solveGuard(side, slim, plate);
                if (base != standing)
                    result =
                            result.shifted(
                                    SwingPose.target(player).solve(side, slim, plate),
                                    result,
                                    SwingPose.weight(player));
                if (guarding == player || !paper) {
                    MOTION.computeIfAbsent(player, k -> new DrawnMotion(LAYERS))
                            .guard(result, base, time);
                    // Vanilla can change the crouch origin and the local pelvis in
                    // opposite directions on the same draw. Carry both velocities.
                    Vec3 origin = player.getPosition(partial).add(offset(player));
                    TRAVEL.computeIfAbsent(player, k -> new Inertia<>(MovePoses::shift))
                            .at(0, time, time, origin, MovePoses::shift);
                }
                into(model.head, new Limb(result.neck(), result.head(), Bend.NONE), 1);
                into(model.body, new Limb(result.neck(), result.chest(), result.waist()), 1);
                into(main, result.main(), 1);
                into(other, result.other(), 1);
                into(mainLeg, result.mainLeg(), 1);
                into(otherLeg, result.otherLeg(), 1);
                drawn = player;
                stance = base;
                pair = plate || WaitingPose.paired(player);
                amount = weight;
                return true;
            }
        }
        state.rendered = now;
        state.drawnTick = now.tick();
        Run run = now.run();
        boolean armed = run.plan().track(run.node(), Graph.Side.OFF.track()) != null;
        boolean rides = player.isPassenger();

        boolean running = now.kind() == Playing.Kind.RUNS;
        Clip clip = Clips.get(run.part().clip());
        if (run.plan().profile().version() != 2) {
            if (clip != null && clip.take() != null && !paper && !rides) {
                boolean mirror = run.ask().mirrored();
                time = Math.max(time, state.pictureTime);
                SpearJoin spear =
                        run.part().clip().toString().equals("slop_combat:spear/main")
                                ? SPEARS.computeIfAbsent(player, k -> new SpearJoin())
                                : null;
                if (spear != null) now = spear.carry(now, time);
                float weight = (float) now.weight();
                // A new run can replace State before the old clip has returned to guard.
                // Keep the last rendered joint and socket velocities across that replacement.
                if (state.motion == null)
                    state.motion = MOTION.computeIfAbsent(player, k -> new DrawnMotion(LAYERS));
                state.motion.poleTracks(false);
                // A recovered elbow has only one target. Solving IK for the guard and then
                // blending that result back to the vanilla arm crosses the half-turn twice.
                boolean direct =
                        Double.isFinite(firstContact(run)) && rest == null && guard == null;
                var target =
                        direct
                                ? new Stance.Solved(
                                        trunk.at(),
                                        trunk.turn(),
                                        trunk.bend(),
                                        ThirdPerson.turned(model.head),
                                        limb(main),
                                        limb(other),
                                        near,
                                        far,
                                        base.hips(),
                                        0)
                                : null;
                state.motion.contact(run, time, now.tick(), target);
                if (state.motion.needsGuard(time))
                    state.motion.guard(
                            carry != null ? carry : base.solve(side, slim, plate),
                            base,
                            time - .25);
                // A measured take already contains foot placement. Carry poses and
                // grip velocity through entries, follow-ups, interruptions and recovery.
                Stance.Solved step;
                // Early recovery would pull the point to guard between slices of one drive.
                double tick =
                        AnchorLinks.stride(
                                run,
                                LAYERS.joins() && !Lance.drawnClock(run.part().clip())
                                        ? state.motion.pickup(now, time)
                                        : now.tick());
                state.drawnTick = tick;
                var pose =
                        step =
                                state.motion.sample(
                                        clip,
                                        null,
                                        tick,
                                        mirror,
                                        weight == 1 && !state.motion.recovering()
                                                ? null
                                                : carry != null
                                                        ? carry
                                                        : base.solve(side, slim, plate),
                                        weight,
                                        now.change(),
                                        time,
                                        state.playing.blendEnd(),
                                        IN_WORLD,
                                        player.getPosition(partial).add(offset(player)));
                if (carry != null
                        && run.part().blows().stream().anyMatch(b -> b.impact().committed()))
                    pose =
                            GreatswordPose.trade(
                                    pose, player.hurtDuration - player.hurtTime + partial);
                if (axe) pose = AxePose.wound(player, pose, partial);
                pose =
                        state.motion.braceLegs(
                                run.plan().id().toString(),
                                pose,
                                firstContact(run) == 0
                                        && run.part().from() > 0
                                        && now.change() > 0);
                var hanging = SwingPose.apply(player, partial, base);
                if (hanging != base)
                    pose =
                            pose.shifted(
                                    SwingPose.target(player).solve(side, slim, plate),
                                    pose,
                                    SwingPose.weight(player));
                // A vanilla guard has no solved stance. Fade from the actual arm and
                // knee transforms, on the same clock as their item.
                float visible = !direct && rest == null && guard == null ? weight : 1;
                if (axe && run.node().contains("orbit"))
                    pose = AxeGrip.orbit(pose, clip.take(), tick, mirror);
                into(model.head, new Limb(pose.neck(), pose.head(), Bend.NONE), visible);
                if (axe && run.node().contains("orbit") && Wounds.weight(player, partial) > 0)
                    pose = AxeStep.lower(step, pose);
                into(model.body, new Limb(pose.neck(), pose.chest(), pose.waist()), visible);
                var lead =
                        axe && (run.node().startsWith("follow_") || run.node().equals("main"))
                                ? AxeGrip.lead(pose.main(), clip.take(), tick, mirror)
                                : pose.main();
                if (direct
                        && running
                        && weight < 1
                        && now.change() == 0
                        && firstContact(run) == 1) {
                    // The ordinary item is relative to the incoming arm. Keep its
                    // orientation in model space while that arm turns underneath.
                    if (state.pickupStart != run.start()) {
                        state.pickupStart = run.start();
                        state.pickupHand = ThirdPerson.hand(main);
                        state.pickup = new DrawnMotion.Pickup();
                    }
                    entryHand = state.pickupHand;
                    double at = run.part().from() + firstContact(run);
                    entryTarget = clip.take().item(pose, at, mirror).main();
                    entryProgress = (float) Math.clamp(1 - (at - now.tick()), 0, 1);
                    entrySlide =
                            DrawnMotion.slide(
                                    clip.take(), at, mirror, Clips.mount(run.plan().id(), clip));
                }
                into(
                        main,
                        spear == null ? lead : spear.arm(lead, true, time, player.hurtTime > 0),
                        visible);
                into(
                        other,
                        spear == null
                                ? pose.other()
                                : spear.arm(pose.other(), false, time, player.hurtTime > 0),
                        visible);
                into(mainLeg, pose.mainLeg(), visible);
                into(otherLeg, pose.otherLeg(), visible);
                stance = state.motion.held(clip.take().item(pose, tick, mirror), base);
                if (hanging != base)
                    stance = stance.mix(SwingPose.target(player), SwingPose.weight(player));
                drawn = player;
                pair = armed;
                amount = rest == null ? weight : 1;
                if (axe) AXES.put(player, new LastAxe(pose, stance, time));
                packageGrip = rest == null;
                pivot =
                        state.motion
                                .pivot(
                                        clip.take(),
                                        tick,
                                        mirror,
                                        pose.main(),
                                        stance,
                                        Clips.mount(run.plan().id(), clip))
                                .div(16);
                if (clip.take().paired())
                    otherPivot =
                            state.motion
                                    .pivot(
                                            clip.take(),
                                            tick,
                                            mirror,
                                            pose.other(),
                                            stance,
                                            Clips.mount(run.plan().id(), clip),
                                            true)
                                    .div(16);
                if (hanging != base) pivot.mul(1 - SwingPose.weight(player));
                if (carry != null)
                    into(
                            other,
                            GreatswordPose.grip(
                                    pose.main(), pose.other(), stance.main().blade(), side),
                            1);
                if (axe && weight > 0)
                    into(
                            other,
                            AxeGrip.grip(
                                    limb(main), limb(other), stance.main().blade(), pivot, side),
                            visible);
                return true;
            }
            clip = null;
        }
        boolean exact = run.dodge() != null && run.dodge().drawn() && clip != null;
        Support support =
                !exact
                                && clip != null
                                && !paper
                                && !rides
                                && (now.kind() != Playing.Kind.HELD || authored(run))
                                && Math.abs(player.getScale() - 1) < .01
                        ? ThirdPerson.support(run, clip)
                        : null;
        if (support != null) {
            Clip variant = clip.take() == null ? variant(player, run, now.tick(), clip) : clip;
            if (variant != clip) {
                if (stepRevision != Clips.revision()) {
                    STEPS.clear();
                    stepRevision = Clips.revision();
                }
                var art = support.art();
                support = STEPS.computeIfAbsent(variant, v -> SupportBake.step(art, v));
                clip = variant;
            }
            if (authored(run)) {
                if (state.motion == null)
                    state.motion = MOTION.computeIfAbsent(player, k -> new DrawnMotion(LAYERS));
                time = Math.max(time, state.pictureTime);
                boolean mirror = run.ask().mirrored();
                float weight = (float) now.weight();
                state.motion.contact(run, time, now.tick(), null);
                double tick = now.tick();
                boolean poles = poleTracks(run) && clip.take() == null && LAYERS.joins();
                state.motion.poleTracks(poles);
                if (poles && state.motion.needsGuard(time))
                    state.motion.guard(base.solveGuard(side, slim, plate), base, time - .25);
                if (clip.take() != null && LAYERS.joins()) {
                    tick = state.motion.pickup(now, time);
                    state.drawnTick = tick;
                }
                state.motion.environment(
                        down,
                        sole -> {
                            if (!player.onGround()) return 0;
                            var pos = BlockPos.containing(sole.x, player.getY() + .45, sole.z);
                            for (int i = 0; i < 2; i++, pos = pos.below()) {
                                var shape =
                                        player.level()
                                                .getBlockState(pos)
                                                .getCollisionShape(player.level(), pos);
                                if (!shape.isEmpty()) {
                                    double h =
                                            pos.getY()
                                                    + shape.max(net.minecraft.core.Direction.Axis.Y)
                                                    - player.getY();
                                    if (Math.abs(h) <= .5)
                                        return h
                                                * Math.clamp(
                                                        1 - Math.abs(sole.y - player.getY()) * 3,
                                                        0,
                                                        1);
                                }
                            }
                            return 0;
                        });
                var pose =
                        state.motion.sample(
                                clip,
                                support,
                                tick,
                                mirror,
                                weight == 1 && !state.motion.recovering()
                                        ? null
                                        : poles
                                                ? base.solveGuard(side, slim, plate)
                                                : base.solve(side, slim, plate),
                                weight,
                                now.change(),
                                time,
                                state.playing.blendEnd(),
                                IN_WORLD,
                                player.getPosition(partial).add(offset(player)));
                state.motion.environment(0, null);
                var hanging = SwingPose.apply(player, partial, base);
                if (hanging != base)
                    pose =
                            pose.shifted(
                                    SwingPose.target(player).solve(side, slim, plate),
                                    pose,
                                    SwingPose.weight(player));
                into(model.head, new Limb(pose.neck(), pose.head(), Bend.NONE), 1);
                into(model.body, new Limb(pose.neck(), pose.chest(), pose.waist()), 1);
                into(main, pose.main(), 1);
                into(other, pose.other(), 1);
                into(mainLeg, pose.mainLeg(), 1);
                into(otherLeg, pose.otherLeg(), 1);
                var held =
                        clip.take() == null
                                ? Drawing.body(clip, run.plan(), run.node(), now.tick(), mirror)
                                : clip.take().item(pose, tick, mirror);
                stance = state.motion.held(held, base);
                if (hanging != base)
                    stance = stance.mix(SwingPose.target(player), SwingPose.weight(player));
                drawn = player;
                pair = armed;
                amount = rest == null ? weight : 1;
                if (clip.take() != null) {
                    pivot =
                            state.motion
                                    .pivot(clip.take(), tick, mirror, pose.main(), stance)
                                    .div(16);
                } else slide = weight * Drawing.slide(run.track("main_grip"), now.tick()) / .9375F;
                if (hanging != base && pivot != null) pivot.mul(1 - SwingPose.weight(player));
                return true;
            }
        }
        state.motion = null;
        Stance drawing = drawing(player, state, now, base, side, armed, look, down, partial, time);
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
        boolean hammerFeet = running && (HammerStep.active(run) || HammerApproach.active(run));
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
            if (hammerFeet) accepted = accepted.at(origin);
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
            // A server correction replaces the predicted visit a tick or two into the
            // opener. Keep the same planted toes when its clock or action number changes.
            boolean opener =
                    (HammerApproach.active(run)
                                    || HammerStep.active(run) && run.node().equals("main"))
                            && (Double.isNaN(state.plantStart)
                                    || Math.abs(state.plantStart - run.start()) > 3);
            boolean newVisit =
                    support.art().cosmetic().containsKey("world_feet")
                            && (state.plantStart != run.start()
                                    || state.plantAction != run.action());
            if (running && (opener || newVisit)) {
                state.left.clear();
                state.right.clear();
                state.plantStart = run.start();
                state.plantAction = run.action();
            }
            Stance free = all;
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
            if (rest != null && running && HammerApproach.active(run)) {
                all =
                        all.feet(
                                state.right.approach(free.mainFoot(), all.mainFoot(), now.tick()),
                                state.left.approach(free.otherFoot(), all.otherFoot(), now.tick()));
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
        if (running && HammerStep.active(run) && run.node().equals("main") && now.tick() < 1.5) {
            // Step from carry onto the two anchors during the opening blend.
            float f = (float) (now.tick() / 1.5);
            float lift = -6 * f * (1 - f);
            all =
                    all.feet(
                            base.mainFoot().mix(all.mainFoot(), f).moved(0, lift, 0),
                            base.otherFoot().mix(all.otherFoot(), f).moved(0, lift, 0));
        }
        if (exact && running) {
            how = 1;
            all = drawing;
        }
        all = SwingPose.apply(player, partial, all);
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
            if (locked || exact || planted && hammerFeet) state.joints.shown(time, solved);
            else solved = continued;
        }
        if (support != null) {
            state.right.solved(solved.mainLeg());
            state.left.solved(solved.otherLeg());
        }
        // Early on, what little the two ways of building a body differ by fades in as well.
        // A custom rest pose has already been blended into the stance above.
        float built = rest != null ? 1 : Math.min(1, 4 * how);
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
                Clip balanceClip = clip;
                Limb free = Drawing.balance(clip, now.tick(), mirrored, aside);
                if (overlap != null)
                    free =
                            overlap.balance(
                                    now.tick(),
                                    free,
                                    t -> Drawing.balance(balanceClip, t, mirrored, aside));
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
            Limb right = solved.mainLeg();
            Limb left = solved.otherLeg();
            if (hammerFeet) {
                boolean stepping = HammerApproach.active(run);
                right = pinToe(right, all.mainFoot(), mainEdge, false, stepping);
                left = pinToe(left, all.otherFoot(), otherEdge, false, stepping);
            } else if (running && run.plan().id().toString().equals("sketch:scythe")) {
                right = pinToe(right, all.mainFoot(), mainEdge, true, false);
                left = pinToe(left, all.otherFoot(), otherEdge, true, false);
            }
            into(mainLeg, right, rest != null || running && mainEdge != 0 ? 1 : how);
            into(otherLeg, left, rest != null || running && otherEdge != 0 ? 1 : how);
        }
        drawn = player;
        stance = all;
        amount = rest != null || locked ? 1 : how;
        slide = Drawing.slide(run.track("main_grip"), now.tick()) / .9375F;
        if (rest != null) slide *= how;
        pair = armed;
        return true;
    }

    // The iterative knee solve can leave the toe just short at full extension.
    // Absorb the residual at the hip when a dash redirects or the pose pauses on hit.
    private static Limb pinToe(
            Limb leg, Stance.Foot foot, int edge, boolean horizontal, boolean stepping) {
        if (edge == 0) return leg;
        Vector3f miss = new Vector3f(foot.sole()).sub(leg.point(new Vector3f(0, 12, edge)));
        if (horizontal) miss.y = 0;
        float limit = stepping ? 3.5F : 2.5F;
        if (miss.lengthSquared() > limit * limit) {
            if (stepping) {
                // A target change can leave the plant beyond a fully extended
                // leg. Release the toe upwards before letting it travel.
                float excess = miss.length() - limit;
                float lift = Math.min(1.5F, 2 * excess);
                miss.y -= lift;
                float reach = Math.max(0, limit * limit - miss.y * miss.y);
                float flat = miss.x * miss.x + miss.z * miss.z;
                if (flat > reach) {
                    float f = (float) Math.sqrt(reach / flat);
                    miss.mul(f, 1, f);
                }
            } else miss.normalize(limit);
        }
        return new Limb(miss.add(leg.at()), leg.turn(), leg.bend());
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

    private static final Map<Clip, Support> STEPS = new java.util.IdentityHashMap<>();

    private static int stepRevision;

    private static Clip variant(Player player, Run run, double tick, Clip clip) {
        var direction = HammerStep.pose(player, run, tick);
        if (direction != StepWay.NONE) {
            var variant = Clips.get(run.part().clip().withSuffix("_" + direction.key()));
            if (variant != null) clip = variant;
        }
        return clip;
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
            clip = variant(player, run, now.tick(), clip);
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
                float behind = (float) (ClientRuns.now() - 1.0 + partial - time);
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
        // An unposed guard uses the ordinary hand transform. Blend its rotation on
        // the same clock as the grip translation, including the first held frame.
        if (main && entryHand != null && entryTarget != null) {
            var from =
                    entryHand.mul(
                            usual.getUnnormalizedRotation(new Quaternionf()), new Quaternionf());
            var to = item.turn(entryTarget.blade(), entryTarget.flat());
            var pickup = state(player).pickup;
            turn = hand.mul(pickup.at(from, to, item.blade(), entryProgress), new Quaternionf());
        } else if ((main || otherPivot != null) && packageGrip && amount < 1)
            turn = usual.getUnnormalizedRotation(new Quaternionf()).slerp(turn, amount);
        Vector3f usually = usual.transformPosition(new Vector3f(item.grip()));
        Vector3f grip;
        if (main && entryTarget != null) {
            // Slide once along the rotating shaft instead of applying the joined
            // translation a second time in the ordinary hand frame.
            var axis = turn.transform(new Vector3f(item.blade()));
            var initial = usual.transformDirection(new Vector3f(item.blade())).normalize();
            float carry = new Vector3f(usually).sub(ThirdPerson.FIST).dot(initial);
            grip =
                    new Vector3f(ThirdPerson.FIST)
                            .fma(carry + (entrySlide - carry) * entryProgress, axis);
        } else {
            grip = usually.lerp(ThirdPerson.FIST, amount);
            var offset = main ? pivot : otherPivot;
            if (offset != null) grip.fma(amount, hand.transform(new Vector3f(offset)));
        }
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
        double at = time(state, partial);
        // A socketed item stays in hand until the world renderer has its first transform.
        return loose(state, at, main ? Graph.Side.MAIN : Graph.Side.OFF) != null
                && (DrawnChain.of(player) == null || seen.stand(at) != null);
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
                if (now != null && !stack.isEmpty() && !AnchorLinks.owns(stack)) {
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
        var ends = io.github.virtuouz.slop.combat.client.effect.Chains.ends(player);
        if (ends != null) grip = ends.loose(player, grip);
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
