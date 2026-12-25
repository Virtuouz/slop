package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beam.BeamCover;
import io.github.virtuouz.slop.bosses.beam.BeamHandle;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.beam.GreatBeams;
import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival;
import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival.State;
import io.github.virtuouz.slop.bosses.celophane.DoomFight;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.scene.SceneRun;
import io.github.virtuouz.slop.bosses.scene.Scenes;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.memory.Facts;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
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
    private static final class Island {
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
            celophanes().forEach(Boss::discard);
            end.getDragons().forEach(EnderDragon::discard);
        }

        List<Boss> celophanes() {
            return end.getEntitiesOfClass(
                    Boss.class,
                    ISLAND,
                    boss -> boss.getType() == Bosses.type("celophane") && !boss.isRemoved());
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
        Path path = FabricLoader.getInstance().getConfigDir().resolve("slop_bosses_arrival.json");
        try {
            Files.writeString(path, "{\"celophane_after_first_dragon\": " + on + "}");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ConfigFile.all().forEach(ConfigFile::load);
    }

    private static void killDragon(ServerLevel end, boolean killedBefore) {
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
        helper.onEachTick(() -> {
            tick[0]++;
            // The island's own fight may summon one, as no dragon was ever slain here.
            end.getDragons().stream().filter(d -> d != second).forEach(EnderDragon::discard);
            island.run()
                    .ifPresent(run -> {
                        Optional<BeamPhase> beam = island.beam();
                        if (beam.isPresent() && beam.get() != BeamPhase.COLUMN && stage[0] < 6) {
                            stood[0] &= island.stands(built);
                        }
                        if (island.celophanes().stream().anyMatch(Boss::isArriving)) {
                            DoomFight doom = (DoomFight) island.celophanes().getFirst().behavior();
                            doomed[0] |=
                                    doom.start(island.celophanes().getFirst()) || doom.casting();
                        }
                        boolean now =
                                switch (stage[0]) {
                                    // Cracked, broken, coming down.
                                    case 0 -> run.clock() >= 100;
                                    case 1 -> run.clock() >= 180;
                                    case 2 ->
                                            run.isHolding() && run.clock() == 380 && ++wait[0] > 40;
                                    // Waiting for the dragon to be gone.
                                    case 3 ->
                                            run.isHolding()
                                                    && run.clock() == 400
                                                    && ++wait[0] > 100;
                                    case 4 ->
                                            beam.equals(Optional.of(BeamPhase.CHARGE))
                                                    && ++wait[0] > 60;
                                    case 5 ->
                                            beam.equals(Optional.of(BeamPhase.COLUMN))
                                                    && ++wait[0] > 30;
                                    case 6 -> run.clock() >= 430;
                                    default -> false;
                                };
                        if (!now) {
                            return;
                        }
                        if (stage[0] == 1) {
                            // A second player comes only now.
                            late[0] = island.player(-8.5, 40.5, GameType.CREATIVE);
                        }
                        if (stage[0] == 3) {
                            island.scene.check(beam.isEmpty(), "No beam while a dragon lives");
                            second.discard();
                        } else {
                            island.restart();
                            restarts[0]++;
                        }
                        stage[0]++;
                        wait[0] = 0;
                    });
            if (stage[0] == 2 && end.getEntity(second.getUUID()) == null) {
                end.addFreshEntity(second);
            }
        });
        helper.succeedWhen(() -> {
            island.scene.check(
                    CelophaneArrival.state(end) == State.DONE && island.run().isEmpty(),
                    "Not over: stage " + stage[0] + " " + CelophaneArrival.state(end));
            island.scene.check(!ArenaReset.isRunning(end), "Still clearing");
            island.scene.check(restarts[0] == 6, "Restarts " + restarts[0]);
            island.scene.check(stood[0], "Nothing went before the column");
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
            // Every tower shelters who stands right behind it.
            Vec3 face = boss.position().add(0, 34, 0);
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
                        BeamCover.shelters(end, cover, face, at.x, ground, 1.8, at.z),
                        "No shelter behind the tower at " + middle);
            }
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
