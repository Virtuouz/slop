package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaAttacks;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaBehavior;
import io.github.virtuouz.slop.bosses.pillar.Pillar;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Morwenna's rings of fire, and her dance with several players. */
public final class RingGameTest implements FabricGameTest {
    private static final int ARRIVED = Scene.ARRIVED;
    // Blocks a tick.
    private static final double WALK = 0.2158;
    // After the first mark, as in her file.
    private static final int FIRST = 28;
    private static final int FIRST_AT_HER_FEET = 28;
    private static final int BEAT = 13;
    private static final int BURN = 4;
    private static final int RINGS = 5;
    private static final double START = 4;
    private static final double WIDTH = 4;
    private static final double SPRINT = 0.2806;
    // Ticks until someone acts on what they see: a quarter of a second, and 150 ms on the way.
    private static final int LATE = 8;
    // From the start of the answer to its first mark.
    private static final int HANDS_UP = 8;

    /** A still one who does only what she is told, with her numbers but for these. */
    private static Boss morwenna(Scene scene, String attacks) {
        Boss boss = scene.still("morwenna", 0, 0);
        boss.getRandom().setSeed(353);
        boss.attacks()
                .setRules(
                        FightFiles.with(
                                SlopBosses.id("morwenna"),
                                "{\"first_pause_seconds\": 600, \"boss\": {\"close_seconds\": 600,"
                                        + " \"close_damage_share\": 1}, \"attacks\": {"
                                        + attacks
                                        + "}}"));
        // They would add their own spells.
        scene.after(
                ARRIVED - 5,
                () -> {
                    for (int nun = 1; nun <= 3; nun++) {
                        boss.followers().defeat(nun);
                    }
                });
        return boss;
    }

    /** The rings that end a dance without the dance: the answer, but from where those begin. */
    private static Boss withRings(Scene scene) {
        return morwenna(scene, "\"answer\": {\"settings\": {\"rings\": {\"start\": 4}}}");
    }

    private static void cast(Scene scene, Boss boss, String attack) {
        String problem = boss.attacks().cast(attack);
        scene.check(problem == null, attack + ": " + problem);
    }

    private static List<AttackEffect> rings(Scene scene) {
        return scene.level.getEntitiesOfClass(
                AttackEffect.class,
                new AABB(scene.floor).inflate(40),
                effect -> effect.isKind(MorwennaAttacks.FIRE_RINGS));
    }

    private static List<Pillar> pillars(Scene scene) {
        return scene.level.getEntitiesOfClass(Pillar.class, new AABB(scene.floor).inflate(40));
    }

    private static Vec3 around(Boss boss, double angle, double radius) {
        return boss.position().add(radius * Math.cos(angle), 0, radius * Math.sin(angle));
    }

