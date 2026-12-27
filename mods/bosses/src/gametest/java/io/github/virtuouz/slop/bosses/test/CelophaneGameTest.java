package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beam.BeamClock;
import io.github.virtuouz.slop.bosses.beam.BeamCover;
import io.github.virtuouz.slop.bosses.beam.BeamDefinition;
import io.github.virtuouz.slop.bosses.beam.BeamFootprint;
import io.github.virtuouz.slop.bosses.beam.BeamHandle;
import io.github.virtuouz.slop.bosses.beam.BeamHits;
import io.github.virtuouz.slop.bosses.beam.BeamPath;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.beam.BeamShape;
import io.github.virtuouz.slop.bosses.beam.BeamSource;
import io.github.virtuouz.slop.bosses.beam.GreatBeams;
import io.github.virtuouz.slop.bosses.calling.Callings;
import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival;
import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival.State;
import io.github.virtuouz.slop.bosses.celophane.CelophaneFight;
import io.github.virtuouz.slop.bosses.celophane.DoomFight;
import io.github.virtuouz.slop.bosses.celophane.SkyShard;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Her entrance on a real End island. Each test has a batch of its own: they share the island and
 * what the End remembers.
 */
public final class CelophaneGameTest implements FabricGameTest {
    private static final ResourceLocation DRAGON_SLAIN =
            ResourceLocation.withDefaultNamespace("slain/ender_dragon");
    private static final AABB ISLAND = new AABB(-96, 0, -96, 96, 256, 96);
    private static final BlockPos HOUSE = new BlockPos(20, 0, 16);
    private static final BlockPos ISLAND_HOUSE_MIN = new BlockPos(20, 0, 16);
    private static final BlockPos ISLAND_HOUSE_MAX = new BlockPos(24, 127, 20);

    /** The End with its island loaded and nothing left of an earlier test. */
    static final class Island {
        final GameTestHelper helper;
        final ServerLevel end;
        final Scene scene;

        Island(GameTestHelper helper, int number) {
            this.helper = helper;
            end = helper.getLevel().getServer().getLevel(Level.END);
            scene = new Scene(helper, number);
            chunks().forEach(chunk -> end.setChunkForced(chunk.x, chunk.z, true));
            long giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
            while (!chunks().stream()
                    .allMatch(c -> end.isPositionEntityTicking(c.getWorldPosition()))) {
                if (System.nanoTime() > giveUp) {
                    throw new GameTestAssertException("the End didn't load");
                }
                if (!end.getChunkSource().pollTask()) {
                    LockSupport.parkNanos(100_000);
                }
            }
            clean();
            // She comes after the dragon: a gate of hers asks for it.
            Facts.world(end.getServer()).record(DRAGON_SLAIN);
        }

        private static List<ChunkPos> chunks() {
            return ChunkPos.rangeClosed(new ChunkPos(-5, -5), new ChunkPos(5, 5)).toList();
        }

        private void clean() {
            Scenes.running(end).forEach(run -> Scenes.stop(end, run));
            GreatBeams.running(end).forEach(BeamHandle::cancel);
            ArenaReset.cancel(end);
            CelophaneArrival.forget(end);
            Callings.forgetPresses();
            shards().forEach(ItemEntity::discard);
            celophanes().forEach(Boss::discard);
            end.getDragons().forEach(EnderDragon::discard);
        }

        List<Boss> celophanes() {
            return end.getEntitiesOfClass(
                    Boss.class,
                    ISLAND,
                    boss -> boss.getType() == Bosses.type("celophane") && !boss.isRemoved());
        }

        /** Every shard of the sky that lies about on the island. */
        List<ItemEntity> shards() {
            return end.getEntitiesOfClass(
                    ItemEntity.class,
                    ISLAND.inflate(0, 200, 0),
                    item -> item.getItem().is(SkyShard.item()));
        }

