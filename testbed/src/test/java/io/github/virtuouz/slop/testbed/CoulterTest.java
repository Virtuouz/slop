package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Arc;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Circle;
import io.github.virtuouz.slop.combat.api.FullCombo;
import io.github.virtuouz.slop.combat.api.HitShape;
import io.github.virtuouz.slop.combat.api.Line;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.StepMotion;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import io.github.virtuouz.slop.combat.impl.pose.BladeGround;
import io.github.virtuouz.slop.combat.impl.pose.BodyMotion;
import io.github.virtuouz.slop.combat.impl.pose.Channel;
import io.github.virtuouz.slop.combat.impl.pose.Edge;
import io.github.virtuouz.slop.combat.impl.pose.Flow;
import io.github.virtuouz.slop.combat.impl.pose.Gait;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.OwnView;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.core.api.look.Picture;
import io.github.virtuouz.slop.weapons.impl.look.WeaponLook;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The real files together, at the size and speed of a crafted ultra greatsword. */
class CoulterTest {
    // GameRenderer draws held items at 70 degrees vertically. BossShots films at 16:9.
    private static final FrustumIntersection VIEW =
            new FrustumIntersection(
                    new Matrix4f().perspective((float) Math.toRadians(70), 16F / 9, 0.05F, 100));

    private static JsonObject read(String root, String directory) throws IOException {
        String path = "/" + root + "/slop_weapons/" + directory + "/ultra_greatsword.json";
        return json(path);
    }

