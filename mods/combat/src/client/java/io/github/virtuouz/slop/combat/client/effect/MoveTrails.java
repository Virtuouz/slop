package io.github.virtuouz.slop.combat.client.effect;

import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.pose.DrawnEdge;
import io.github.virtuouz.slop.combat.client.pose.ItemGrip;
import io.github.virtuouz.slop.combat.client.pose.Trail;
import io.github.virtuouz.slop.combat.client.pose.TrailFiles;
import io.github.virtuouz.slop.combat.impl.effect.Strokes;
import io.github.virtuouz.slop.combat.impl.effect.Wake;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath.Cut;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Profile;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Style;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.client.BossTrails;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleFunction;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What players' weapons leave in the air in the moves of {@link ClientRuns}. Seen from outside it
 * lies where the server's blade was, and needs nobody's help. Only the own view draws a weapon
 * elsewhere, so that one says where, with {@link #own}. What is left of a move that is over fades
 * by itself in both.
 */
public final class MoveTrails {
    private static final double OWN_LIFE = 0.92;
    private static final double OWN_OPACITY = 0.72;
    private static final double OWN_WIDTH = 0.88;
    // Models of players are drawn this large, and what they hold with them.
    private static final float BODY = 0.9375F;

    private static final Map<Integer, Body> BODIES = new HashMap<>();
    private static final List<Light> LIGHTS = new ArrayList<>();
    private static Picture picture = new Picture() {};

    private MoveTrails() {}

    private static final class Body {
        final Hand main = new Hand(Graph.Side.MAIN);
        final Hand off = new Hand(Graph.Side.OFF);

        Hand hand(Graph.Side side) {
            return side == Graph.Side.MAIN ? main : off;
        }
    }

    /** One hand's weapon, looked up once for each action. */
    private static final class Hand {
        final Graph.Side side;
        final Strokes strokes;
        final Wake world = new Wake();
        final Wake own = new Wake();
        int action = -1;
        boolean hammer;
        ItemStack stack = ItemStack.EMPTY;
        @Nullable Style style;
        @Nullable BladeModel.Edge edge;
        Vec3 inside = Vec3.ZERO;
        Vec3 tip = Vec3.ZERO;

        Hand(Graph.Side side) {
            this.side = side;
            strokes = new Strokes(side);
        }

        void weapon(Player player, int now) {
            ItemStack held =
                    side == Graph.Side.MAIN ? player.getMainHandItem() : player.getOffhandItem();
            boolean other = held.getItem() != stack.getItem();
            if (now == action && !other) {
                return;
            }
            if (other) {
                world.clear();
                own.clear();
            }
            action = now;
            stack = held;
            boolean left = (player.getMainArm() == HumanoidArm.LEFT) == (side == Graph.Side.MAIN);
            ItemGrip item =
                    ItemGrip.of(
                            player,
                            held,
                            left
                                    ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                                    : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                            left);
            style = TrailFiles.styles().player(Gear.identity(held));
            edge = item.edge().orElse(null);
            if (edge == null) {
                return;
            }
            // A path counts from the grip, with the blade along z and its flat side along x.
            Matrix4f grip =
                    new Matrix4f()
                            .rotate(item.turn(new Vector3f(0, 0, 1), new Vector3f(1, 0, 0)))
                            .scale(BODY * player.getScale())
                            .translate(-item.grip().x, -item.grip().y, -item.grip().z)
                            .mul(item.display());
            inside = new Vec3(grip.transformPosition(new Vector3f(edge.x(), edge.y(), 0)));
            tip = new Vec3(grip.transformPosition(new Vector3f(edge.tipX(), edge.tipY(), 0)));
        }
    }

    private record Light(
            Wake wake,
            Style style,
            String family,
            double now,
            boolean near,
            boolean hammer,
            @Nullable Run run) {
        private boolean contact(double time) {
            if (run == null || style.profile() != Profile.CROWN) return false;
            for (var blow : run.part().blows()) {
                if (!blow.edge().equals("head")) continue;
                double hit = blow.contact().orElse((blow.at().first() + blow.at().end()) * .5);
                if (Math.abs(time - run.time(hit)) <= .05) return true;
            }
            return false;
        }

        void paint(WorldRenderContext context) {
            var buffers = context.consumers();
            if (hammer && style.profile() != Profile.THREAD && context.matrixStack() != null) {
                var sweep =
                        new SweptEdge(
                                buffers.getBuffer(RenderType.debugQuads()),
                                context.matrixStack().last(),
                                context.camera().getPosition(),
                                style,
                                ClientSettings.get().trail());
                wake.draw(
                        now,
                        style.sweepTicks(),
                        (a, ageA, b, ageB) -> {
                            var start = a.cut();
                            var end = b.cut();
                            if (end.time() <= start.time()) return;
                            double speed =
                                    start.tip().distanceTo(end.tip()) / (end.time() - start.time());
                            double light = Math.clamp((speed - .17) / 1.55, 0, 1);
                            sweep.section(
                                    start.tip(),
                                    start.inside(),
                                    start.time(),
                                    ageA,
                                    a.lit() * light,
                                    false,
                                    contact(start.time()));
                            sweep.section(
                                    end.tip(),
                                    end.inside(),
                                    end.time(),
                                    ageB,
                                    b.lit() * light,
                                    true,
                                    contact(end.time()));
                        });
                return;
            }
            Ribbon ribbon =
                    new Ribbon(
                            buffers.getBuffer(
                                    RenderType.entityTranslucentEmissive(
                                            style.texture(family), false)),
                            Trail.eye(),
                            now,
                            style.ticks(),
                            (float) (ClientSettings.get().trail() * style.opacity()),
                            style.width(),
                            false,
                            style.profile(),
                            near);
            wake.draw(now, style.ticks(), hammer ? ribbon::drum : ribbon::move);
        }
    }

    /** Whoever draws the moves says which moment of them is seen. */
    public static void provide(Picture drawn) {
        picture = drawn;
    }

    /** The own weapon met something, see {@link Picture#hold}. */
    public static void hold(Player player, double at, double amount) {
        picture.hold(player, at, amount);
    }

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(MoveTrails::world);
        WorldRenderEvents.AFTER_ENTITIES.register(Chains::draw);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> BODIES.clear());
    }

    private static void world(WorldRenderContext context) {
        if (context.consumers() == null) {
            return;
        }
        if (ClientSettings.get().trail() <= 0) {
            BODIES.clear();
            return;
        }
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
        for (Player player : context.world().players()) {
            Seen seen = ClientRuns.of(player.getId());
            Body body = BODIES.get(player.getId());
            if (seen == null && body == null) {
                continue;
            }
            boolean inside =
                    player == context.camera().getEntity() && !context.camera().isDetached();
            if (!inside && !Trail.shows(player)) {
                BODIES.remove(player.getId());
                continue;
            }
            if (body == null) {
                body = new Body();
                BODIES.put(player.getId(), body);
            }
            double now = picture.time(player, partial);
            boolean near = inside || Trail.near(player);
            world(player, body.main, seen, now, inside, near);
            world(player, body.off, seen, now, inside, near);
        }
        BODIES.keySet().removeIf(id -> context.world().getEntity(id) == null);
        // Those of one texture are drawn together.
        LIGHTS.sort(Comparator.comparing(light -> light.style.texture(light.family)));
        LIGHTS.forEach(light -> light.paint(context));
        LIGHTS.clear();
    }

    /**
     * @param inside whether this is the own view, which only shows the weapon here while it is out
     *     of the hand
     */
    private static void world(
            Player player,
            Hand hand,
            @Nullable Seen seen,
            double now,
            boolean inside,
            boolean near) {
        begin(player, hand, seen);
        if (hand.style == null || hand.edge == null && !hand.hammer) {
            return;
        }
        if (hand.hammer
                && (ClientSettings.get().sparks() == 0
                        || player != net.minecraft.client.Minecraft.getInstance().player
                                && !ClientSettings.get().otherEffects())) {
            hand.world.clear();
            return;
        }
        double life = hand.hammer ? hand.style.sweepTicks() : hand.style.ticks();
        Strokes strokes = hand.strokes;
        if (seen == null) {
            hand.world.rest(now, life);
        } else {
            hand.world.follow(
                    now,
                    strokes.start(),
                    life,
                    time -> {
                        if (hand.hammer) {
                            var run = seen.run();
                            double scale = run.ask().length(hand.side);
                            Vec3 a = seen.at("main", rim(run, true).scale(scale), time);
                            Vec3 b = seen.at("main", rim(run, false).scale(scale), time);
                            return a == null || b == null ? null : new Cut(time, a, b);
                        }
                        String track = strokes.track(time);
                        Vec3 from = seen.at(track, hand.inside, time);
                        Vec3 to = seen.at(track, hand.tip, time);
                        return from == null || to == null ? null : new Cut(time, from, to);
                    },
                    time -> inside && !strokes.loose(time) ? 0 : strokes.glow(time));
        }
        if (!hand.world.isEmpty()) {
            LIGHTS.add(
                    new Light(
                            hand.world,
                            hand.style,
                            hand.hammer ? "metal" : hand.edge.family(),
                            now,
                            near,
                            hand.hammer,
                            seen == null ? null : seen.run()));
        }
    }

    // Cross the drum diagonally so a stroke along its axis still has visible width.
    private static Vec3 rim(Run run, boolean first) {
        var edge = run.plan().graph().edges().get("head");
        double radius = edge.getFirst().distanceTo(edge.getLast()) * 2 / 7;
        return (first ? edge.getFirst() : edge.getLast()).add(0, 0, first ? -radius : radius);
    }

    private static void begin(Player player, Hand hand, @Nullable Seen seen) {
        if (seen == null) {
            hand.strokes.end();
            return;
        }
        Run run = seen.run();
        hand.strokes.follow(run);
        hand.weapon(player, run.action());
        hand.hammer = hand.side == Graph.Side.MAIN && HeadCues.active(run);
    }

    /**
     * The same in the own view. Call it whenever a move's drawing has the weapon in this hand, also
     * while it runs out after the last blow.
     *
     * @param now the moment that is drawn
     * @param edge where the edge is drawn at a moment of the run, seen from the eye
     */
    public static void own(
            Player player,
            Graph.Side side,
            double now,
            DoubleFunction<BossTrails.Edge> edge,
            MultiBufferSource buffers) {
        double amount = ClientSettings.get().trail();
        Seen seen = ClientRuns.of(player.getId());
        if (amount <= 0 || seen == null && !BODIES.containsKey(player.getId())) {
            return;
        }
        Hand hand = BODIES.computeIfAbsent(player.getId(), id -> new Body()).hand(side);
        begin(player, hand, seen);
        if (hand.hammer && ClientSettings.get().sparks() == 0) {
            hand.own.clear();
            return;
        }
        if (hand.style == null || hand.edge == null) {
            return;
        }
        Style style = hand.style;
        double life = style.ticks() * OWN_LIFE;
        if (seen == null) {
            hand.own.rest(now, life);
        } else {
            Strokes strokes = hand.strokes;
            double start = seen.run().start();
            hand.own.follow(
                    now,
                    start,
                    life,
                    time -> {
                        // The drawing knows only the node that runs.
                        double sample = Math.max(time, start);
                        BossTrails.Edge at =
                                hand.hammer && edge instanceof DrawnEdge drawn
                                        ? drawn.drum(
                                                sample,
                                                rim(seen.run(), true),
                                                rim(seen.run(), false))
                                        : edge.apply(sample);
                        return new Cut(time, at.inside(), at.tip());
                    },
                    time -> strokes.loose(time) ? 0 : strokes.glow(time));
        }
        if (hand.own.isEmpty()) {
            return;
        }
        Ribbon ribbon =
                new Ribbon(
                        buffers.getBuffer(
                                RenderType.entityTranslucentEmissive(
                                        style.texture(hand.edge.family()), false)),
                        Vec3.ZERO,
                        now,
                        life,
                        (float) (amount * OWN_OPACITY * style.opacity()),
                        style.width() * OWN_WIDTH,
                        true,
                        style.profile(),
                        true);
        hand.own.draw(now, life, hand.hammer ? ribbon::drum : ribbon::move);
    }
}
