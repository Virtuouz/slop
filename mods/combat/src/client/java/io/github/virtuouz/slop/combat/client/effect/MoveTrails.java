package io.github.virtuouz.slop.combat.client.effect;

import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.pose.ItemGrip;
import io.github.virtuouz.slop.combat.client.pose.Trail;
import io.github.virtuouz.slop.combat.client.pose.TrailFiles;
import io.github.virtuouz.slop.combat.impl.effect.Strokes;
import io.github.virtuouz.slop.combat.impl.effect.Wake;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath.Cut;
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

    private record Light(Wake wake, Style style, String family, double now, boolean near) {
        void paint(MultiBufferSource buffers) {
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
            wake.draw(now, style.ticks(), ribbon::move);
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
        LIGHTS.forEach(light -> light.paint(context.consumers()));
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
        if (hand.style == null || hand.edge == null) {
            return;
        }
        double life = hand.style.ticks();
        Strokes strokes = hand.strokes;
        if (seen == null) {
            hand.world.rest(now, life);
        } else {
            hand.world.follow(
                    now,
                    strokes.start(),
                    life,
                    time -> {
                        String track = strokes.track(time);
                        Vec3 from = seen.at(track, hand.inside, time);
                        Vec3 to = seen.at(track, hand.tip, time);
                        return from == null || to == null ? null : new Cut(time, from, to);
                    },
                    time -> inside && !strokes.loose(time) ? 0 : strokes.glow(time));
        }
        if (!hand.world.isEmpty()) {
            LIGHTS.add(new Light(hand.world, hand.style, hand.edge.family(), now, near));
        }
    }

    private static void begin(Player player, Hand hand, @Nullable Seen seen) {
        if (seen == null) {
            hand.strokes.end();
            return;
        }
        Run run = seen.run();
        hand.strokes.follow(run);
        hand.weapon(player, run.action());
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
                        BossTrails.Edge at = edge.apply(Math.max(time, start));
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
        hand.own.draw(now, life, ribbon::move);
    }
}