    private static JsonObject json(String path) throws IOException {
        try (var in = CoulterTest.class.getResourceAsStream(path)) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    @Test
    void replayTheOriginalUltraAgainstMovingTargets() throws IOException {
        var moves =
                Moveset.CODEC
                        .parse(JsonOps.INSTANCE, read("data", "slop_combat/moveset"))
                        .getOrThrow();
        double speed = read("data", "slop_weapons/weapon_type").get("attack_speed").getAsDouble();
        assertEquals(.8, speed);
        var sweep = new Arc(3.5, 210, 3);
        List<HitShape> original =
                List.of(
                        sweep,
                        sweep,
                        new Circle(3.4, 0, 2),
                        new Arc(3.8, 42, 4),
                        sweep,
                        new Line(4.6, 1));
        var ticks = List.of(7, 7, 9, 10, 9, 7);
        var random = new Random(902);
        for (int i = 0; i < original.size(); i++) {
            var attack = i < 5 ? moves.light().get(i) : moves.heavy().orElseThrow();
            int hit = attack.hitTick(attack.duration() * 20 / speed);
            assertEquals(ticks.get(i).intValue(), hit);
            assertEquals(original.get(i), attack.shape());
            for (int n = 0; n < 1000; n++) {
                var start =
                        new Vec3(
                                random.nextDouble(-5, 5),
                                random.nextDouble(-3, 3),
                                random.nextDouble(-5, 5));
                var velocity = new Vec3(random.nextDouble(-.2, .2), 0, random.nextDouble(-.2, .2));
                var box = AABB.ofSize(start, .6, 1.8, .6);
                float yaw = random.nextFloat() * 360, pitch = random.nextFloat() * 90 - 45;
                double extra = random.nextDouble(-.2, .5);
                assertEquals(
                        original.get(i)
                                .longer(extra)
                                .hits(
                                        Vec3.ZERO,
                                        yaw,
                                        pitch,
                                        box.move(velocity.scale(ticks.get(i)))),
                        attack.shape()
                                .longer(extra)
                                .hits(Vec3.ZERO, yaw, pitch, box.move(velocity.scale(hit))));
            }
        }
    }

    @Test
    void theSteelBackFollowsTheTreadUnderIt() throws IOException {
        String assets = "/assets/slop_weapons/";
        var grip =
                json(assets + "weapon_looks/ultra_greatsword/long_handle.json")
                        .getAsJsonArray("grip");
        // The plain iron item texture has the same silhouette as the assembled weapon.
        Picture picture;
        try (var in =
                CoulterTest.class.getResourceAsStream(
                        assets + "textures/item/ultra_greatsword.png")) {
            var image = ImageIO.read(in);
            int n = image.getWidth();
            picture =
                    new Picture(
                            n,
                            image.getRGB(0, 0, n, n, null, 0, n),
                            new int[n * n],
                            new boolean[n * n]);
        }
        var outline =
                new WeaponLook.Result(
                                picture,
                                picture,
                                grip.get(0).getAsDouble(),
                                grip.get(1).getAsDouble())
                        .outline()
                        .orElseThrow();
        double width =
                read("data", "slop_weapons/weapon_type").get("held_size").getAsDouble()
                        * 0.85
                        * 16
                        / Gait.PIXELS;
        assertEquals(36, outline.length() * width * Gait.PIXELS, 0.02);
        Vec3 hand = new Vec3(0, 19.5 / Gait.PIXELS, 0.5);
        for (double height : new double[] {-0.5, 0, 0.5}) {
            var ground =
                    List.of(
                            Shapes.box(-1, -1, 0, 0.7, 0, 1),
                            Shapes.box(0.7, height - 1, 0, 3, height, 1));
            double angle = BladeGround.angle(outline, width, hand, new Vec3(1, 0, 0), ground, -0.3);
            double gap = Double.POSITIVE_INFINITY;
            for (var point : outline.back()) {
                double x =
                        width
                                * (point.along() * Math.cos(angle)
                                        + point.across() * Math.sin(angle));
                double y =
                        hand.y
                                + width
                                        * (point.along() * Math.sin(angle)
                                                - point.across() * Math.cos(angle));
                gap = Math.min(gap, y - (x < 0.7 ? 0 : height));
            }
            assertEquals(0, gap, 1E-6, "Tread at " + height);
        }
    }

    @Test
    void everyFinishFlowsIntoTheNextSweep() throws IOException {
        var type = read("data", "slop_weapons/weapon_type");
        double speed = type.get("attack_speed").getAsDouble();
        Moveset moves =
                Moveset.CODEC
                        .parse(JsonOps.INSTANCE, read("data", "slop_combat/moveset"))
                        .getOrThrow();
        AnimationSet set = AnimationSet.read(read("assets", "slop_combat/animation"));
        assertTrue(moves.balanced() && moves.twoHanded() && moves.block().isPresent());
        assertEquals(new FullCombo(0.04, 5, 12), moves.fullCombo().orElseThrow());
        assertEquals(
                165,
                moves.light().stream().mapToDouble(Attack::duration).sum() * 20 / speed,
                0.001);
        assertEquals(1, set.ready()[Channel.DRAG.at()]);
        assertEquals(0, set.block()[Channel.DRAG.at()]);
        var thrust =
                new Flow(
                        null,
                        new Flow.Part(set.heavy(), 7, 45),
                        null,
                        set.fight(),
                        6,
                        set.weight());
        assertEquals(0, thrust.at(7)[Channel.DRAG.at()], 0.001);
        Set<StepWay> directions =
                Set.of(StepWay.FORWARD, StepWay.BACK, StepWay.LEFT, StepWay.RIGHT);
        assertEquals(directions, set.lights().getLast().ways().keySet());
        assertEquals(directions, moves.light().getLast().choices().orElseThrow().ways().keySet());
        for (StepWay way : directions) {
            BodyMotion.Blow[] blows = new BodyMotion.Blow[5];
            for (int i = 0; i < blows.length; i++) {
                StepWay choice = i == 4 ? way : StepWay.NONE;
                Attack attack = moves.light().get(i).toward(choice);
                double length = attack.duration() * 20 / speed;
                int hit = attack.hitTick(length);
                var step = attack.step().orElseThrow();
                if (i == 4) {
                    assertTrue(step.dash());
                    assertEquals(way, step.goes());
                    assertEquals(2, step.distance());
                    assertEquals(5, StepMotion.Window.of(step, hit, length).ticks());
                }
                blows[i] =
                        new BodyMotion.Blow(AnimationSet.Hands.MAIN, i, choice, false, hit, length);
            }
            play(set, blows, way);
        }
    }

    private static boolean visible(OwnView.Held held) {
        // Require some of the blade's center line beyond the fist, even if the guard shows.
        Vector3f start = new Vector3f(held.arm().fist()).fma(0.2F, held.blade());
        Vector3f end = new Vector3f(held.grip()).fma(1.35F, held.blade());
        return VIEW.testLineSegment(start, end);
    }

    private static void play(AnimationSet set, BodyMotion.Blow[] blows, StepWay way) {
        BodyMotion motion = new BodyMotion();
        motion.use(0, set);
        Gait.Step still = new Gait().at(0);
        double next = 10;
        int count = 0;
        Vector3f last = null;
        Vector3f lastOwn = null;
        OwnView previous = null;
        int unseen = 0;
        float high = 0;
        float low = 24;
        for (int tick = 1; tick <= 183; tick++) {
            motion.tick(tick, false);
            var blow = blows[count % 5];
            boolean starting = tick >= next;
            if (starting) {
                count++;
                motion.swing(tick, blow, blows[count % 5]);
                next += blow.length();
            } else if (tick >= next - 3) {
                motion.hold(tick, tick, blow, null, 6);
            }
            for (int part = 0; part < 10; part++) {
                double[] p = motion.at(tick + part * 0.1);
                var body = Skeleton.of(p, still, 1, 0, 0, false, 1, Holding.BOTH, 36F, 0);
                // The sharp corner extends about seven model pixels beyond the center line.
                Vector3f tip =
                        Skeleton.fist(body.hand(), -1)
                                .fma(36F - body.held(), body.blade())
                                .fma(6.62F, Edge.of(body.blade(), body.flat()));
                if (tick >= 17) {
                    assertTrue(last.distance(tip) > 0.001, way + " stopped at " + tick);
                }
                if (part == 0 && starting && count > 1) {
                    assertTrue(last.distance(tip) < 0.6, way + " jumped at " + tick);
                }
                last = tip;
                if (tick >= 105 && tick <= 118) {
                    high = Math.max(high, 24 - tip.y);
                    low = Math.min(low, 24 - tip.y);
                }
                if (tick == 115 && part == 0) {
                    assertTrue(Math.toDegrees(body.front().bend().angle()) > 100, "Shallow crouch");
                    assertTrue(p[Channel.HOLD.at() + 2] > 0.9, "Smash needs both hands");
                }
                if (tick == 150) {
                    int lean = Channel.LEAN.at();
                    double toward =
                            switch (way) {
                                case FORWARD -> p[lean];
                                case BACK -> -p[lean];
                                case LEFT -> -p[lean + 1];
                                case RIGHT -> p[lean + 1];
                                default -> throw new AssertionError(way);
                            };
                    assertTrue(toward > 25 && p[Channel.WALK.at()] <= 0.01, "Dash " + way);
                }
                var view = OwnView.of(p, 1, 1.6F, Holding.BOTH, false);
                Vector3f own = new Vector3f(view.main().grip()).fma(1.6F, view.main().blade());
                if (count > 0) {
                    // Tenths of a tick, counted through the joins between attacks too.
                    unseen = visible(view.main()) ? 0 : unseen + 1;
                    assertTrue(
                            unseen <= 40,
                            way + " blade out of view for over four ticks at " + tick);
                    assertTrue(lastOwn.distance(own) < 0.3, way + " blade jumped at " + tick);
                }
                if (tick >= 17) {
                    assertTrue(lastOwn.distance(own) > 0.001, "Own view stopped at " + tick);
                }
                if (part == 0 && starting && count > 1) {
                    assertTrue(lastOwn.distance(own) < 0.03, "Own view jumped at " + tick);
                }
                lastOwn = own;
                for (var hand : new OwnView.Held[] {view.main(), view.other()}) {
                    if (previous != null) {
                        var before = hand == view.main() ? previous.main() : previous.other();
                        // FlowTest allows less than 90 degrees of forearm turn per tick.
                        double turn = hand.arm().forearm().angle(before.arm().forearm());
                        assertTrue(Math.toDegrees(turn) < 9, way + " arm jumped at " + tick);
                    }
                    assertTrue(
                            Math.abs(Math.toDegrees(hand.arm().forearm().angle(hand.blade())) - 90)
                                    <= 28.5);
                }
                previous = view;
            }
        }
        assertTrue(high > 60 && low >= 0 && low < 5, "Smash " + high + " to " + low);
    }
}
