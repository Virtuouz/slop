package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.body.BodyChannel;
import io.github.virtuouz.slop.combat.impl.body.BodyClock;
import io.github.virtuouz.slop.combat.impl.body.BodyFile;
import io.github.virtuouz.slop.combat.impl.body.Figure;
import io.github.virtuouz.slop.combat.impl.body.Staging;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.downed.impl.DownMoves;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The movements that Slop Downed brings for Slop Combat, which neither of them sees whole. */
class DownedBodiesTest {
    private static final double STEP = 0.25;

    /** One thing the body does, from a tick on. */
    private record Does(int from, ResourceLocation move, double gone, double forward) {}

    private static final Map<ResourceLocation, BodyFile> FILES = new HashMap<>();

    /** Always the same one, as in the game: another one would be another movement. */
    private static BodyFile file(ResourceLocation id) {
        return FILES.computeIfAbsent(id, DownedBodiesTest::read);
    }

    private static BodyFile read(ResourceLocation id) {
        String path = "/assets/" + id.getNamespace() + "/slop_combat/body/" + id.getPath();
        try (var in =
                new InputStreamReader(
                        DownMoves.class.getResourceAsStream(path + ".json"),
                        StandardCharsets.UTF_8)) {
            return BodyFile.read(JsonParser.parseReader(in).getAsJsonObject());
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static List<double[]> film(int ticks, Does... all) {
        List<double[]> film = new ArrayList<>();
        BodyClock clock = new BodyClock();
        for (int tick = 0; tick < ticks; tick++) {
            Does now = all[0];
            for (Does one : all) {
                now = one.from <= tick ? one : now;
            }
            BodyFile file = now.move == null ? null : file(now.move);
            clock.tick(tick, file, now.from, now.gone, now.forward);
            for (double part = 0; part < 1 && clock.shows(); part += STEP) {
                film.add(clock.at(tick + part));
            }
        }
        return film;
    }

    private static Figure figure(double[] pose) {
        return Figure.of(pose, 1, false, 0, 0, null);
    }

    private static final Does[] UNTIL_HELPED = {
        new Does(0, DownMoves.FALL, 0, 0),
        new Does(22, DownMoves.CRAWL, 0, 0),
        new Does(30, DownMoves.CRAWL, 0.2, 0.043),
        new Does(80, DownMoves.CRAWL, 0.4, 0),
        new Does(100, DownMoves.HELPED, 0.5, 0),
        new Does(160, DownMoves.RISE, 0, 0),
        new Does(186, null, 0, 0)
    };

    private static final Does[] HELPER = {
        new Does(0, DownMoves.HELP, 0, 0),
        new Does(60, DownMoves.PULL, 0, 0),
        new Does(86, null, 0, 0)
    };

    private static final Does[] ALONE = {
        new Does(0, DownMoves.FALL_FROM_BEHIND, 0, 0),
        new Does(22, DownMoves.CRAWL, 0, 0.043),
        new Does(50, DownMoves.CRAWL, 1, 0),
        new Does(100, DownMoves.RISE_ALONE, 0, 0),
        new Does(126, null, 0, 0)
    };

    private static final Does[] DEATH = {
        new Does(0, DownMoves.CRAWL, 0.6, 0.043), new Does(33, DownMoves.DIE, 1, 0)
    };

    private static final Does[][] ALL = {UNTIL_HELPED, HELPER, ALONE, DEATH};

    @Test
    void nothingJerks() {
        for (Does[] story : ALL) {
            Vector3f[] last = null;
            Vector3f[] pace = null;
            int moment = 0;
            for (double[] pose : film(200, story)) {
                Figure body = figure(pose);
                Vector3f[] now = {
                    body.body().at(),
                    body.body().point(new Vector3f(0, 12, 0)),
                    Skeleton.fist(body.hand(), -1),
                    Skeleton.fist(body.other(), 1),
                    body.foot().point(new Vector3f(0, 12, 0)),
                    body.otherFoot().point(new Vector3f(0, 12, 0)),
                    body.head().transform(new Vector3f(0, -8, 0)).add(body.body().at())
                };
                Vector3f[] moved = new Vector3f[now.length];
                for (int i = 0; i < now.length && last != null; i++) {
                    moved[i] = new Vector3f(now[i]).sub(last[i]).div((float) STEP);
                    String where = story[0].move + ", part " + i + " at " + moment * STEP + ": ";
                    // Pixels in a tick: 6 are seven blocks in a second, as a body falls.
                    assertTrue(moved[i].length() < 6, where + moved[i].length());
                    if (pace != null && pace[i] != null) {
                        double jerk = moved[i].distance(pace[i]);
                        assertTrue(jerk < 2, where + "its speed jumps by " + jerk);
                    }
                }
                last = now;
                pace = moved;
                moment++;
            }
        }
    }

    @Test
    void nobodySinksIntoTheGround() {
        for (Does[] story : ALL) {
            int moment = 0;
            for (double[] pose : film(200, story)) {
                Figure body = figure(pose);
                String at = story[0].move + " at " + moment++ * STEP + ": ";
                above(at + "body", body.body(), -4, 0, 4, 12);
                above(
                        at + "head",
                        new Limb(body.body().at(), body.head(), Bend.NONE),
                        -4,
                        -8,
                        4,
                        0);
                above(at + "hand", body.hand(), -3, -2, 1, 10);
                above(at + "other hand", body.other(), -1, -2, 3, 10);
                above(at + "foot", body.foot(), -2, 0, 2, 12);
                above(at + "other foot", body.otherFoot(), -2, 0, 2, 12);
            }
        }
    }

    private static void above(String what, Limb part, float x, float y, float right, float down) {
        float deep = part.at().y;
        float half = what.endsWith("head") ? 4 : 2;
        for (float a : new float[] {x, right}) {
            for (float b = y; b <= down; b += 2) {
                for (float c : new float[] {-half, half}) {
                    deep = Math.max(deep, part.point(new Vector3f(a, b, c)).y);
                }
            }
        }
        // The corners of a tilted leg, four pixels thick, are always a little lower than its foot.
        assertTrue(deep - 24 < 2.5, what + " is " + (deep - 24) + " pixels in the ground");
    }

    @Test
    void aFallEndsWhereCrawlingBegins() {
        Figure crawl = figure(film(40, new Does(0, DownMoves.CRAWL, 0, 0)).getLast());
        for (ResourceLocation fall : List.of(DownMoves.FALL, DownMoves.FALL_FROM_BEHIND)) {
            Figure end = figure(film(40, new Does(0, fall, 0, 0)).getLast());
            assertTrue(end.body().at().distance(crawl.body().at()) < 1.5, "The chest jumps");
            assertTrue(
                    Skeleton.fist(end.hand(), -1).distance(Skeleton.fist(crawl.hand(), -1)) < 1.5,
                    "The hand jumps");
        }
    }

    @Test
    void theHelperPullsThemUpByTheHand() {
        BodyFile rise = file(DownMoves.RISE);
        BodyFile pull = file(DownMoves.PULL);
        BodyClock one = new BodyClock();
        BodyClock two = new BodyClock();
        Vector3f way = new Vector3f(1.3F, 0, 0.6F);
        for (int tick = 0; tick < 26; tick++) {
            one.tick(tick, rise, 0, 0, 0);
            two.tick(tick, pull, 0, 0, 0);
            if (tick >= 6 && tick <= 16) {
                Vector3f risen = clasping(one.at(tick), way, 20);
                Vector3f helper = clasping(two.at(tick), new Vector3f(way).negate(), 100).add(way);
                assertTrue(
                        risen.distance(helper) < 0.3,
                        "Their hands are " + risen.distance(helper) + " apart in tick " + tick);
            }
        }
    }

    /** Where the other hand is, in blocks from the player's feet. */
    private static Vector3f clasping(double[] pose, Vector3f way, float yaw) {
        Staging staging = Staging.of(pose, yaw, 1, 1, 1, new Staging.Other(way, 0, 1.4F));
        Figure figure = Figure.of(pose, 1, false, 0, 0, staging.meeting());
        Vector3f fist = Skeleton.fist(figure.other(), 1);
        return new Vector3f(-fist.x, 24 - fist.y, fist.z)
                .div(Staging.PIXELS)
                .rotateY((float) Math.toRadians(180 - staging.yaw()))
                .add(staging.shift());
    }

    @Test
    void whoGotUpStandsAsAlways() {
        for (ResourceLocation up : List.of(DownMoves.RISE, DownMoves.RISE_ALONE, DownMoves.PULL)) {
            BodyFile file = file(up);
            assertEquals(DownMoves.RISES, file.still().length(), 1.0E-6, up + " takes too long");
            Figure end = figure(film(60, new Does(0, up, 0, 0)).getLast());
            Figure stands = figure(BodyChannel.standing());
            assertTrue(end.body().at().distance(stands.body().at()) < 0.1, up + " ends elsewhere");
        }
        for (ResourceLocation fall : List.of(DownMoves.FALL, DownMoves.FALL_FROM_BEHIND)) {
            assertEquals(DownMoves.FALLS, file(fall).still().length(), 1.0E-6);
        }
    }
}