    /**
     * Walking only, a quarter of a second to react and 150 ms of delay: from the worst place in a
     * ring, its outer edge, and from the middle of others. They walk to its inner edge when it is
     * marked, wait there until the ring before it has burnt out, and step in over its ground.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void whoStepsInwardInTimeTakesNothing(GameTestHelper helper) {
        Scene scene = new Scene(helper, 480);
        Boss boss = withRings(scene);
        double[] from = {5.5, 7.95, 8.5, 11.95, 14, 15.95, 19.95, 21, 23.95};
        List<ServerPlayer> players = new ArrayList<>();
        for (double away : from) {
            players.add(scene.player(away, 0));
        }
        double[] at = from.clone();
        int[] tick = new int[1];
        for (int i = 0; i < from.length; i++) {
            scene.move(players.get(i), around(boss, i, from[i]));
        }
        scene.after(ARRIVED, () -> cast(scene, boss, "answer"));
        helper.onEachTick(() -> {
            int since = ++tick[0] - ARRIVED - HANDS_UP;
            for (int i = 0; i < from.length; i++) {
                int ring = (int) ((from[i] - START) / WIDTH);
                double border = START + ring * WIDTH;
                boolean out = ring == 0 || since >= FIRST + (ring - 1) * BEAT + BURN + LATE;
                double to = border + (out ? -0.05 : 0.05);
                if (since >= ring * BEAT + LATE && at[i] > to) {
                    at[i] = Math.max(to, at[i] - WALK);
                    scene.move(players.get(i), around(boss, i, at[i]));
                }
            }
        });
        scene.after(
                ARRIVED + HANDS_UP + FIRST + RINGS * BEAT + 10,
                () -> {
                    for (int i = 0; i < from.length; i++) {
                        scene.check(at[i] < from[i] - 0.5, "Went in from " + from[i]);
                        scene.near(players.get(i).getHealth(), 20, 0.01, "From " + from[i]);
                    }
                    scene.check(rings(scene).isEmpty(), "All over");
                    scene.end();
                });
    }

    /**
     * Sprinting straight out, a quarter of a second after the first mark: whoever was near her is
     * caught, and by no two rings in a row. From farther out the 1.4 seconds are lead enough, also
     * from inside the first ring.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theyCatchWhoSprintsAwayFromBesideHer(GameTestHelper helper) {
        Scene scene = new Scene(helper, 492);
        Boss boss = withRings(scene);
        double[] from = {0.5, 1.2, 2, 2.5, 3.6, 6};
        List<ServerPlayer> players = new ArrayList<>();
        List<List<Integer>> hits = new ArrayList<>();
        float[] health = new float[from.length];
        for (int i = 0; i < from.length; i++) {
            ServerPlayer player = scene.player(from[i], 0);
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            player.setHealth(100);
            health[i] = 100;
            scene.move(player, around(boss, i, from[i]));
            players.add(player);
            hits.add(new ArrayList<>());
        }
        scene.after(ARRIVED, () -> cast(scene, boss, "answer"));
        int[] tick = new int[1];
        helper.onEachTick(() -> {
            int since = ++tick[0] - ARRIVED - HANDS_UP;
            for (int i = 0; i < from.length; i++) {
                float now = players.get(i).getHealth();
                if (health[i] - now > 3) {
                    hits.get(i).add(since);
                }
                health[i] = now;
                if (since >= 5 && since < FIRST + RINGS * BEAT) {
                    double away = from[i] + SPRINT * (since - 4);
                    scene.move(players.get(i), around(boss, i, away));
                }
            }
        });
        scene.after(
                ARRIVED + HANDS_UP + FIRST + RINGS * BEAT,
                () -> {
                    for (int i = 0; i < from.length; i++) {
                        List<Integer> of = hits.get(i);
                        scene.check(of.isEmpty() == from[i] > 3, "From " + from[i] + ": " + of);
                        for (int k = 1; k < of.size(); k++) {
                            int between = of.get(k) - of.get(k - 1);
                            scene.check(between > BEAT + BURN, "A chance between: " + of);
                        }
                    }
                    scene.end();
                });
    }

    /** Whoever does nothing is hit by one ring, wherever they stand, and lives without armor. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void whoStaysIsHitOnceAndLives(GameTestHelper helper) {
        Scene scene = new Scene(helper, 481);
        Boss boss = withRings(scene);
        double[] from = {4.1, 8, 12.5, 17.9, 23.5};
        List<ServerPlayer> players = new ArrayList<>();
        Map<ServerPlayer, Integer> hits = new HashMap<>();
        Map<ServerPlayer, Float> health = new HashMap<>();
        for (int i = 0; i < from.length; i++) {
            ServerPlayer player = scene.player(from[i], 0);
            scene.move(player, around(boss, i, from[i]));
            players.add(player);
        }
        ServerPlayer besideHer = scene.player(3.6, 0);
        scene.after(ARRIVED, () -> cast(scene, boss, "answer"));
        helper.onEachTick(() -> {
            for (ServerPlayer player : players) {
                // A flame takes 6, being on fire 1.
                if (health.getOrDefault(player, 20F) - player.getHealth() > 3) {
                    hits.merge(player, 1, Integer::sum);
                }
                health.put(player, player.getHealth());
            }
        });
        scene.after(
                ARRIVED + HANDS_UP + FIRST + RINGS * BEAT + 100,
                () -> {
                    for (int i = 0; i < from.length; i++) {
                        ServerPlayer player = players.get(i);
                        scene.check(
                                hits.getOrDefault(player, 0) == 1,
                                "Hits at " + from[i] + ": " + hits.get(player));
                        scene.check(player.getHealth() >= 8, "Left: " + player.getHealth());
                    }
                    scene.near(besideHer.getHealth(), 20, 0.01, "Inside of all rings");
                    scene.end();
                });
    }

    private static Cow cow(Scene scene, Vec3 at) {
        Cow cow = EntityType.COW.create(scene.level);
        cow.moveTo(at.x, at.y, at.z, 0, 0);
        cow.setNoAi(true);
        scene.level.addFreshEntity(cow);
        return cow;
    }

    private static boolean burnt(Cow cow) {
        return cow.isDeadOrDying() || cow.isRemoved() || cow.getHealth() < cow.getMaxHealth();
    }

    /** Sixty places all around, near and far: none is left out. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void noPlaceSlipsBetweenTheFlames(GameTestHelper helper) {
        Scene scene = new Scene(helper, 482);
        Boss boss = withRings(scene);
        List<Cow> cows = new ArrayList<>();
        scene.after(
                ARRIVED - 1,
                () -> {
                    for (int i = 0; i < 60; i++) {
                        cows.add(cow(scene, around(boss, i * 2.399963, 4.2 + i * 19.6 / 60)));
                    }
                });
        scene.after(ARRIVED, () -> cast(scene, boss, "answer"));
        scene.after(
                ARRIVED + HANDS_UP + FIRST + RINGS * BEAT,
                () -> {
                    long missed = cows.stream().filter(cow -> !burnt(cow)).count();
                    scene.check(missed == 0, "Missed: " + missed);
                    cows.forEach(Cow::discard);
                    scene.end();
                });
    }

    /** Steps, a pit, behind a wall, on a pillar; and no higher than the flames. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theyFollowTheLand(GameTestHelper helper) {
        Scene scene = new Scene(helper, 483);
        Boss boss = withRings(scene);
        BlockPos floor = scene.floor;
        fill(scene, 8, 1, -3, 12, 1, 3);
        fill(scene, 10, 2, -3, 12, 2, 3);
        // A pit two deep, and one across all of the way that is five deep.
        clear(scene, -10, -2, -8, 2);
        fill(scene, -10, -3, -2, -8, -3, 2);
        clear(scene, -24, 8, 24, 10);
        fill(scene, -24, -5, 8, 24, -5, 10);
        fill(scene, -3, 1, -8, 3, 5, -8);
        fill(scene, 14, 1, -10, 14, 4, -10);
        fill(scene, -14, 1, -10, -14, 9, -10);
        Map<String, Vec3> places = new HashMap<>();
        places.put("on the first step", new Vec3(8.5, 2, 0.5));
        places.put("on the second step", new Vec3(11.5, 3, 0.5));
        places.put("in the pit", new Vec3(-8.5, -2, 0.5));
        places.put("in the moat", new Vec3(0.5, -4, 9.5));
        places.put("beyond the moat", new Vec3(0.5, 1, 14.5));
        places.put("behind the wall", new Vec3(0.5, 1, -11.5));
        places.put("on the pillar", new Vec3(14.5, 5, -9.5));
        Vec3 corner = Vec3.atLowerCornerOf(floor);
        Map<String, Cow> cows = new HashMap<>();
        Cow[] above = new Cow[1];
        scene.after(
                ARRIVED - 1,
                () -> {
                    places.forEach((name, at) -> cows.put(name, cow(scene, corner.add(at))));
                    above[0] = cow(scene, corner.add(-13.5, 10, -9.5));
                });
        scene.after(ARRIVED, () -> cast(scene, boss, "answer"));
        scene.after(
                ARRIVED + HANDS_UP + FIRST + RINGS * BEAT,
                () -> {
                    cows.forEach((name, cow) -> scene.check(burnt(cow), "Not burnt " + name));
                    scene.check(!burnt(above[0]), "Above the flames");
                    cows.values().forEach(Cow::discard);
                    above[0].discard();
                    scene.end();
                });
    }

    private static void fill(Scene scene, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(x0, y0, z0), scene.floor.offset(x1, y1, z1))) {
            scene.level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 2);
        }
    }

    private static void clear(Scene scene, int x0, int z0, int x1, int z1) {
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(x0, 0, z0), scene.floor.offset(x1, 0, z1))) {
            scene.level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** The answer burns the ground at her feet first: one step out, and in again. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void herAnswerBeginsAtHerFeet(GameTestHelper helper) {
        Scene scene = new Scene(helper, 484);
        ServerPlayer stays = scene.player(-2, 0);
        ServerPlayer steps = scene.player(2, 0);
        Boss boss = morwenna(scene, "");
        int[] tick = new int[1];
        double[] at = {2};
        scene.after(ARRIVED, () -> cast(scene, boss, "answer"));
        helper.onEachTick(() -> {
            int since = ++tick[0] - ARRIVED - HANDS_UP;
            if (since > 10 && since < FIRST_AT_HER_FEET && at[0] < 4.2) {
                at[0] += WALK;
            } else if (since > FIRST_AT_HER_FEET + BURN && at[0] > 2) {
                at[0] -= WALK;
            }
            scene.move(steps, around(boss, 0, at[0]));
        });
        scene.after(
                ARRIVED + HANDS_UP + FIRST_AT_HER_FEET + 2 * BEAT,
                () -> {
                    scene.check(stays.getHealth() < 15, "Not safe by her: " + stays.getHealth());
                    scene.near(steps.getHealth(), 20, 0.01, "Out and in again");
                    scene.end();
                });
    }

    /** They go on around where she stood when she leaves, and out when she falls weak. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void theyStayWhenSheLeavesAndGoOutWhenSheIsWeak(GameTestHelper helper) {
        Scene scene = new Scene(helper, 485);
        ServerPlayer player = scene.player(0, 8);
        player.setInvulnerable(true);
        Boss boss =
                morwenna(
                        scene, // Slower ones, or they would be over before she can leave.
                        "\"dance\": {\"settings\": {\"seconds\": 1.6, \"rings\": {\"beat_seconds\": 2}}}");
        Vec3 stood = boss.position();
        // The lift, one pair of waves, her hands coming down, and three seconds spent.
        int free = 20 + 32 + 24 + 60 + 3;
        scene.after(
                ARRIVED,
                () -> {
                    boss.fight().join(player.getUUID(), scene.level.getGameTime());
                    cast(scene, boss, "dance");
                });
        scene.after(
                ARRIVED + free,
                () -> {
                    scene.check(rings(scene).size() == 1, "They still spread");
                    scene.check(!boss.attacks().isBusy(), "She is free");
                    cast(scene, boss, "teleport");
                });
        scene.after(
                ARRIVED + free + 40,
                () -> {
                    scene.check(boss.position().distanceTo(stood) > 4, "She left");
                    scene.check(rings(scene).size() == 1, "They stay");
                    scene.check(
                            rings(scene).get(0).position().distanceTo(stood) < 1, "Where she was");
                    boss.expose(60);
                });
        scene.after(
                ARRIVED + free + 43,
                () -> {
                    scene.check(rings(scene).isEmpty(), "Out");
                    scene.end();
                });
    }

    /** The game stops if anything leaves a chunk while it is unloaded. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void herChunkIsUnloadedWhileTheyBurn(GameTestHelper helper) {
        Scene scene = new Scene(helper, 491);
        Boss boss = withRings(scene);
        // Several, as the game only notices if there is more to go through.
        List<Cow> cows = new ArrayList<>();
        scene.after(
                ARRIVED,
                () -> {
                    cast(scene, boss, "answer");
                    for (int i = 0; i < 4; i++) {
                        cows.add(cow(scene, around(boss, i, 1.5)));
                    }
                });
        scene.after(ARRIVED + 45, scene::release);
        helper.onEachTick(() -> {
            if (boss.isRemoved()) {
                scene.check(rings(scene).isEmpty(), "Nothing of it stays");
                scene.end();
            }
        });
    }

    /** Three players, one of them running: each wave has a circle for each. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 400)
    public void everyWaveMarksACircleForEveryone(GameTestHelper helper) {
        Scene scene = new Scene(helper, 486);
        ServerPlayer[] players = {
            scene.player(-14, 10), scene.player(14, 12), scene.player(8, -12)
        };
        Boss boss = morwenna(scene, "");
        for (ServerPlayer player : players) {
            player.setInvulnerable(true);
        }
        Set<Pillar> seen = new HashSet<>();
        List<String> waves = new ArrayList<>();
        int[] ahead = new int[1];
        int[] tick = new int[1];
        scene.after(
                ARRIVED,
                () -> {
                    for (ServerPlayer player : players) {
                        boss.fight().join(player.getUUID(), scene.level.getGameTime());
                    }
                    cast(scene, boss, "dance");
                });
        helper.onEachTick(() -> {
            int since = ++tick[0] - ARRIVED;
            if (since > 0) {
                double z = -12 + 8 * Math.abs((since * 0.2 / 8) % 2 - 1);
                scene.move(players[2], scene.spot(8, z));
            }
            List<Pillar> now = pillars(scene).stream().filter(seen::add).toList();
            if (now.isEmpty()) {
                return;
            }
            scene.check(now.size() == 3, "One each: " + now.size());
            StringBuilder wave = new StringBuilder();
            for (int i = 0; i < 3; i++) {
                Vec3 at = players[i].position();
                double nearest =
                        now.stream().mapToDouble(p -> p.position().distanceTo(at)).min().orElse(99);
                // The runner goes 3.2 blocks in the 16 ticks until it burns.
                scene.check(nearest < (i == 2 ? 4 : 0.6), "Player " + i + ": " + nearest);
                wave.append(nearest > 2 ? 'a' : '.');
            }
            waves.add(wave.toString());
            ahead[0] += wave.charAt(2) == 'a' ? 1 : 0;
        });
        scene.after(
                ARRIVED + 20 + 192 + 5,
                () -> {
                    scene.check(waves.size() == 12, "Twelve waves: " + waves);
                    scene.check(ahead[0] >= 4, "Also where the runner is heading: " + waves);
                    scene.end();
                });
    }

    /** One circle, seen by someone who gets out of its way. */
    private record Danger(Vec3 at, double radius, boolean burns) {}

