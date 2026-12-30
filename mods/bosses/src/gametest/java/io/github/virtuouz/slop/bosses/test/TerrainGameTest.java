package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Terrain;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

public final class TerrainGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 190)
    public void sealedKnightBreaksOff(GameTestHelper helper) {
        Scene scene = new Scene(helper, 784);
        Boss boss = scene.boss("aveline", 0.5, 0.5);
        ServerPlayer player = scene.player(5.5, 0.5);
        seal(scene);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    boss.fight().join(player.getUUID(), scene.level.getGameTime());
                    boss.setTarget(player);
                });
        scene.after(
                Scene.ARRIVED + 100,
                () -> {
                    scene.check(
                            player.getHealth() == player.getMaxHealth(), "struck through stone");
                    scene.check(!boss.fight().engaged(), "still fighting inside a sealed box");
                    scene.end();
                });
    }

    private static void seal(Scene scene) {
        for (BlockPos p :
                BlockPos.betweenClosed(
                        scene.floor.offset(-2, 1, -2), scene.floor.offset(2, 6, 2))) {
            BlockPos d = p.subtract(scene.floor);
            if (Math.abs(d.getX()) == 2 || Math.abs(d.getZ()) == 2 || d.getY() == 6) {
                Arena.set(scene.level, p, Blocks.STONE.defaultBlockState());
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 140)
    public void aWallCanStillStopTheBlowDuringItsWindup(GameTestHelper helper) {
        Scene scene = new Scene(helper, 785);
        Boss boss = scene.still("aveline", 0.5, 0.5);
        ServerPlayer player = scene.player(0.5, 4.5);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    boss.setTarget(player);
                    scene.check(boss.attacks().cast("first") == null, "the cut never began");
                });
        scene.after(Scene.ARRIVED + 2, () -> fill(scene, Blocks.STONE, -2, 1, 2, 2, 5, 2));
        scene.after(
                Scene.ARRIVED + 60,
                () -> {
                    scene.check(
                            player.getHealth() == player.getMaxHealth(),
                            "a committed blow went through a new wall");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 220)
    public void aPauseIsNotAWedge(GameTestHelper helper) {
        Scene scene = new Scene(helper, 786);
        Boss boss = scene.boss("aveline", 0.5, 0.5);
        ServerPlayer player = scene.player(5.5, 0.5);
        seal(scene);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    boss.fight().join(player.getUUID(), scene.level.getGameTime());
                    boss.setTarget(player);
                    boss.expose(130);
                });
        scene.after(
                Scene.ARRIVED + 105,
                () -> {
                    scene.check(boss.fight().engaged(), "lost the fight while kneeling");
                    scene.check(
                            boss.terrain().reason() == Terrain.Reason.DELIBERATE_PAUSE,
                            "counted kneeling against her");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 140)
    public void theWideBlowCanGoToAnotherFighter(GameTestHelper helper) {
        Scene scene = new Scene(helper, 787);
        Boss boss = scene.still("aveline", 0.5, 0.5);
        ServerPlayer high = scene.player(5.5, 0.5);
        ServerPlayer near = scene.player(0.5, 3.5);
        fill(scene, Blocks.STONE, 5, 1, 0, 5, 3, 0);
        scene.move(high, scene.spot(5.5, 0.5).add(0, 3, 0));
        TrialAttacks.give(
                boss,
                """
                {'choice': {'nobody_alone_seconds': 6, 'rules': {'wide':
                    {'sort': 'wide', 'at_least': 1, 'of': 2, 'players': [2, 4]}}},
                 'first_pause_seconds': 0, 'phases': {'1': {'pause_seconds': 0}},
                 'attacks': {
                   'over': {'kind': 'slop_bosses:move', 'weight': 1, 'others_between': 0,
                     'settings': {'damage': 1, 'strokes': [{'up': 3, 'plain': {'ticks': 20, 'hits': [10], 'reach': 6}}]}},
                   'around': {'kind': 'slop_bosses:move', 'weight': 1, 'sorts': ['wide'],
                     'settings': {'damage': 1, 'strokes': [{'plain': {'ticks': 20, 'hits': [10], 'reach': 6}}]}}}}
                """);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    boss.fight().join(high.getUUID(), scene.level.getGameTime());
                    boss.fight().join(near.getUUID(), scene.level.getGameTime());
                    boss.setTarget(high);
                    boss.setNoAi(false);
                });
        scene.after(
                Scene.ARRIVED + 5,
                () -> scene.check(boss.attacks().running().contains("over"), "no overhead attack"));
        scene.after(
                Scene.ARRIVED + 35,
                () -> {
                    scene.check(
                            boss.attacks().running().contains("around"), "forgot the wide attack");
                    scene.check(
                            near.getHealth() < near.getMaxHealth(),
                            "never turned to the reachable player");
                    scene.end();
                });
    }

    private enum Fixture {
        ONE,
        TWO,
        THREE,
        FIVE,
        BOX,
        SLIT,
        DOOR,
        LOW,
        STAIRS,
        SHALLOW,
        DEEP,
        WELL,
        SHALLOW_EXIT,
        DEEP_EXIT,
        WELL_EXIT,
        NEW_WALL
    }

    private static void fill(
            Scene scene, Block block, int x, int y, int z, int endX, int endY, int endZ) {
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(x, y, z), scene.floor.offset(endX, endY, endZ))) {
            Arena.set(scene.level, pos, block.defaultBlockState());
        }
    }

    private static int build(Scene scene, Fixture fixture) {
        fill(scene, Blocks.AIR, -6, 1, -5, 16, 8, 5);
        fill(scene, Blocks.BEDROCK, -4, -5, -4, 4, 0, 4);
        switch (fixture) {
            case ONE, TWO, THREE, FIVE -> {
                int n = fixture == Fixture.FIVE ? 5 : fixture.ordinal() + 1;
                fill(scene, Blocks.STONE, 8, 1, 0, 8, n, 0);
                return n;
            }
            case BOX -> {
                fill(scene, Blocks.STONE, 7, 1, -1, 9, 3, 1);
                fill(scene, Blocks.AIR, 8, 1, 0, 8, 2, 0);
            }
            case LOW, SLIT, DOOR -> {
                fill(scene, Blocks.STONE, 4, 1, -4, 4, 7, 4);
                if (fixture == Fixture.LOW) {
                    fill(scene, Blocks.AIR, 4, 1, -2, 4, 2, 2);
                } else {
                    fill(
                            scene,
                            Blocks.AIR,
                            4,
                            fixture == Fixture.SLIT ? 2 : 1,
                            0,
                            4,
                            fixture == Fixture.SLIT ? 2 : 6,
                            0);
                }
            }
            case STAIRS -> {
                for (int i = 1; i <= 3; i++) {
                    fill(scene, Blocks.STONE, 2 + i, i, -4, 10, i, 4);
                }
                return 3;
            }
            case NEW_WALL -> {}
            default -> {
                int depth =
                        switch (fixture) {
                            case SHALLOW, SHALLOW_EXIT -> 1;
                            case DEEP, DEEP_EXIT -> 2;
                            default -> 4;
                        };
                fill(scene, Blocks.WATER, -3, -depth, -3, 3, -1, 3);
                fill(scene, Blocks.AIR, -3, 0, -3, 3, 0, 3);
                if (fixture.name().endsWith("_EXIT")) {
                    for (int i = 1; i <= depth; i++) {
                        fill(scene, Blocks.STONE, i, -depth, -1, i, i - depth - 1, 1);
                    }
                }
            }
        }
        return 0;
    }

    private static final class Trial {
        private final Scene scene;
        private final List<ServerPlayer> players;
        private final String name;
        private Boss boss;
        private Vec3 start;
        private int active;
        private boolean moved;
        private boolean attack;
        private boolean response;
        private boolean reason;
        private int queries;
        private long nanos;

        Trial(GameTestHelper helper, String type, boolean pair) {
            scene = new Scene(helper, 784);
            name = type;
            players =
                    pair
                            ? List.of(scene.player(8, 0), scene.player(9, 1))
                            : List.of(scene.player(8, 0));
            for (ServerPlayer player : players) {
                player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                player.setGameMode(GameType.CREATIVE);
            }
            int tick = 1;
            for (Fixture fixture : Fixture.values()) {
                scene.after(tick, () -> prepare(fixture));
                scene.after(tick + 95, () -> begin(fixture));
                for (int j = 1; j <= 150; j++) {
                    int age = j;
                    scene.after(tick + 95 + j, () -> observe(fixture, age));
                }
                tick += 250;
            }
            scene.after(
                    tick,
                    () -> {
                        LoggerFactory.getLogger("terrain")
                                .info(
                                        "{} {} players: {} path requests, {} ns over {} encounter ticks",
                                        name,
                                        players.size(),
                                        queries,
                                        nanos,
                                        150 * Fixture.values().length);
                        scene.end();
                    });
        }

        private void prepare(Fixture fixture) {
            int height = build(scene, fixture);
            for (ServerPlayer player : players) {
                player.setHealth(1000);
                scene.move(player, scene.spot(8.5, 0.5).add(0, height, 0));
            }
            boss = scene.still(name, 0.5, 0.5);
            boss.getRandom().setSeed(784);
            boss.attacks().setChance(bound -> 0);
            boss.terrain().measure();
            active = 0;
            moved = attack = response = reason = false;
        }

        private void begin(Fixture fixture) {
            if (fixture == Fixture.NEW_WALL) {
                for (ServerPlayer player : players) {
                    scene.move(player, scene.spot(16, 0.5));
                }
            }
            if (players.size() > 1) {
                scene.move(players.getLast(), scene.spot(-5, 3));
            }
            for (ServerPlayer player : players) {
                player.setGameMode(GameType.SURVIVAL);
                boss.fight().join(player.getUUID(), scene.level.getGameTime());
            }
            boss.setTarget(players.getFirst());
            boss.setNoAi(false);
            start = boss.position();
        }

        private void observe(Fixture fixture, int age) {
            Terrain plan = boss.terrain();
            if (age == 14 && fixture == Fixture.NEW_WALL) {
                start = boss.position();
                moved = false;
                fill(scene, Blocks.STONE, 6, 1, -4, 6, 7, 4);
            }
            String what =
                    name
                            + " "
                            + players.size()
                            + " "
                            + fixture
                            + " "
                            + plan.reason()
                            + " "
                            + plan.response();
            if (fixture == Fixture.BOX) {
                scene.check(
                        players.getFirst().getHealth() == 1000, what + " damaged through stone");
            }
            moved |= boss.position().subtract(start).horizontalDistance() > 1.5;
            attack |= boss.attacks().isBusy();
            reason |=
                    plan.reason() != Terrain.Reason.NONE
                            && plan.reason() != Terrain.Reason.DELIBERATE_PAUSE;
            response |=
                    switch (plan.response()) {
                        case ANGLE, SWIM, JUMP, RETARGET, RETURN -> true;
                        default -> false;
                    };
            if (plan.reason() != Terrain.Reason.DELIBERATE_PAUSE) {
                active++;
            }
            if (!moved && !attack && boss.fight().engaged()) {
                scene.check(active < 20 || reason, what + " no diagnosis");
                scene.check(active < 60 || response, what + " repeated approach");
                scene.check(active < 100, what + " no result");
            }
            if (age == 150) {
                scene.check(
                        moved || attack || !boss.fight().engaged(),
                        what + " no result after pauses");
                if (name.equals("aveline") && players.size() == 1 && fixture == Fixture.DEEP) {
                    scene.check(
                            !boss.isInWater() && boss.getY() >= scene.spot(0, 0).y,
                            what + " never got out " + boss.position());
                }
                queries += plan.queries();
                nanos += plan.nanos();
                boss.giveUp();
                boss.discard();
                players.forEach(player -> player.setGameMode(GameType.CREATIVE));
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 4100)
    public void avelineWithTwoPlayers(GameTestHelper helper) {
        new Trial(helper, "aveline", true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 4100)
    public void avelineWithOnePlayer(GameTestHelper helper) {
        new Trial(helper, "aveline", false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 4100)
    public void morwennaBeastWithTwoPlayers(GameTestHelper helper) {
        new Trial(helper, "morwenna_beast", true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 4100)
    public void morwennaBeastWithOnePlayer(GameTestHelper helper) {
        new Trial(helper, "morwenna_beast", false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 4100)
    public void bulaWithTwoPlayers(GameTestHelper helper) {
        new Trial(helper, "bula", true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 4100)
    public void bulaWithOnePlayer(GameTestHelper helper) {
        new Trial(helper, "bula", false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 200)
    public void glassBreaksWithWarning(GameTestHelper helper) {
        cage(helper, "aveline", Blocks.GLASS, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 200)
    public void obsidianBreaksWithWarning(GameTestHelper helper) {
        cage(helper, "aveline", Blocks.OBSIDIAN, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 200)
    public void beastBreaksOut(GameTestHelper helper) {
        cage(helper, "morwenna_beast", Blocks.GLASS, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 200)
    public void bulaBreaksOut(GameTestHelper helper) {
        cage(helper, "bula", Blocks.GLASS, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 200)
    public void mixedWallSpareChest(GameTestHelper helper) {
        cage(helper, "aveline", Blocks.GLASS, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "no_grief", timeoutTicks = 200)
    public void noGriefMeansReset(GameTestHelper helper) {
        Scene scene = new Scene(helper, 789);
        var rule = scene.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean before = rule.get();
        Boss boss = scene.still("aveline", 0.5, 0.5);
        ServerPlayer player = scene.player(6.5, 0.5);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    wall(scene, boss, player, Blocks.GLASS, false);
                    corridor(scene);
                    rule.set(false, scene.level.getServer());
                });
        scene.after(
                Scene.ARRIVED + 110,
                () -> {
                    rule.set(before, scene.level.getServer());
                    scene.check(
                            scene.level.getBlockState(scene.floor.offset(3, 2, 0)).is(Blocks.GLASS),
                            "griefing disabled");
                    scene.check(!boss.fight().engaged(), "did not reset");
                    scene.end();
                });
    }

    private static void place(ServerPlayer player, BlockPos pos, Block block) {
        BlockItem item = (BlockItem) block.asItem();
        item.place(
                new BlockPlaceContext(
                        player,
                        InteractionHand.MAIN_HAND,
                        item.getDefaultInstance(),
                        new BlockHitResult(pos.getCenter(), Direction.UP, pos, false)));
    }

    private static void wall(
            Scene scene, Boss boss, ServerPlayer player, Block block, boolean mixed) {
        boss.fight().join(player.getUUID(), scene.level.getGameTime());
        boss.setTarget(player);
        boss.setNoAi(false);
        for (int y = 1; y <= (boss.getBbHeight() > 10 ? 25 : 7); y++)
            for (int z = -3; z <= 3; z++) {
                BlockPos at = scene.floor.offset(3, y, z);
                if (mixed && z == -1) Arena.set(scene.level, at, Blocks.STONE.defaultBlockState());
                else place(player, at, mixed && z == 1 && y == 1 ? Blocks.CHEST : block);
            }
        scene.check(
                scene.level.getBlockState(scene.floor.offset(3, 2, 0)).is(block), "wall missing");
    }

    private static void cage(GameTestHelper helper, String kind, Block block, boolean mixed) {
        Scene scene = new Scene(helper, 788);
        Boss boss = scene.still(kind, 0.5, 0.5);
        boss.getRandom().setSeed(784);
        boss.finishArrival();
        ServerPlayer player = scene.player(6.5, 0.5);
        ServerPlayer near = scene.player(4.6, 0.5);
        if (kind.equals("bula")) {
            scene.move(near, scene.spot(4.6, 0.5).add(0, 8, 0));
        }
        BlockPos center = scene.floor.offset(3, kind.equals("bula") ? 10 : 2, 0);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    wall(scene, boss, player, block, mixed);
                    if (mixed) {
                        var chest =
                                (ChestBlockEntity)
                                        scene.level.getBlockEntity(center.south().below());
                        chest.setItem(0, Items.APPLE.getDefaultInstance());
                    }
                    boss.fight().join(near.getUUID(), scene.level.getGameTime());
                    for (BlockPos p :
                            BlockPos.betweenClosed(
                                    scene.floor.offset(-3, 1, -3),
                                    scene.floor.offset(2, kind.equals("bula") ? 25 : 7, 3))) {
                        BlockPos d = p.subtract(scene.floor);
                        if (d.getX() == -3
                                || Math.abs(d.getZ()) == 3
                                || d.getY() == (kind.equals("bula") ? 25 : 7)) {
                            if (mixed || kind.equals("bula"))
                                Arena.set(scene.level, p, Blocks.STONE.defaultBlockState());
                            else place(player, p.immutable(), block);
                        }
                    }
                });
        int[] warned = {0};
        for (int i = 1; i <= 120; i++) {
            scene.after(
                    Scene.ARRIVED + i,
                    () -> {
                        if (scene.level.getBlockState(center).isAir()) {
                            scene.check(warned[0] == 20, "warning lasted " + warned[0]);
                            scene.check(
                                    !scene.level
                                            .getEntitiesOfClass(
                                                    ItemEntity.class,
                                                    new AABB(center).inflate(3),
                                                    item -> item.getItem().is(block.asItem()))
                                            .isEmpty(),
                                    "missing block drop");
                            scene.check(
                                    near.getHealth() < near.getMaxHealth()
                                            && near.getDeltaMovement().x > 0,
                                    "no debris hit or push "
                                            + near.getHealth()
                                            + " "
                                            + near.getDeltaMovement());
                            scene.check(
                                    player.getHealth() == player.getMaxHealth(),
                                    "debris reached too far");
                            if (mixed) {
                                scene.check(
                                        scene.level.getBlockState(center.north()).is(Blocks.STONE),
                                        "arena lost");
                                scene.check(
                                        scene.level
                                                .getBlockState(center.south().below())
                                                .is(Blocks.CHEST),
                                        "chest lost");
                                var chest =
                                        (ChestBlockEntity)
                                                scene.level.getBlockEntity(center.south().below());
                                scene.check(chest.getItem(0).is(Items.APPLE), "contents lost");
                            }
                            scene.end();
                            return;
                        }
                        if (boss.terrain().response() == Terrain.Response.BREAK_OUT) warned[0]++;
                    });
        }
        scene.after(
                Scene.ARRIVED + 121,
                () ->
                        scene.check(
                                false,
                                "still boxed "
                                        + boss.terrain().describe(boss)
                                        + " at "
                                        + boss.position().subtract(scene.spot(0, 0))
                                        + " "
                                        + boss.attacks().running()
                                        + " warned "
                                        + warned[0]));
    }

    private static void corridor(Scene scene) {
        fill(scene, Blocks.STONE, -15, 1, -3, 12, 7, -3);
        fill(scene, Blocks.STONE, -15, 1, 3, 12, 7, 3);
        fill(scene, Blocks.STONE, -15, 7, -2, 12, 7, 2);
        fill(scene, Blocks.STONE, -15, 1, -2, -15, 6, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "terrain", timeoutTicks = 200)
    public void corridorWallAndReplacedBlock(GameTestHelper helper) {
        Scene scene = new Scene(helper, 790);
        Boss boss = scene.still("aveline", 0.5, 0.5);
        ServerPlayer player = scene.player(6.5, 0.5);
        BlockPos center = scene.floor.offset(3, 2, 0);
        ServerPlayer behind = scene.player(5.1, 0.5);
        scene.after(
                Scene.ARRIVED,
                () -> {
                    wall(scene, boss, player, Blocks.GLASS, false);
                    corridor(scene);
                    fill(scene, Blocks.STONE, 4, 1, -2, 4, 6, 2);
                    Arena.set(scene.level, center.north(), Blocks.AIR.defaultBlockState());
                    Arena.set(scene.level, center.north(), Blocks.GLASS.defaultBlockState());
                });
        scene.after(
                Scene.ARRIVED + 105,
                () -> {
                    scene.check(scene.level.getBlockState(center).isAir(), "corridor shut");
                    scene.check(
                            behind.getHealth() == behind.getMaxHealth(),
                            "debris crossed the intact second wall");
                    scene.check(
                            scene.level.getBlockState(center.north()).is(Blocks.GLASS),
                            "replacement inherited placement");
                    scene.end();
                });
    }
}
