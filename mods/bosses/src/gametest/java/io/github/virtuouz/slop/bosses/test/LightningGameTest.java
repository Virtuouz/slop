package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.bolt.Bolt;
import io.github.virtuouz.slop.bosses.celophane.CelophaneFight;
import io.github.virtuouz.slop.bosses.config.DoomSettings;
import io.github.virtuouz.slop.bosses.config.LightningSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Celophane's quick lightning. All times are counted in ticks. */
public class LightningGameTest implements FabricGameTest {
    /** A strike a second after she is there, then one every second. */
    private static final LightningSettings SINGLE =
            new LightningSettings(0.8, 2.5, 9, 1, 3, 9, 1, 0.6, 1);

    /** Rows of three from the start. */
    private static final LightningSettings ROWS =
            new LightningSettings(0.8, 2.5, 9, 1, 3, 0, 2, 0.6, 1);

    private static final int FIRST = Scene.ARRIVED + 15;

    /** Her hand has gone up, the first ring shows and nothing has struck yet. */
    private static final int WAITING = Scene.ARRIVED + 45;

    private static final int LAST = Scene.ARRIVED + 160;

    private static Boss celophane(Scene scene, LightningSettings settings) {
        Boss boss = scene.still("celophane", 0, -12);
        fight(boss).lightning().setSettings(settings);
        return boss;
    }

    private static CelophaneFight fight(Boss boss) {
        return (CelophaneFight) boss.behavior();
    }

    private static List<Bolt> bolts(Scene scene) {
        return scene.level.getEntitiesOfClass(Bolt.class, new AABB(scene.floor).inflate(32));
    }

