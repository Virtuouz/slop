package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;

/**
 * For every move that marks an area, at both boss sizes: someone in the middle of it who notices
 * after 0.3 s and walks away at a player's speed isn't hurt.
 */
public final class AvoidanceGameTest implements FabricGameTest {
    private static final double WALK = 4.317 / 20;
    private static final int NOTICE = 6;
    // Entities in a newly loaded place take a moment to tick.
    private static final int START = 60;
    private static final int END = START + 250;

    /** Which way the victim walks to get out. */
    private enum Way {
        /** Straight away from the boss. */
        BACK,
        /** Sideways, toward the boss's left, which is where its sweeps end. */
        ACROSS
    }

    private record Marked(int boss, String move, Way way) {}

    private static final List<Marked> MOVES =
            List.of(
                    new Marked(0, "cataclysm", Way.BACK),
                    new Marked(0, "lunge", Way.ACROSS),
                    new Marked(0, "magma_breath", Way.ACROSS),
                    new Marked(0, "ember_spit", Way.BACK),
                    new Marked(0, "fissure", Way.ACROSS),
                    new Marked(1, "chain_drag", Way.ACROSS),
                    new Marked(1, "grasping_dead", Way.ACROSS),
                    new Marked(2, "arrow_rain", Way.ACROSS),
                    new Marked(2, "soul_lance", Way.ACROSS),
                    new Marked(2, "bone_prison", Way.ACROSS),
                    new Marked(3, "web_pounce", Way.ACROSS),
                    new Marked(3, "silk_lash", Way.ACROSS),
                    new Marked(3, "ambush", Way.ACROSS),
                    new Marked(4, "veil", Way.ACROSS),
                    new Marked(4, "void_pull", Way.ACROSS),
                    new Marked(5, "potion_bolt", Way.ACROSS),
                    new Marked(5, "triple_hex", Way.ACROSS),
                    new Marked(5, "smoke_step", Way.BACK),
                    new Marked(6, "iron_halo", Way.BACK),
                    new Marked(6, "blood_sigil", Way.BACK));

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = END + 10, batch = "avoid_netherite")
    public void netheriteMovesCanBeWalkedOutOf(GameTestHelper helper) {
        everyMove(helper, Tier.NETHERITE, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = END + 10, batch = "avoid_nether_star")
    public void netherStarMovesCanBeWalkedOutOf(GameTestHelper helper) {
        everyMove(helper, Tier.NETHER_STAR, MOVES.size());
    }

    /** Its blast reaches twice as far, and it warns for as long as that takes to walk. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = END + 10, batch = "avoid_charged")
    public void chargedCataclysmCanBeWalkedOutOf(GameTestHelper helper) {
        List<String> failed = new ArrayList<>();
        Marked blast = MOVES.getFirst();
        walkOut(helper, Tier.NETHERITE, blast, 2 * MOVES.size(), true, failed);
        walkOut(helper, Tier.NETHER_STAR, blast, 2 * MOVES.size() + 1, true, failed);
        allEscaped(helper, failed);
    }

    private static void everyMove(GameTestHelper helper, Tier tier, int firstArena) {
        List<String> failed = new ArrayList<>();
        for (int i = 0; i < MOVES.size(); i++) {
            walkOut(helper, tier, MOVES.get(i), firstArena + i, false, failed);
        }
        allEscaped(helper, failed);
    }

    private static void allEscaped(GameTestHelper helper, List<String> failed) {
        helper.runAtTickTime(
                END,
                () -> {
                    helper.assertTrue(failed.isEmpty(), "not escaped: " + failed);
                    helper.succeed();
                });
    }

    private static void walkOut(
            GameTestHelper helper,
            Tier tier,
            Marked marked,
            int number,
            boolean charged,
            List<String> failed) {
        Arena.Boss kind = Arena.Boss.ALL.get(marked.boss);
        Keyword title = kind.title();
        String move = marked.move;
        Arena arena = Arena.at(helper.getLevel(), number, 44);
        Mob boss = arena.boss(kind, tier, 0, 0);
        if (charged) {
            CompoundTag saved = boss.saveWithoutId(new CompoundTag());
            saved.putBoolean("powered", true);
            boss.load(saved);
        }
        TestMobs.onlyMoves(boss, title);
        double half = boss.getBbWidth() / 2;
        double growth = boss.getScale() / Behaviors.designSize(title);
        double z =
                switch (move) {
                    case "cataclysm", "smoke_step", "iron_halo" -> half + 0.6;
                    // Halfway out along the breath, and inside the arc of the strand.
                    case "magma_breath" -> Math.max(half + 1, 3 * growth);
                    case "silk_lash" -> Math.max(half + 1, 5);
                    default -> half + 6;
                };
        Mob cow = arena.victim(0, z);
        Vec3[] way = {marked.way == Way.BACK ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0)};
        long[] started = {Long.MAX_VALUE};
        double[] far = {Double.MAX_VALUE};
        boolean graves = move.equals("grasping_dead");
        if (graves) {
            // Its dead have to fall first, to leave a grave.
            helper.runAtTickTime(START - 10, () -> Behaviors.startMove(boss, "raise_dead"));
        }
        int begins = graves ? START + 80 : START;
        if (graves) {
            helper.runAtTickTime(START + 45, () -> cow.moveTo(openGrave(helper, boss)));
        }
        helper.runAtTickTime(
                begins,
                () -> {
                    boss.setTarget(cow);
                    long now = helper.getLevel().getGameTime();
                    if (graves && cow.getX() < boss.getX()) {
                        // The grave is where one of its dead fell. Out of it away from the boss,
                        // not through its body, which would shove the walker back into it.
                        way[0] = way[0].scale(-1);
                    }
                    if (move.equals("blood_sigil")) {
                        // On the ring, between two points of the star, walking in off the line.
                        double angle = Math.toRadians(now * 37 % 72 + 36);
                        Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                        cow.moveTo(boss.position().add(out.scale(7 * growth)));
                        way[0] = out.scale(-1);
                        far[0] = 0.6 * growth + 0.6;
                    } else if (move.equals("bone_prison")) {
                        // Toward the gap, which players can see and this can't.
                        boss.getRandom().setSeed(7);
                        double angle = RandomSource.create(7).nextDouble() * Math.PI * 2;
                        way[0] = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                    }
                    if (move.equals("void_pull")) {
                        // Away from the hole, which opens to one side.
                        boss.getRandom().setSeed(7);
                        boolean left = RandomSource.create(7).nextBoolean();
                        way[0] = new Vec3(left ? 1 : -1, 0, 0);
                    }
                    helper.assertTrue(Behaviors.startMove(boss, move), "starts " + move);
                    TestMobs.onlyMoves(boss, title);
                    started[0] = now;
                });
        double[] walked = {0};
        helper.onEachTick(() -> {
            long age = helper.getLevel().getGameTime() - started[0];
            if (graves) {
                // Only the move is on trial, not the claws of the dead it raises.
                helper.getLevel()
                        .getEntitiesOfClass(
                                Zombie.class,
                                boss.getBoundingBox().inflate(24),
                                zombie -> zombie != boss)
                        .forEach(zombie -> zombie.setNoAi(true));
            }
            if (!cow.isAlive() || age < NOTICE || age > 140 || walked[0] >= far[0]) {
                return;
            }
            // Shoves and pulls still move it.
            Vec3 pushed = cow.getDeltaMovement().multiply(1, 0, 1);
            cow.setPos(cow.position().add(way[0].scale(WALK)).add(pushed));
            cow.setDeltaMovement(pushed.scale(0.546));
            walked[0] += WALK;
        });
        helper.runAtTickTime(
                END - 1,
                () -> {
                    if (cow.getHealth() < 1000) {
                        failed.add(move + " took " + (1000 - cow.getHealth()));
                    }
                    helper.getLevel()
                            .getEntitiesOfClass(
                                    Mob.class,
                                    boss.getBoundingBox().inflate(40),
                                    mob -> mob != boss && mob != cow)
                            .forEach(Mob::discard);
                    arena.close(boss, cow);
                });
    }

    /** Kills one of the raised dead and leaves no others. Returns where its grave is. */
    private static Vec3 openGrave(GameTestHelper helper, Mob boss) {
        List<Zombie> dead =
                helper.getLevel()
                        .getEntitiesOfClass(
                                Zombie.class,
                                boss.getBoundingBox().inflate(24),
                                zombie -> zombie != boss);
        helper.assertTrue(!dead.isEmpty(), "raised its dead");
        Vec3 spot = dead.getFirst().position();
        dead.getFirst().kill();
        dead.stream().skip(1).forEach(Zombie::discard);
        return spot;
    }
}
