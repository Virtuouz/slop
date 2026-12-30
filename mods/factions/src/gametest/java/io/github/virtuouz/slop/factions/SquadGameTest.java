package io.github.virtuouz.slop.factions;

import io.github.virtuouz.slop.core.api.event.WorldEvents;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.api.poi.BossSlots;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

public final class SquadGameTest implements FabricGameTest {
    private static final ResourceLocation SIDE = SlopFactions.id("illagers");

    private static final TicketType<ChunkPos> FIELD =
            TicketType.create(
                    "squad_test", java.util.Comparator.comparingLong(ChunkPos::toLong), 600);

    private static void releaseField(GameTestHelper h) {
        ChunkPos center = new ChunkPos(h.absolutePos(new BlockPos(15, 0, 15)));
        h.getLevel().getChunkSource().removeRegionTicket(FIELD, center, 3, center);
    }

    // Wait for the entire field, which is wider than the structure template.
    private static void onField(GameTestHelper h, Runnable ready) {
        var origin = h.absolutePos(BlockPos.ZERO);
        var chunks =
                ChunkPos.rangeClosed(new ChunkPos(origin), new ChunkPos(origin.offset(30, 0, 30)))
                        .toList();
        var center = new ChunkPos(origin.offset(15, 0, 15));
        h.getLevel().getChunkSource().addRegionTicket(FIELD, center, 3, center);
        h.startSequence()
                .thenWaitUntil(() -> {
                    for (var chunk : chunks)
                        h.assertTrue(
                                h.getLevel()
                                        .isPositionEntityTicking(
                                                chunk.getMiddleBlockPosition(origin.getY())),
                                "Waiting for " + chunk);
                })
                .thenExecute(ready);
    }