        BlockPos surface(int x, int z) {
            return new BlockPos(x, end.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        }

        ServerPlayer player(double x, double z, GameType mode) {
            ServerPlayer player = scene.player(0, 0);
            player.setGameMode(mode);
            join(player, x, z);
            return player;
        }

        void join(ServerPlayer player, double x, double z) {
            BlockPos at = surface((int) Math.floor(x), (int) Math.floor(z));
            player.teleportTo(end, x, at.getY(), z, 180, 0);
            // No game is there to say it has arrived, and until then nothing can hurt.
            player.hasChangedDimension();
            player.setOnGround(true);
        }

        void leave(ServerPlayer player) {
            Vec3 far = scene.spot(0, 0);
            player.teleportTo(scene.level, far.x, far.y, far.z, 0, 0);
        }

        /** A small house of a player's, returning one of its blocks. */
        BlockPos build() {
            BlockPos base = surface(HOUSE.getX(), HOUSE.getZ());
            for (BlockPos pos : BlockPos.betweenClosed(base, base.offset(4, 3, 4))) {
                Arena.set(end, pos, Blocks.COBBLESTONE.defaultBlockState());
            }
            return base.offset(2, 3, 2).immutable();
        }

        boolean stands(BlockPos pos) {
            return end.getBlockState(pos).is(Blocks.COBBLESTONE);
        }

        Optional<SceneRun> run() {
            return Scenes.running(end).stream()
                    .filter(run -> run.id().getPath().startsWith("celophane"))
                    .findFirst();
        }

        /** What a restart of the server does to all that is going on. */
        void restart() {
            run().ifPresent(run -> Scenes.reload(end, run).orElseThrow());
            // Beams aren't saved.
            GreatBeams.running(end).forEach(BeamHandle::cancel);
            CelophaneArrival.reload(end);
            if (ArenaReset.isRunning(end)) {
                Arena.restart(end);
            }
        }

        Optional<BeamPhase> beam() {
            return GreatBeams.running(end).stream()
                    .filter(beam -> !beam.over())
                    .map(BeamHandle::phase)
                    .findFirst();
        }

        void finish() {
            clean();
            // Nothing built is left to be taken for the island's own.
            BlockPos.betweenClosed(ISLAND_HOUSE_MIN, ISLAND_HOUSE_MAX)
                    .forEach(pos -> {
                        if (end.getBlockState(pos).is(Blocks.COBBLESTONE)) {
                            Arena.set(end, pos, Blocks.AIR.defaultBlockState());
                        }
                    });
            chunks().forEach(c -> end.setChunkForced(c.x, c.z, false));
            scene.end();
        }
    }

    private static void arrivalSetting(boolean on) {
        settings("{\"celophane_after_first_dragon\": " + on + "}");
    }