    /**
     * Five players side by side, late in the fight, who do no more than walk to the nearest free
     * ground after a fifth of a second: nobody has to be hit.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 500)
    public void fiveTogetherCanGetOutOfEveryWave(GameTestHelper helper) {
        Scene scene = new Scene(helper, 487);
        Boss boss = morwenna(scene, "");
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            players.add(scene.player(-1.6 + 0.8 * i, 12 + 0.7 * (i % 2)));
        }
        scene.after(
                ARRIVED,
                () -> {
                    boss.setHealth(boss.getMaxHealth() * 0.2F);
                    players.forEach(p -> boss.fight().join(p.getUUID(), scene.level.getGameTime()));
                });
        int start = ARRIVED + 60;
        scene.after(start, () -> cast(scene, boss, "dance"));
        int[] tick = new int[1];
        Set<Pillar> seen = new HashSet<>();
        helper.onEachTick(() -> {
            if (++tick[0] <= start || !((MorwennaBehavior) boss.behavior()).isDancing()) {
                return;
            }
            List<Danger> dangers = new ArrayList<>();
            for (Pillar pillar : pillars(scene)) {
                seen.add(pillar);
                if (pillar.age() >= 4) {
                    dangers.add(
                            new Danger(
                                    pillar.position(),
                                    // To the corner of a player.
                                    pillar.width() / 2 + 0.43,
                                    pillar.age() >= pillar.warnTicks()));
                }
            }
            for (ServerPlayer player : players) {
                dodge(scene, player, dangers);
                scene.near(
                        player.getHealth(),
                        20,
                        0.01,
                        "Hit at "
                                + (tick[0] - start)
                                + " of "
                                + players.stream()
                                        .map(p -> p.position().subtract(boss.position()))
                                        .toList()
                                + " by "
                                + pillars(scene).stream()
                                        .map(p ->
                                                p.age()
                                                        + " "
                                                        + p.position().subtract(boss.position()))
                                        .toList());
            }
        });
        scene.after(
                start + 215,
                () -> {
                    // Twelve waves at five players who drift apart, and further ones near them.
                    scene.check(seen.size() > 60, "It is hard late: " + seen.size());
                    scene.end();
                });
    }

    private static void dodge(Scene scene, ServerPlayer player, List<Danger> dangers) {
        Vec3 here = player.position();
        if (free(here, dangers)) {
            return;
        }
        for (double away = 0.25; away < 8; away += 0.25) {
            for (int i = 0; i < 24; i++) {
                double angle = i * Mth.TWO_PI / 24;
                Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                Vec3 there = here.add(way.scale(away));
                if (free(there, dangers) && open(here, way, away, dangers)) {
                    scene.move(player, here.add(way.scale(Math.min(WALK, away))));
                    return;
                }
            }
        }
    }

    private static boolean free(Vec3 at, List<Danger> dangers) {
        return dangers.stream().noneMatch(d -> across(at, d.at()) < d.radius());
    }

    private static boolean open(Vec3 from, Vec3 way, double away, List<Danger> dangers) {
        for (double s = WALK; s < away; s += WALK) {
            Vec3 at = from.add(way.scale(s));
            if (dangers.stream().anyMatch(d -> d.burns() && across(at, d.at()) < d.radius())) {
                return false;
            }
        }
        return true;
    }

    private static double across(Vec3 one, Vec3 other) {
        return one.subtract(other).horizontalDistance();
    }
}