    private static List<Mob> march(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        for (BlockPos check : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            h.assertTrue(level.isPositionEntityTicking(check), "Not ticking " + check);
            h.assertTrue(
                    level.getBlockState(check.below()).is(Blocks.STONE), "Missing floor " + check);
        }
        var group = Deployment.prepare(level, SIDE, pos, false);
        h.assertTrue(Deployment.place(level, group, pos, true), "Failed to form patrol at " + pos);
        for (int i = 0; i < group.size(); i++) group.get(i).getRandom().setSeed(553 + i);
        return group;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "squad_walk", timeoutTicks = 400)
    public void walkAndBreak(GameTestHelper h) {
        var field = new Field(h, 220, 24);
        onField(
                h,
                () -> {
                    BlockPos pos = h.absolutePos(new BlockPos(3, 220, 5));
                    var members = march(h, pos);
                    var leader = members.getFirst();
                    h.runAfterDelay(
                            165,
                            () -> {
                                for (var member : members) {
                                    h.assertTrue(
                                            member.getX() > pos.getX() + 6,
                                            "Left behind " + member);
                                    h.assertTrue(
                                            member.distanceToSqr(leader) < 64,
                                            "Split up " + member);
                                }
                                leader.kill();
                                for (var mob : members)
                                    h.assertTrue(
                                            !mob.hasAttached(SlopFactions.LEADER),
                                            "Still in formation");
                                members.forEach(Mob::discard);
                                releaseField(h);
                                field.close();

                                h.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "squad_help")
    public void helpBeforeNearest(GameTestHelper h) {
        var field = new Field(h, 228, 16);
        var group = march(h, h.absolutePos(new BlockPos(4, 228, 5)));
        Mob near = field.spawn(EntityType.ZOMBIE, 7, 5);
        Mob far = field.spawn(EntityType.ZOMBIE, 12, 5);
        for (Mob mob : List.of(near, far))
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        for (Mob mob : group) mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        group.getLast().setLastHurtByMob(far);
        h.succeedWhen(() -> {
            h.assertTrue(
                    group.getFirst().getTarget() == far,
                    "Didn't help against the distant attacker");
            group.forEach(Mob::discard);
            field.close();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "squad_patrol")
    public void patrolKeepsDestination(GameTestHelper h) {
        var field = new Field(h, 236, 20);
        var level = h.getLevel();
        var destination = h.absolutePos(new BlockPos(18, 236, 6));
        List<Mob> group = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            var mob = EntityType.PILLAGER.create(level);
            mob.setPos(h.absoluteVec(new Vec3(3.5, 236, 4.5 + i)));
            if (i == 0) {
                mob.setPatrolLeader(true);
                mob.setPatrolTarget(destination);
            }
            mob.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(mob.blockPosition()),
                    MobSpawnType.PATROL,
                    null);
            level.addFreshEntity(mob);
            group.add(mob);
        }
        h.runAtTickTime(
                3,
                () -> {
                    var captain = (net.minecraft.world.entity.monster.Pillager) group.getFirst();
                    h.assertTrue(
                            destination.equals(captain.getPatrolTarget()), "Changed patrol route");
                    for (Mob mob : group)
                        h.assertTrue(
                                captain.getUUID().equals(mob.getAttached(SlopFactions.LEADER)),
                                "Missing patrol member");
                    group.forEach(Mob::discard);
                    field.close();
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "squad_camp")
    public void campGuards(GameTestHelper h) {
        try (var field = new Field(h, 242, 12)) {
            var level = h.getLevel();
            BlockPos pos = h.absolutePos(new BlockPos(6, 242, 6));
            var room = BoundingBox.fromCorners(pos.offset(-3, 0, -3), pos.offset(3, 3, 3));
            var slot =
                    new BossSlots.Slot(
                            Deployment.CAMP, level, pos, Direction.NORTH, room, Deployment.CAMP);
            h.assertTrue(BossSlots.fill(slot) == BossSlots.Answer.FILLED, "Camp not filled");
            var guards = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(3));
            h.assertTrue(guards.size() == 4, "Wrong camp size");
            for (Mob mob : guards) {
                h.assertTrue(mob.isPersistenceRequired(), "Guard can despawn");
                h.assertTrue(pos.equals(Rosters.of(level).squad(mob).home()), "No camp post");
            }
            guards.forEach(Mob::discard);
            h.assertTrue(field.player.isAlive(), "Player died");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "squad_clash", timeoutTicks = 350)
    public void twoSquadsFight(GameTestHelper h) {
        var field = new Field(h, 290, 20);
        onField(
                h,
                () -> {
                    var level = h.getLevel();
                    BlockPos center = h.absolutePos(new BlockPos(10, 290, 10));
                    for (int x = 1; x < 20; x++)
                        for (int z = 1; z < 20; z++) h.setBlock(x, 289, z, Blocks.GRASS_BLOCK);
                    var origin = center.south(32);
                    field.player.setPos(Vec3.atBottomCenterOf(origin));
                    var spawning = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
                    boolean before = spawning.get();
                    try {
                        spawning.set(true, level.getServer());
                        WorldEvents.STARTED.invoker().changed(level, Deployment.CLASH, origin, 48);
                    } finally {
                        spawning.set(before, level.getServer());
                    }
                    var mobs =
                            level.getEntitiesOfClass(
                                    Mob.class,
                                    new AABB(center).inflate(9),
                                    m -> m.hasAttached(SlopFactions.LEADER));
                    h.assertTrue(mobs.size() == 10, "Incomplete clash");
                    h.succeedWhen(() -> {
                        for (var side : List.of(SIDE, SlopFactions.id("night"))) {
                            h.assertTrue(
                                    mobs.stream()
                                            .anyMatch(m ->
                                                    side.equals(Sides.of(m))
                                                            && m.getLastHurtByMob()
                                                                    instanceof Mob other
                                                            && Sides.enemies(
                                                                    side, Sides.of(other))),
                                    "No hit on " + side);
                        }
                        mobs.forEach(Mob::discard);
                        releaseField(h);
                        field.close();
                    });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "squad_region")
    public void strengthWithoutPlayers(GameTestHelper h) {
        var level = h.getLevel();
        var field = new Field(h, 258, 12);
        BlockPos pos = h.absolutePos(new BlockPos(5, 258, 5));
        var group = march(h, pos);
        field.close();
        h.assertTrue(level.players().isEmpty(), "Unexpected observer");
        var data = Rosters.of(level);
        var unloaded = group.get(1);
        unloaded.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        h.assertTrue(level.getEntity(unloaded.getUUID()) == null, "Member still loaded");
        var copy =
                Rosters.load(
                        data.save(new CompoundTag(), level.registryAccess()),
                        level.registryAccess());
        h.assertTrue(copy.strength(pos).getOrDefault(SIDE, 0) == 4, "Lost strength after save");
        h.assertTrue(copy.strength(pos.east(512)).isEmpty(), "Leaked across border");
        group.getLast().discard();
        h.assertTrue(data.strength(pos).getOrDefault(SIDE, 0) == 3, "Didn't count casualty");
        group.forEach(Mob::discard);
        h.assertTrue(data.strength(pos).isEmpty(), "Disbanded squad still counted");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "squad_cost", timeoutTicks = 520)
    public void tenSquads(GameTestHelper h) {
        // The field reaches one chunk from its center. Entity ticking needs two more.
        // Load them up front so generation cannot consume the measurement window.
        var center = new ChunkPos(h.absolutePos(new BlockPos(15, 0, 15)));
        ChunkPos.rangeClosed(center, 3).forEach(chunk -> h.getLevel().getChunk(chunk.x, chunk.z));
        onField(
                h,
                () -> {
                    var field = new Field(h, 270, 30);
                    List<Mob> crowd = new ArrayList<>();
                    for (int i = 0; i < 10; i++)
                        crowd.addAll(
                                march(
                                        h,
                                        h.absolutePos(
                                                new BlockPos(3 + i % 2 * 5, 270, 3 + i / 2 * 5))));
                    h.runAfterDelay(60, () -> Recorder.start(h.getLevel().getServer()));
                    h.runAfterDelay(
                            261,
                            () -> {
                                Recorder.stop();
                                var sample = Recorder.snapshot();
                                var log = LoggerFactory.getLogger("slop_factions_test");
                                long[] wall = sample.tickNanos().clone(),
                                        cpu = sample.cpuNanos().clone();
                                Arrays.sort(wall);
                                Arrays.sort(cpu);
                                log.info(
                                        "MEASURED ten squads ticks={} players={} wall ns p50/p95={}/{} CPU ns p50/p95={}/{}",
                                        sample.ticks(),
                                        sample.players(),
                                        wall[wall.length / 2],
                                        wall[wall.length * 95 / 100],
                                        cpu[cpu.length / 2],
                                        cpu[cpu.length * 95 / 100]);
                                for (String name : List.of("squads", "targets")) {
                                    var part = sample.part("slop_factions", name);
                                    log.info(
                                            "MEASURED ten squads {} calls={} ns/tick={} paths={} searches={}",
                                            name,
                                            part.calls(),
                                            part.serverNanos() / sample.ticks(),
                                            part.work(Perf.Work.PATHS),
                                            part.work(Perf.Work.ENTITY_SEARCHES));
                                }
                                var part = sample.part("slop_factions", "squads");
                                h.assertTrue(
                                        part.calls() >= 380
                                                && part.calls() <= 420
                                                && part.work(Perf.Work.PATHS) > 0,
                                        "Unexpected movement budget");
                                h.assertTrue(
                                        crowd.stream()
                                                .allMatch(m ->
                                                        m.isAlive()
                                                                && m.hasAttached(
                                                                        SlopFactions.LEADER)),
                                        "Lost squad members");
                                crowd.forEach(Mob::discard);
                                releaseField(h);
                                field.close();

                                h.succeed();
                            });
                });
    }
}