    static void settings(String json) {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("slop_bosses_arrival.json");
        try {
            Files.writeString(path, json);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ConfigFile.all().forEach(ConfigFile::load);
    }

    static void killDragon(ServerLevel end, boolean killedBefore) {
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(end);
        EndDragonFight fight =
                new EndDragonFight(
                        end,
                        0,
                        new EndDragonFight.Data(
                                false,
                                false,
                                killedBefore,
                                false,
                                Optional.of(dragon.getUUID()),
                                Optional.empty(),
                                Optional.empty()),
                        new BlockPos(3000, 64, 3000));
        fight.setDragonKilled(dragon);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_first", timeoutTicks = 100)
    public void onlyTheFirstDragonOfAWorldCallsHer(GameTestHelper helper) {
        Island island = new Island(helper, 190);
        ServerLevel end = island.end;
        // All within one tick, so that no scene starts meanwhile.
        killDragon(end, true);
        island.scene.check(
                CelophaneArrival.state(end) == State.NONE, "Slain before the mod: nothing");
        killDragon(end, false);
        island.scene.check(CelophaneArrival.state(end) == State.DUE, "The first calls her");
        CelophaneArrival.reload(end);
        island.scene.check(CelophaneArrival.state(end) == State.DUE, "Also after a restart");
        killDragon(end, true);
        island.scene.check(CelophaneArrival.state(end) == State.DUE, "A second changes nothing");
        CelophaneArrival.forget(end);
        arrivalSetting(false);
        try {
            killDragon(end, false);
        } finally {
            arrivalSetting(true);
        }
        island.scene.check(
                CelophaneArrival.state(end) == State.DONE, "Switched off: not later either");
        killDragon(end, false);
        island.scene.check(CelophaneArrival.state(end) == State.DONE, "Stays off");
        island.finish();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_whole", timeoutTicks = 6000)
    public void sheComesAndClearsTheIslandAcrossRestarts(GameTestHelper helper) {
        Island island = new Island(helper, 191);
        ServerLevel end = island.end;
        BlockPos built = island.build();
        ServerPlayer first = island.player(8.5, 40.5, GameType.CREATIVE);
        // Out in the open, under where the column goes.
        ServerPlayer victim = island.player(6.5, 8.5, GameType.SURVIVAL);
        ServerPlayer[] late = new ServerPlayer[1];
        // A dragon summoned right after the first: her beam waits for it.
        EnderDragon second = EntityType.ENDER_DRAGON.create(end);
        second.moveTo(0, 128, 0, 0, 0);
        second.setNoAi(true);
        Facts.world(end.getServer()).clear(DRAGON_SLAIN);
        killDragon(end, false);
        island.scene.check(
                Facts.world(end.getServer()).happened(DRAGON_SLAIN),
                "The dragon is remembered before her scene asks");

        int[] tick = new int[1];
        int[] restarts = new int[1];
        int[] wait = new int[1];
        int[] stage = new int[1];
        boolean[] stood = {true};
        boolean[] doomed = {false};
        boolean[] early = {false};
        helper.onEachTick(() -> {
            tick[0]++;
            // The island's own fight may summon one, as no dragon was ever slain here.
            end.getDragons().stream().filter(d -> d != second).forEach(EnderDragon::discard);
            island.run()
                    .ifPresent(run -> {
                        Optional<BeamPhase> beam = island.beam();
                        if (beam.isPresent() && beam.get() != BeamPhase.COLUMN && stage[0] < 5) {
                            stood[0] &= island.stands(built);
                        }
                        // Out of the sky first; she herself only when it is over.
                        early[0] |=
                                !island.celophanes().isEmpty()
                                        && (stage[0] < 5
                                                || beam.isPresent()
                                                        && beam.get() != BeamPhase.FIRE);
                        if (island.celophanes().stream().anyMatch(Boss::isArriving)) {
                            DoomFight doom =
                                    ((CelophaneFight) island.celophanes().getFirst().behavior())
                                            .doom();
                            doomed[0] |=
                                    doom.start(island.celophanes().getFirst()) || doom.casting();
                        }
                        boolean now =
                                switch (stage[0]) {
                                    // Cracked, and broken.
                                    case 0 -> run.clock() >= 100;
                                    case 1 -> run.clock() >= 180;
                                    // Waiting for the dragon to be gone.
                                    case 2 ->
                                            run.isHolding()
                                                    && run.clock() == 340
                                                    && ++wait[0] > 100;
                                    case 3 ->
                                            beam.equals(Optional.of(BeamPhase.CHARGE))
                                                    && ++wait[0] > 60;
                                    case 4 ->
                                            beam.equals(Optional.of(BeamPhase.COLUMN))
                                                    && ++wait[0] > 60;
                                    // The empty island, coming down, in her place.
                                    case 5 -> run.clock() >= 380;
                                    case 6 ->
                                            run.isHolding() && run.clock() == 430 && ++wait[0] > 40;
                                    case 7 -> run.clock() >= 520;
                                    default -> false;
                                };
                        if (!now) {
                            return;
                        }
                        if (stage[0] == 1) {
                            // A second player comes only now.
                            late[0] = island.player(-8.5, 40.5, GameType.CREATIVE);
                        }
                        if (stage[0] == 2) {
                            island.scene.check(beam.isEmpty(), "No beam while a dragon lives");
                            second.discard();
                        } else {
                            island.restart();
                            restarts[0]++;
                        }
                        stage[0]++;
                        wait[0] = 0;
                    });
            if (stage[0] <= 2 && end.getEntity(second.getUUID()) == null) {
                end.addFreshEntity(second);
            }
        });
        helper.succeedWhen(() -> {
            island.scene.check(
                    CelophaneArrival.state(end) == State.DONE && island.run().isEmpty(),
                    "Not over: stage " + stage[0] + " " + CelophaneArrival.state(end));
            island.scene.check(!ArenaReset.isRunning(end), "Still clearing");
            island.scene.check(restarts[0] == 7, "Restarts " + restarts[0]);
            island.scene.check(stood[0], "Nothing went before the column");
            island.scene.check(!early[0], "She comes down into what her beam has left");
            island.scene.check(!doomed[0], "No Doom before her arrival is over");
            island.scene.check(!island.stands(built), "What was built is gone");
            island.scene.check(late[0] != null && late[0].isAlive(), "The late one");
            island.scene.check(victim.isDeadOrDying(), "Her beam kills");
            List<Boss> there = island.celophanes();
            island.scene.check(there.size() == 1, "Once: " + there);
            Boss boss = there.getFirst();
            island.scene.check(!boss.isArriving(), "Her arrival is over");
            island.scene.near(boss.getZ(), -27.5, 0.6, "Her place");
            BlockPos under = BlockPos.containing(boss.getX(), boss.getY() - 0.5, boss.getZ());
            island.scene.check(
                    end.getBlockState(under).is(Blocks.END_STONE),
                    "On the ground: " + boss.getY() + " " + end.getBlockState(under));
            island.finish();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_empty", timeoutTicks = 6000)
    public void sheWaitsWhileNobodyIsThereAndCanBeCalledOff(GameTestHelper helper) {
        Island island = new Island(helper, 192);
        ServerLevel end = island.end;
        BlockPos built = island.build();
        ServerPlayer player = island.player(8.5, 40.5, GameType.CREATIVE);
        island.scene.check(CelophaneArrival.call(end), "Called");
        island.scene.check(!CelophaneArrival.call(end), "Only once");
        int[] stage = new int[1];
        int[] wait = new int[1];
        int[] clock = new int[1];
        helper.onEachTick(() -> {
            end.getDragons().forEach(EnderDragon::discard);
            Optional<SceneRun> run = island.run();
            switch (stage[0]) {
                case 0 -> {
                    if (run.map(r -> r.clock() >= 100).orElse(false)) {
                        island.leave(player);
                        stage[0]++;
                    }
                }
                case 1 -> {
                    if (++wait[0] == 5) {
                        clock[0] = run.orElseThrow().clock();
                    } else if (wait[0] == 200) {
                        island.scene.check(
                                run.orElseThrow().isPaused()
                                        && run.orElseThrow().clock() == clock[0],
                                "She waits behind the hole");
                        island.scene.check(island.celophanes().isEmpty(), "Not yet down");
                        island.scene.check(
                                CelophaneArrival.heldChunks() == 0, "Nothing held meanwhile");
                        island.join(player, 8.5, 40.5);
                        stage[0]++;
                    }
                }
                case 2 -> {
                    // Gone again in the middle of the charge.
                    if (island.beam().equals(Optional.of(BeamPhase.CHARGE))) {
                        island.leave(player);
                        wait[0] = 0;
                        stage[0]++;
                    }
                }
                case 3 -> {
                    // Long after that beam is spent.
                    if (++wait[0] == 600) {
                        island.scene.check(island.stands(built), "Nothing goes unseen");
                        island.join(player, 8.5, 40.5);
                        stage[0]++;
                    }
                }
                case 4 -> {
                    // It charges again from the start; an operator stops the scene.
                    if (island.beam().equals(Optional.of(BeamPhase.CHARGE))) {
                        Scenes.stop(end, run.orElseThrow());
                        wait[0] = 0;
                        stage[0]++;
                    }
                }
                default -> wait[0]++;
            }
        });
        helper.succeedWhen(() -> {
            island.scene.check(stage[0] == 5 && wait[0] > 60, "Not there yet: stage " + stage[0]);
            island.scene.check(
                    CelophaneArrival.state(end) == State.DONE && island.run().isEmpty(),
                    "Called off");
            island.scene.check(island.celophanes().isEmpty(), "She is gone again");
            island.scene.check(island.beam().isEmpty(), "And her beam");
            island.scene.check(island.stands(built), "Nothing cleared");
            island.scene.check(CelophaneArrival.heldChunks() == 0, "And its chunks let go");
            island.finish();
        });
    }

    /** As in every later visit: she comes down first and strikes from her place. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_return", timeoutTicks = 6000)
    public void laterSheComesDownFirstAndStrikesFromThere(GameTestHelper helper) {
        Island island = new Island(helper, 196);
        ServerLevel end = island.end;
        BlockPos built = island.build();
        island.player(8.5, 40.5, GameType.CREATIVE);
        // The setting is only about the first dragon.
        arrivalSetting(false);
        CelophaneArrival.cameBefore(end);
        CelophaneArrival.call(end);
        List<ResourceLocation> played = new ArrayList<>();
        List<ResourceLocation> beams = new ArrayList<>();
        boolean[] alone = new boolean[1];
        int[] ticks = new int[1];
        helper.onEachTick(() -> {
            end.getDragons().forEach(EnderDragon::discard);
            island.run()
                    .ifPresent(run -> {
                        ticks[0]++;
                        if (!played.contains(run.id())) {
                            played.add(run.id());
                        }
                    });
            for (BeamHandle beam : GreatBeams.running(end)) {
                if (!beams.contains(beam.id())) {
                    beams.add(beam.id());
                }
                alone[0] |= island.celophanes().isEmpty();
            }
        });
        helper.succeedWhen(() -> {
            island.scene.check(
                    CelophaneArrival.state(end) == State.DONE && island.run().isEmpty(),
                    "Playing: " + CelophaneArrival.state(end));
            island.scene.check(!ArenaReset.isRunning(end), "Still clearing");
            arrivalSetting(true);
            island.scene.check(played.equals(List.of(CelophaneArrival.RETURN)), "Scene " + played);
            island.scene.check(beams.equals(List.of(SlopBosses.id("celophane"))), "Beams " + beams);
            island.scene.check(!alone[0], "The beam is hers");
            island.scene.check(ticks[0] > 900, "It takes its time: " + ticks[0]);
            island.scene.check(!island.stands(built), "What was built is gone");
            // Every tower shelters who stands right behind it.
            Vec3 face = island.celophanes().getFirst().position().add(0, 34, 0);
            var cover =
                    GreatBeams.definition(SlopBosses.id("celophane"))
                            .orElseThrow()
                            .effect()
                            .cover();
            for (var spike : SpikeFeature.getSpikesForLevel(end)) {
                Vec3 middle = new Vec3(spike.getCenterX() + 0.5, 0, spike.getCenterZ() + 0.5);
                Vec3 away = middle.subtract(face.x, 0, face.z).normalize();
                Vec3 at = middle.add(away.scale(spike.getRadius() + 1.5));
                if (!end.isLoaded(BlockPos.containing(at.x, 64, at.z))) {
                    continue;
                }
                double ground =
                        island.surface((int) Math.floor(at.x), (int) Math.floor(at.z)).getY();
                island.scene.check(
                        BeamCover.shelters(end, cover, on -> face, at.x, ground, 1.8, at.z),
                        "No shelter behind the tower at " + middle);
            }
            island.finish();
        });
    }

    /** The only one there dies of it: the scene waits for someone, and goes on after the beam. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_dead", timeoutTicks = 6000)
    public void whoDiesOfItFindsHerComingDown(GameTestHelper helper) {
        Island island = new Island(helper, 197);
        ServerLevel end = island.end;
        BlockPos built = island.build();
        ServerPlayer victim = island.player(6.5, 8.5, GameType.SURVIVAL);
        CelophaneArrival.call(end);
        int[] stage = new int[1];
        int[] wait = new int[1];
        boolean[] again = new boolean[1];
        helper.onEachTick(() -> {
            end.getDragons().forEach(EnderDragon::discard);
            if (stage[0] == 0 && victim.isDeadOrDying()) {
                stage[0]++;
            } else if (stage[0] == 1 && ++wait[0] == 20) {
                end.getServer().getPlayerList().remove(victim);
            } else if (stage[0] == 1 && wait[0] == 700) {
                island.scene.check(island.run().orElseThrow().isPaused(), "Nobody is there");
                island.scene.check(island.celophanes().isEmpty(), "She waits");
                island.player(8.5, 40.5, GameType.CREATIVE);
                stage[0]++;
            } else if (stage[0] == 2) {
                again[0] |= island.beam().isPresent();
            }
        });
        helper.succeedWhen(() -> {
            island.scene.check(
                    stage[0] == 2 && CelophaneArrival.state(end) == State.DONE,
                    "Not there yet: stage " + stage[0]);
            island.scene.check(!ArenaReset.isRunning(end), "Still clearing");
            island.scene.check(!again[0], "It strikes once");
            island.scene.check(island.celophanes().size() == 1, "She has come down");
            island.scene.check(!island.stands(built), "What was built is gone");
            island.finish();
        });
    }

    /** What a player put up to hide behind lasts as long as it is needed. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_wall", timeoutTicks = 6000)
    public void aWallOfObsidianHoldsUntilTheBeamIsOver(GameTestHelper helper) {
        Island island = new Island(helper, 198);
        ServerLevel end = island.end;
        BlockPos stand = island.surface(0, 20);
        List<BlockPos> wall = new ArrayList<>();
        for (BlockPos pos :
                BlockPos.betweenClosed(stand.offset(-2, 0, -2), stand.offset(2, 5, -2))) {
            wall.add(pos.immutable());
            Arena.set(end, pos, Blocks.OBSIDIAN.defaultBlockState());
        }
        ServerPlayer behind = island.player(0.5, 20.5, GameType.SURVIVAL);
        ServerPlayer beside = island.player(8.5, 20.5, GameType.SURVIVAL);
        CelophaneArrival.call(end);
        helper.onEachTick(() -> end.getDragons().forEach(EnderDragon::discard));
        helper.succeedWhen(() -> {
            island.scene.check(
                    CelophaneArrival.state(end) == State.DONE && !ArenaReset.isRunning(end),
                    "Not over");
            island.scene.check(behind.isAlive(), "Behind the wall");
            island.scene.check(beside.isDeadOrDying(), "Beside it");
            island.scene.check(
                    wall.stream().allMatch(pos -> end.getBlockState(pos).isAir()),
                    "And the wall is gone");
            island.finish();
        });
    }

    /** Her beam out of the sky as the scene fires it, on the ground of this island. */
    private static BeamShape skyBeam(BeamDefinition definition) {
        Vec3 toward = BeamSource.sky(180, 40).sky().orElseThrow();
        BeamShape shape = new BeamShape(definition, Vec3.ZERO, Optional.of(toward));
        shape.aim(
                0,
                BeamPath.spread(
                        List.of(new Vec3(-49.5, 64, 0.5), new Vec3(50.5, 64, 0.5)),
                        BeamClock.of(definition).columnTicks(),
                        true));
        return shape;
    }

    /**
     * From everywhere on the island one reaches ground that isn't marked in the time of the
     * warning, on foot; and what isn't marked is safe, what is marked is not.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_safe", timeoutTicks = 2000)
    public void safeGroundIsInReachFromEverywhere(GameTestHelper helper) {
        Island island = new Island(helper, 199);
        ServerLevel end = island.end;
        BeamDefinition definition =
                GreatBeams.definition(SlopBosses.id("celophane_sky")).orElseThrow();
        BeamShape shape = skyBeam(definition);
        List<BeamShape.Capsule> capsules = shape.from(0);
        long start = System.nanoTime();
        BeamFootprint footprint =
                new BeamFootprint(end, definition.effect().cover(), capsules, Vec3.ZERO).finish();
        long took = System.nanoTime() - start;
        Map<BlockPos, BeamFootprint.Cell> marked = new HashMap<>();
        footprint
                .cells()
                .forEach(cell ->
                        marked.put(BlockPos.containing(cell.x(), cell.y(), cell.z()), cell));

        // Steps away from ground of which nothing is marked, up one block or down a few: that
        // hurts, her light
        // kills.
        Map<Long, Integer> steps = new HashMap<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        int ground = 0;
        for (int x = -110; x <= 110; x++) {
            for (int z = -80; z <= 80; z++) {
                BlockPos at = island.surface(x, z);
                if (at.getY() > 40 && end.getBlockState(at.below()).is(Blocks.END_STONE)) {
                    ground++;
                    if (!marked.containsKey(at)) {
                        steps.put(at.asLong(), 0);
                        next.add(at);
                    }
                }
            }
        }
        while (!next.isEmpty()) {
            BlockPos to = next.poll();
            for (Direction way : Direction.Plane.HORIZONTAL) {
                BlockPos from =
                        island.surface(to.getX() + way.getStepX(), to.getZ() + way.getStepZ());
                int up = to.getY() - from.getY();
                if (from.getY() > 40
                        && end.getBlockState(from.below()).is(Blocks.END_STONE)
                        && up <= 1
                        && up >= -8
                        && steps.putIfAbsent(from.asLong(), steps.get(to.asLong()) + 1) == null) {
                    next.add(from);
                }
            }
        }
        BeamClock clock = BeamClock.of(definition);
        // On foot, after two seconds to see it. Steps along both axes make it longer than it is.
        double reach = (clock.column() / 20.0 - 2) * 4.3;
        int worst = 0;
        int struck = 0;
        List<BlockPos> cutOff = new ArrayList<>();
        for (BlockPos at : marked.keySet()) {
            if (at.getY() <= 40
                    || !end.getBlockState(at.below()).is(Blocks.END_STONE)
                    || !island.surface(at.getX(), at.getZ()).equals(at)) {
                continue;
            }
            struck++;
            Integer far = steps.get(at.asLong());
            if (far == null) {
                cutOff.add(at);
            } else {
                worst = Math.max(worst, far);
            }
        }
        SlopBosses.LOGGER.info(
                "Her beam marks {} of {} columns of ground, farthest from safety {} steps of {},"
                        + " {} on ledges without a way,"
                        + " worked out in {} ms",
                struck,
                ground,
                worst,
                (int) reach,
                cutOff.size(),
                took / 1_000_000);
        // Ledges in the cliffs at the rim, where one gets only by building.
        SlopBosses.LOGGER.info("Ledges: {}", cutOff);
        island.scene.check(
                cutOff.stream().allMatch(at -> Math.hypot(at.getX(), at.getZ()) > 50)
                        && cutOff.size() * 200 < struck,
                "Without a way to safety: " + cutOff);
        island.scene.check(worst <= reach, "Too far from safety: " + worst + " of " + reach);
        // Most of the middle of the island, and more than twice as wide as her other beam.
        island.scene.check(struck > 8000, "A large area: " + struck);

        // The hits and the marks are the same thing, at many places.
        Random random = new Random(173);
        int safe = 0;
        int hit = 0;
        for (int i = 0; i < 1500; i++) {
            double x = random.nextDouble() * 200 - 100;
            double z = random.nextDouble() * 130 - 65;
            BlockPos at = island.surface((int) Math.floor(x), (int) Math.floor(z));
            if (at.getY() < 40) {
                continue;
            }
            AABB body = AABB.ofSize(new Vec3(x, at.getY() + 0.9, z), 0.6, 1.8, 0.6);
            boolean hits = capsules.stream().anyMatch(c -> BeamHits.hits(end, definition, c, body));
            BeamFootprint.Cell cell = marked.get(at);
            if (cell != null && cell.marks(x, z)) {
                island.scene.check(hits, "Marked and safe: " + x + " " + z);
                hit++;
            } else if (nothingMarked(marked, at)) {
                island.scene.check(!hits, "Not marked and struck: " + x + " " + z);
                safe++;
            }
        }
        island.scene.check(safe > 100 && hit > 300, "Both: " + safe + " and " + hit);
        island.finish();
    }

    /** Neither it nor what is beside it, so that no body at its edge touches the beam. */
    private static boolean nothingMarked(Map<BlockPos, BeamFootprint.Cell> marked, BlockPos at) {
        return BlockPos.betweenClosedStream(at.offset(-1, -2, -1), at.offset(1, 2, 1))
                .noneMatch(marked::containsKey);
    }

    /** The towers stand in another order in every world: in none of them is safety out of reach. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_safe", timeoutTicks = 200)
    public void theTowersOfEveryWorldGiveShelterInReach(GameTestHelper helper) {
        BeamDefinition definition =
                GreatBeams.definition(SlopBosses.id("celophane_sky")).orElseThrow();
        double slope = Math.tan(Math.toRadians(40));
        double half = definition.radius() / Math.sin(Math.toRadians(40));
        double reach = (BeamClock.of(definition).column() / 20.0 - 2) * 4.3;
        double worst = 0;
        for (int world = 0; world < 400; world++) {
            // As the game deals them out: ten places in a ring, ten sizes.
            List<Integer> sizes = new ArrayList<>(IntStream.range(0, 10).boxed().toList());
            Collections.shuffle(sizes, new Random(world));
            for (double x = -82; x <= 82; x += 4) {
                for (double z = -half; z <= half; z += 4) {
                    // Out of the marked ground: to the side, or past where it begins and ends.
                    double nearest = Math.min(half - Math.abs(z), 50 + 32 - Math.abs(x));
                    for (int i = 0; i < 10; i++) {
                        int size = sizes.get(i);
                        double turn = 2 * (-Math.PI + Math.PI / 10 * i);
                        double from = 42 * Math.sin(turn) + 2 + size / 3;
                        // The ground is at 64 or lower, and lower makes it longer.
                        double length = (76 + size * 3 - 64 - 1.8) / slope;
                        double dz = Math.max(0, Math.max(from - z, z - from - length));
                        nearest = Math.min(nearest, Math.hypot(x - 42 * Math.cos(turn), dz));
                    }
                    worst = Math.max(worst, nearest);
                }
            }
        }
        helper.assertTrue(worst <= reach, "As far as " + worst + " of " + reach);
        helper.succeed();
    }

    /** Living things all over the island: exactly those on marked ground die. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_live", timeoutTicks = 2000)
    public void exactlyWhoStandsOnMarkedGroundDies(GameTestHelper helper) {
        Island island = new Island(helper, 189);
        ServerLevel end = island.end;
        var id = SlopBosses.id("celophane_sky");
        BeamDefinition definition = GreatBeams.definition(id).orElseThrow();
        Map<BlockPos, BeamFootprint.Cell> marked = new HashMap<>();
        new BeamFootprint(end, definition.effect().cover(), skyBeam(definition).from(0), Vec3.ZERO)
                .finish()
                .cells()
                .forEach(cell ->
                        marked.put(BlockPos.containing(cell.x(), cell.y(), cell.z()), cell));
        Map<Zombie, Boolean> expected = new HashMap<>();
        Random random = new Random(40);
        int[] count = new int[2];
        for (int i = 0; i < 4000 && expected.size() < 120; i++) {
            double x = random.nextDouble() * 180 - 90;
            double z = random.nextDouble() * 120 - 60;
            BlockPos at = island.surface((int) Math.floor(x), (int) Math.floor(z));
            BeamFootprint.Cell cell = marked.get(at);
            boolean dies = cell != null && cell.marks(x, z);
            if (at.getY() < 40
                    || !dies && !nothingMarked(marked, at)
                    || count[dies ? 1 : 0] >= 60) {
                continue;
            }
            count[dies ? 1 : 0]++;
            Zombie zombie = EntityType.ZOMBIE.create(end);
            zombie.moveTo(x, at.getY(), z, 0, 0);
            zombie.setNoAi(true);
            zombie.setPersistenceRequired();
            end.addFreshEntity(zombie);
            expected.put(zombie, dies);
        }
        island.scene.check(count[0] == 60 && count[1] == 60, "Both: " + expected.size());
        BeamHandle beam =
                GreatBeams.fire(
                                end,
                                id,
                                BeamSource.sky(180, 40),
                                BeamPath.glide(
                                        List.of(new Vec3(-49.5, 64, 0.5), new Vec3(50.5, 64, 0.5))),
                                null)
                        .orElseThrow();
        // A new one flies in as soon as the old one is gone, and strikes them down.
        helper.onEachTick(() -> end.getDragons().forEach(EnderDragon::discard));
        helper.succeedWhen(() -> {
            island.scene.check(beam.phase().compareTo(BeamPhase.FADE) >= 0, "Not over");
            expected.forEach((zombie, dies) ->
                    island.scene.check(
                            zombie.isDeadOrDying() == dies,
                            (dies ? "Lives on marked ground: " : "Died on safe ground: ")
                                    + zombie.position()
                                    + ", "
                                    + zombie.getCombatTracker().getDeathMessage().getString()));
            expected.keySet().forEach(Zombie::discard);
            island.finish();
        });
    }

    /** Built where nobody has been for long: it goes too, and the chunk is let go afterwards. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_far", timeoutTicks = 100_000)
    public void whatStandsInAChunkThatWasNotLoadedGoesToo(GameTestHelper helper) {
        Island island = new Island(helper, 194);
        ServerLevel end = island.end;
        BlockPos far = new BlockPos(-165, 70, 60);
        ChunkPos there = new ChunkPos(far);
        end.getChunk(there.x, there.z);
        Arena.set(end, far, Blocks.COBBLESTONE.defaultBlockState());
        island.player(8.5, 40.5, GameType.CREATIVE);
        int[] stage = new int[1];
        boolean[] held = new boolean[1];
        helper.onEachTick(() -> {
            end.getDragons().forEach(EnderDragon::discard);
            held[0] |= CelophaneArrival.heldChunks() > 0;
            boolean loaded = end.getChunkSource().getChunkNow(there.x, there.z) != null;
            if (stage[0] == 0 && !loaded) {
                CelophaneArrival.call(end);
                stage[0]++;
            } else if (stage[0] == 1
                    && CelophaneArrival.state(end) == State.DONE
                    && !ArenaReset.isRunning(end)
                    && CelophaneArrival.heldChunks() == 0) {
                stage[0]++;
            } else if (stage[0] == 2 && !loaded) {
                // Let go: it has unloaded again.
                end.getChunk(there.x, there.z);
                island.scene.check(end.getBlockState(far).isAir(), "Gone: it was far away");
                island.finish();
                stage[0]++;
            }
        });
        helper.succeedWhen(() -> {
            island.scene.check(stage[0] == 3, "Not there yet: stage " + stage[0]);
            island.scene.check(held[0], "The island was held");
            island.scene.check(
                    end.getChunkSource().getChunkNow(0, 10) == null, "Unloading for who follows");
        });
    }

    /** As a data pack or an operator may close it. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_gate", timeoutTicks = 4000)
    public void sheWaitsWhileHerGateIsClosed(GameTestHelper helper) {
        Island island = new Island(helper, 195);
        ServerLevel end = island.end;
        island.player(8.5, 40.5, GameType.CREATIVE);
        var commands = end.getServer().getCommands();
        var source = end.getServer().createCommandSourceStack().withSuppressedOutput();
        commands.performPrefixedCommand(source, "slop gates close slop_bosses:spawn/celophane");
        CelophaneArrival.call(end);
        int[] tick = new int[1];
        boolean[] waited = new boolean[1];
        helper.onEachTick(() -> {
            end.getDragons().forEach(EnderDragon::discard);
            if (++tick[0] == 60) {
                waited[0] = CelophaneArrival.state(end) == State.DUE && island.run().isEmpty();
                commands.performPrefixedCommand(
                        source, "slop gates reset slop_bosses:spawn/celophane");
            }
        });
        helper.succeedWhen(() -> {
            island.scene.check(
                    CelophaneArrival.state(end) == State.PLAYING && island.run().isPresent(),
                    "Waiting");
            island.scene.check(waited[0], "Not while the gate was closed");
            island.finish();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "celophane_command", timeoutTicks = 4000)
    public void playedByCommandItClearsNothing(GameTestHelper helper) {
        Island island = new Island(helper, 193);
        ServerLevel end = island.end;
        BlockPos built = island.build();
        island.player(8.5, 40.5, GameType.CREATIVE);
        SceneRun run =
                Scenes.play(end, CelophaneArrival.RETURN, new Vec3(0.5, 64, 0.5)).orElseThrow();
        helper.onEachTick(() -> end.getDragons().forEach(EnderDragon::discard));
        helper.succeedWhen(() -> {
            island.scene.check(run.isOver(), "Playing: " + run.clock());
            island.scene.check(island.stands(built), "Nothing cleared");
            island.scene.check(CelophaneArrival.state(end) == State.NONE, "Nobody called");
            island.finish();
        });
    }
}