    private static void eachTick(Scene scene, int from, int to, Runnable step) {
        for (int tick = from; tick <= to; tick++) {
            // The same object twice would only run once: each tick gets its own.
            scene.after(
                    tick,
                    new Runnable() {
                        @Override
                        public void run() {
                            step.run();
                        }
                    });
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void aRingWarnsBeforeEveryStrikeAndNothingBurns(GameTestHelper helper) {
        Scene scene = new Scene(helper, 240);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = celophane(scene, SINGLE);
        // For each bolt, the ticks it was seen before it struck.
        Map<Bolt, Integer> warned = new HashMap<>();
        Set<Bolt> struck = new HashSet<>();
        float[] health = {player.getMaxHealth()};
        eachTick(
                scene,
                2,
                LAST,
                () -> {
                    boolean hit = false;
                    for (Bolt bolt : bolts(scene)) {
                        if (!bolt.struck()) {
                            warned.merge(bolt, 1, Integer::sum);
                        } else if (struck.add(bolt)) {
                            hit = true;
                            scene.check(
                                    warned.getOrDefault(bolt, 0) >= 14, "a strike with no warning");
                        }
                    }
                    if (hit) {
                        scene.near(health[0] - player.getHealth(), 9, 0.01, "what a strike takes");
                        player.setHealth(player.getMaxHealth());
                        player.invulnerableTime = 0;
                    }
                    health[0] = player.getHealth();
                    scene.check(player.getRemainingFireTicks() <= 0, "set on fire");
                    scene.check(
                            scene.level
                                    .getEntitiesOfClass(
                                            LightningBolt.class, new AABB(scene.floor).inflate(32))
                                    .isEmpty(),
                            "the game's lightning");
                });
        scene.after(Scene.ARRIVED, () -> scene.check(bolts(scene).isEmpty(), "while it arrived"));
        scene.after(
                LAST + 1,
                () -> {
                    scene.check(struck.size() >= 3, "only " + struck.size() + " strikes");
                    for (BlockPos pos :
                            BlockPos.betweenClosed(
                                    scene.floor.offset(-5, 0, 3), scene.floor.offset(5, 2, 13))) {
                        scene.check(!scene.level.getBlockState(pos).is(Blocks.FIRE), "a fire");
                    }
                    scene.check(
                            scene.level
                                    .getBlockState(scene.floor.offset(0, 0, 8))
                                    .is(Blocks.BEDROCK),
                            "a block changed");
                    scene.check(boss.isAlive(), "she was hurt by it");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void sheFacesWhoSheStrikes(GameTestHelper helper) {
        Scene scene = new Scene(helper, 247);
        // Behind and beside her: she is summoned facing south.
        ServerPlayer player = scene.player(14, -20);
        Boss boss = celophane(scene, SINGLE);
        Set<Bolt> struck = new HashSet<>();
        eachTick(
                scene,
                FIRST,
                LAST,
                () -> {
                    for (Bolt bolt : bolts(scene)) {
                        if (bolt.struck() && struck.add(bolt)) {
                            Vec3 way =
                                    player.position().subtract(boss.position()).multiply(1, 0, 1);
                            Vec3 looks = Vec3.directionFromRotation(0, boss.yBodyRot);
                            scene.check(looks.dot(way.normalize()) > 0.95, "She looks elsewhere");
                        }
                    }
                    player.setHealth(player.getMaxHealth());
                });
        scene.after(
                LAST + 1,
                () -> {
                    scene.check(struck.size() >= 3, "only " + struck.size() + " strikes");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void aFewStepsAreEnoughToAvoidIt(GameTestHelper helper) {
        Scene scene = new Scene(helper, 241);
        ServerPlayer player = scene.player(0, 8);
        celophane(scene, SINGLE);
        Set<Bolt> seen = new HashSet<>();
        eachTick(
                scene,
                FIRST,
                LAST,
                () -> {
                    for (Bolt bolt : bolts(scene)) {
                        if (seen.add(bolt)) {
                            // Three blocks to the side of the ring, back and forth.
                            double side = bolt.getX() > scene.spot(0, 0).x + 1 ? 0 : 3;
                            scene.move(player, scene.spot(side, 8));
                        }
                    }
                    scene.near(player.getHealth(), player.getMaxHealth(), 0.01, "health");
                });
        scene.after(
                LAST + 1,
                () -> {
                    scene.check(seen.size() >= 3, "only " + seen.size() + " strikes");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void aRoofKeepsItOff(GameTestHelper helper) {
        Scene scene = new Scene(helper, 242);
        ServerPlayer player = scene.player(0, 8);
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(-2, 5, 6), scene.floor.offset(2, 5, 10))) {
            scene.level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        Boss boss = celophane(scene, SINGLE);
        // She doesn't see through the roof: who is in the fight she aims at all the same.
        scene.after(Scene.ARRIVED, () -> scene.hit(boss, player, 1));
        Set<Bolt> seen = new HashSet<>();
        eachTick(
                scene,
                FIRST,
                LAST,
                () -> {
                    for (Bolt bolt : bolts(scene)) {
                        seen.add(bolt);
                        scene.near(bolt.getY(), scene.floor.getY() + 6, 0.01, "where it strikes");
                    }
                    scene.near(
                            player.getHealth(),
                            player.getMaxHealth(),
                            0.01,
                            "health under the roof");
                });
        scene.after(
                LAST + 1,
                () -> {
                    scene.check(seen.size() >= 3, "only " + seen.size() + " strikes");
                    for (BlockPos pos :
                            BlockPos.betweenClosed(
                                    scene.floor.offset(-2, 5, 6), scene.floor.offset(2, 5, 10))) {
                        scene.level.setBlock(
                                pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void rowsShareThemselvesOutAndNeverStack(GameTestHelper helper) {
        Scene scene = new Scene(helper, 243);
        ServerPlayer first = scene.player(-9, 8);
        ServerPlayer second = scene.player(9, 8);
        celophane(scene, ROWS);
        Set<Bolt> atFirst = new HashSet<>();
        Set<Bolt> atSecond = new HashSet<>();
        eachTick(
                scene,
                FIRST,
                LAST,
                () -> {
                    int[] waiting = new int[2];
                    for (Bolt bolt : bolts(scene)) {
                        boolean one = bolt.distanceToSqr(first) < bolt.distanceToSqr(second);
                        (one ? atFirst : atSecond).add(bolt);
                        if (!bolt.struck()) {
                            waiting[one ? 0 : 1]++;
                        }
                    }
                    scene.check(waiting[0] <= 1 && waiting[1] <= 1, "two bolts for one player");
                    first.setHealth(first.getMaxHealth());
                    second.setHealth(second.getMaxHealth());
                });
        scene.after(
                LAST + 1,
                () -> {
                    scene.check(atFirst.size() >= 2 && atSecond.size() >= 2, "not shared out");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void aRowIsAimedWhereARunnerIsHeading(GameTestHelper helper) {
        Scene scene = new Scene(helper, 244);
        ServerPlayer player = scene.player(-18, 8);
        celophane(scene, ROWS);
        Set<Bolt> seen = new HashSet<>();
        int[] step = new int[1];
        eachTick(
                scene,
                Scene.ARRIVED,
                Scene.ARRIVED + 100,
                () -> {
                    double x = -18 + 0.25 * step[0]++;
                    scene.move(player, scene.spot(x, 8));
                    for (Bolt bolt : bolts(scene)) {
                        if (seen.add(bolt)) {
                            // Sixteen ticks ahead, give or take the order in which the two tick.
                            scene.near(bolt.getX() - player.getX(), 4, 0.3, "how far ahead");
                        }
                    }
                });
        scene.after(
                Scene.ARRIVED + 101,
                () -> {
                    scene.check(seen.size() >= 3, "only " + seen.size() + " strikes");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void noneWhileSheCastsDoom(GameTestHelper helper) {
        Scene scene = new Scene(helper, 245);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = celophane(scene, SINGLE);
        fight(boss).doom().setSettings(new DoomSettings(5, 2.0 / 3, 1, 2, 30, 24, 0));
        Bolt[] waiting = new Bolt[1];
        scene.after(
                WAITING,
                () -> {
                    scene.check(bolts(scene).size() == 1, "no bolt to begin with");
                    waiting[0] = bolts(scene).getFirst();
                    scene.check(fight(boss).doom().start(boss), "Doom doesn't start");
                });
        eachTick(
                scene,
                WAITING + 2,
                LAST,
                () -> {
                    scene.check(bolts(scene).isEmpty(), "a bolt during Doom");
                    player.setHealth(player.getMaxHealth());
                });
        scene.after(
                LAST + 1,
                () -> {
                    scene.check(waiting[0].isRemoved(), "the waiting bolt is still there");
                    fight(boss).doom().cancel(boss);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void whatWaitsToStrikeGoesWhenSheDies(GameTestHelper helper) {
        Scene scene = new Scene(helper, 246);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = celophane(scene, SINGLE);
        Bolt[] waiting = new Bolt[1];
        scene.after(
                WAITING,
                () -> {
                    scene.check(bolts(scene).size() == 1, "no bolt to begin with");
                    waiting[0] = bolts(scene).getFirst();
                    boss.kill();
                });
        eachTick(
                scene,
                WAITING + 2,
                LAST,
                () -> {
                    scene.check(bolts(scene).isEmpty(), "a bolt after her death");
                    scene.near(player.getHealth(), player.getMaxHealth(), 0.01, "health");
                });
        scene.after(LAST + 1, scene::end);
    }

    /** Every clip she plays between two ticks, and when. */
    private static void listClips(Scene scene, Boss boss, int from, int to, List<String> clips) {
        int[] serial = {-1};
        eachTick(
                scene,
                from,
                to,
                () -> {
                    if (serial[0] != boss.animationSerial()
                            && boss.animation().startsWith("lightning_")) {
                        clips.add(boss.animation());
                    }
                    serial[0] = boss.animationSerial();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void bothHandsConductARow(GameTestHelper helper) {
        Scene scene = new Scene(helper, 248);
        ServerPlayer player = scene.player(0, 8);
        // Rows of three, with time between them to bring the hands home.
        Boss boss = celophane(scene, new LightningSettings(0.8, 2.5, 9, 1, 3, 0, 8, 0.6, 1));
        List<String> clips = new ArrayList<>();
        listClips(scene, boss, Scene.ARRIVED, Scene.ARRIVED + 170, clips);
        int[] ringsBefore = new int[1];
        eachTick(
                scene,
                Scene.ARRIVED,
                Scene.ARRIVED + 170,
                () -> {
                    if (boss.animation().startsWith("lightning_upbeat")
                            && bolts(scene).stream().anyMatch(bolt -> bolt.tickCount > 2)) {
                        ringsBefore[0]++;
                    }
                    player.setHealth(player.getMaxHealth());
                });
        scene.after(
                Scene.ARRIVED + 171,
                () -> {
                    scene.check(
                            clips.equals(
                                    List.of(
                                            "lightning_upbeat_right",
                                            "lightning_rise_right",
                                            "lightning_inward_right",
                                            "lightning_last_right_in",
                                            "lightning_fade_right")),
                            "her clips: " + clips);
                    scene.check(ringsBefore[0] == 0, "a ring before her hand was low");
                    scene.check(boss.animation().isEmpty(), "her hands are still up");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void withShortPausesHerHandsStayUp(GameTestHelper helper) {
        Scene scene = new Scene(helper, 249);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = celophane(scene, SINGLE);
        List<String> clips = new ArrayList<>();
        listClips(scene, boss, Scene.ARRIVED, LAST, clips);
        eachTick(scene, FIRST, LAST, () -> player.setHealth(player.getMaxHealth()));
        scene.after(
                LAST + 1,
                () -> {
                    scene.check(clips.size() >= 4, "her clips: " + clips);
                    scene.check(
                            clips.stream().noneMatch(clip -> clip.contains("down"))
                                    && clips.stream()
                                                    .filter(c -> c.matches(".*_(wave|reach)_.*"))
                                                    .count()
                                            == 1,
                            "her clips: " + clips);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 500)
    public void theHandOnThatSidePointsAtTheRingWhenItAppears(GameTestHelper helper) {
        Scene scene = new Scene(helper, 251);
        // She looks south, so that east is to her left.
        ServerPlayer player = scene.player(14, -8);
        Boss boss = celophane(scene, SINGLE);
        Set<Bolt> seen = new HashSet<>();
        String[] before = {""};
        eachTick(
                scene,
                Scene.ARRIVED,
                Scene.ARRIVED + 50,
                () -> {
                    for (Bolt bolt : bolts(scene)) {
                        if (seen.add(bolt)) {
                            scene.check(
                                    before[0].matches("lightning_(wave|reach)_left"),
                                    "before the ring: " + before[0]);
                            scene.check(
                                    boss.animation().equals("lightning_lift_left"),
                                    "with the ring: " + boss.animation());
                            // As far as the direction goes: she doesn't reach down to her feet.
                            Vec3 ring = bolt.position().subtract(boss.position());
                            Vec3 points = boss.aim(false).subtract(boss.position());
                            // Clients are told the point in floats, and tests run anywhere in the
                            // world: millions of blocks out it is rounded to half or whole blocks.
                            double rounded =
                                    Math.ulp(
                                            (float)
                                                    Math.max(
                                                            Math.abs(ring.x + boss.getX()),
                                                            Math.abs(ring.z + boss.getZ())));
                            scene.near(
                                    ring.multiply(1, 0, 1)
                                            .normalize()
                                            .distanceTo(points.multiply(1, 0, 1).normalize()),
                                    0,
                                    0.01 + rounded / points.horizontalDistance(),
                                    "from where she points to the ring");
                            scene.near(
                                    points.horizontalDistance(),
                                    34 * boss.getScale(),
                                    0.01 + rounded,
                                    "how far off");
                        }
                    }
                    before[0] = boss.animation();
                    player.setHealth(player.getMaxHealth());
                });
        scene.after(
                Scene.ARRIVED + 51,
                () -> {
                    scene.check(seen.size() == 1, "rings: " + seen.size());
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "lightning", timeoutTicks = 700)
    public void doomWaitsUntilHerHandsAreHome(GameTestHelper helper) {
        Scene scene = new Scene(helper, 250);
        ServerPlayer player = scene.player(0, 8);
        Boss boss = celophane(scene, SINGLE);
        fight(boss).doom().setSettings(new DoomSettings(5, 2.0 / 3, 3, 2, 30, 24, 0));
        String[] before = {""};
        String[] last = {""};
        int[] casts = {0};
        eachTick(
                scene,
                Scene.ARRIVED,
                Scene.ARRIVED + 330,
                () -> {
                    player.setHealth(player.getMaxHealth());
                    if (fight(boss).doom().casting() && casts[0] < 2) {
                        casts[0]++;
                        before[0] = last[0];
                        if (casts[0] == 1) {
                            // Lightning takes her hands again long before the next one is due.
                            fight(boss).doom().cancel(boss);
                            boss.stopAnimation();
                        }
                    }
                    if (boss.animation().startsWith("lightning_")) {
                        last[0] = boss.animation();
                    }
                });
        // She casts it by herself in her last phase.
        eachTick(
                scene,
                WAITING,
                Scene.ARRIVED + 200,
                () -> {
                    if (boss.phase() < boss.settings().phaseHealth().size()
                            && boss.tickCount % 12 == 0) {
                        scene.hit(boss, player, boss.getMaxHealth() / 4);
                    }
                });
        scene.after(
                Scene.ARRIVED + 331,
                () -> {
                    scene.check(casts[0] == 2, "Dooms: " + casts[0]);
                    scene.check(
                            before[0].startsWith("lightning_down"), "before Doom: " + before[0]);
                    fight(boss).doom().cancel(boss);
                    scene.end();
                });
    }
}
