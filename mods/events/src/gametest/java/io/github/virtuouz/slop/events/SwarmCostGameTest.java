package io.github.virtuouz.slop.events;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;

public final class SwarmCostGameTest implements FabricGameTest {
    private static final int SIZE = 128;
    private static final int WARM = 80;
    private static final int TICKS = 240;

    private static ServerPlayer join(ServerLevel level, BlockPos pos, int i) {
        var server = level.getServer();
        var cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "defender" + i), false);
        var player =
                new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(pos, 0, 0);
        player.setRespawnPosition(level.dimension(), pos, 0, true, false);
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void threeBases(GameTestHelper h) {
        compare(h, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void threeHills(GameTestHelper h) {
        compare(h, true);
    }

    private static void compare(GameTestHelper h, boolean hill) {
        var level = h.getLevel();
        var saved = SlopEvents.CONFIG;
        var cramming = level.getGameRules().getRule(GameRules.RULE_MAX_ENTITY_CRAMMING);
        int previous = cramming.get();
        long time = level.getGameTime();
        var origin = h.absolutePos(new BlockPos(2, 54, 2));
        var center = origin;
        int best = 0;
        // Center the arena on the ticking chunks, wherever the test server started.
        for (int x = -5; x <= 5; x++)
            for (int z = -5; z <= 5; z++) {
                var candidate =
                        new BlockPos(
                                (origin.getX() & ~15) + x * 16 + 8,
                                origin.getY(),
                                (origin.getZ() & ~15) + z * 16 + 8);
                int count = 0;
                for (int a = -2; a <= 2; a++)
                    for (int b = -2; b <= 2; b++)
                        if (level.isPositionEntityTicking(candidate.offset(16 * a, 0, 16 * b)))
                            count += 5 - Math.abs(a) - Math.abs(b);
                if (count > best) {
                    center = candidate;
                    best = count;
                }
            }
        var sites = List.of(center.west(14).north(9), center.east(14).north(9), center.south(14));
        var defenders = new ArrayList<ServerPlayer>();
        var pack = new ArrayList<Mob>();
        var plain = new ArrayList<Mob>();
        var floor = BlockPos.betweenClosed(center.offset(-40, -1, -40), center.offset(40, -1, 40));
        try {
            // Equal populations throughout both trials, even if vanilla hunters pile up.
            cramming.set(0, null);
            SlopEvents.CONFIG =
                    new ConfigFile<>(
                            "test",
                            Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(List.of(), SIZE, 100));
            var book = EventsGameTest.reset(level);
            level.random.setSeed(224L);
            for (var p : floor) {
                int depth = depth(p, sites, hill);
                level.setBlock(p.below(depth), Blocks.STONE.defaultBlockState(), 18);
            }
            for (var site : sites) {
                for (var p : BlockPos.betweenClosed(site.offset(-4, 0, -4), site.offset(4, 3, 4))) {
                    if (Math.abs(p.getX() - site.getX()) == 4
                            || Math.abs(p.getZ() - site.getZ()) == 4
                            || p.getY() == site.getY() + 3) {
                        level.setBlock(p, Blocks.STONE.defaultBlockState(), 18);
                        PlacedBlocks.set(level, p, true);
                    }
                }
                // A closed door lets the search reach the outside and keeps the
                // same wall in place for both samples, even under sustained blows.
                var door = site.south(4);
                var lower = Blocks.OAK_DOOR.defaultBlockState();
                level.setBlock(door, lower, 18);
                level.setBlock(
                        door.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
                int i = defenders.size();
                var anchor = join(level, site, i);
                defenders.add(anchor);
                defenders.add(join(level, site.north(), i + 1));
                defenders.add(join(level, site.south(), i + 2));
                if (i == 0) defenders.add(join(level, site.east(), i + 3));
                var id = ResourceLocation.parse("test:cost_" + i);
                book.add(
                        EventDefinition.read(
                                level.getServer(),
                                id,
                                GsonHelper.parse(
                                        """
                                        {"radius":30,"phases":[{"name":"test","ticks":5000,
                                         "actions":[{"id":"slop_events:swarm","mob":"minecraft:vindicator","count":128,"break_ticks":1200}]}]}
                                        """)));
                h.assertTrue(book.start(id, anchor), "Missing base");
            }
            // Place the whole roster before starting either timer.
            for (int i = 0; i < 2400; i++) {
                book.tick();
                h.assertTrue(book.paths.slices <= 2, "Too many searches");
                if (i % 20 != 19) continue;
                pack.clear();
                for (var run : book.running.values())
                    pack.addAll(EventsGameTest.mobs(level, run.run));
                if (pack.size() == 3 * SIZE) break;
            }
            h.assertTrue(pack.size() == 3 * SIZE, "Expected three full waves, got " + pack.size());
            book.tick();
            var starts = pack.stream().map(Mob::position).toList();
            var targets = pack.stream().map(Mob::getTarget).toList();
            measure(h, book, pack, time, hill);
            for (var site : sites)
                h.assertTrue(
                        level.getBlockState(site.south(4)).is(Blocks.OAK_DOOR),
                        "Lost benchmark door");
            book.shutdown();
            for (Vec3 feet : starts) {
                var mob = EntityType.VINDICATOR.create(level);
                mob.moveTo(feet.x, feet.y, feet.z);
                mob.setPersistenceRequired();
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                mob.setTarget(targets.get(plain.size()));
                level.addFreshEntity(mob);
                plain.add(mob);
            }
            measure(h, null, plain, time, hill);
        } finally {
            SlopEvents.CONFIG = saved;
            cramming.set(previous, null);
            EventsGameTest.reset(level);
            ((ServerLevelData) level.getLevelData()).setGameTime(time);
            plain.forEach(Mob::discard);
            defenders.forEach(EventsGameTest::leave);
            for (var site : sites)
                for (var p : BlockPos.betweenClosed(site.offset(-4, 0, -4), site.offset(4, 3, 4)))
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
            for (var p : floor)
                level.setBlock(p.below(depth(p, sites, hill)), Blocks.AIR.defaultBlockState(), 18);
        }
        h.succeed();
    }

    private static int depth(BlockPos pos, List<BlockPos> sites, boolean hill) {
        if (!hill) return 0;
        int distance = 40;
        for (var site : sites)
            distance =
                    Math.min(
                            distance,
                            Math.max(
                                    Math.abs(site.getX() - pos.getX()),
                                    Math.abs(site.getZ() - pos.getZ())));
        return Math.clamp((distance - 4) / 2, 0, 10);
    }

    private static void measure(
            GameTestHelper h, EventBook book, List<Mob> pack, long time, boolean hill) {
        var level = h.getLevel();
        long[] total = new long[TICKS];
        long[] directing = new long[TICKS];
        int index = 0;
        for (var mob : pack) mob.getRandom().setSeed(224L + index++);
        int paths = 0;
        for (int tick = -WARM; tick < TICKS; tick++) {
            ((ServerLevelData) level.getLevelData()).setGameTime(time + 200 + tick);
            long start = System.nanoTime();
            for (var mob : pack) level.tickNonPassenger(mob);
            long middle = System.nanoTime();
            if (book != null) book.tick();
            long end = System.nanoTime();
            if (book != null) {
                paths += book.paths.slices;
                h.assertTrue(book.paths.slices <= 2, "Exceeded global budget");
            }
            if (tick >= 0) {
                total[tick] = end - start;
                directing[tick] = end - middle;
            }
        }
        for (var mob : pack)
            h.assertTrue(
                    mob.isAlive(),
                    "Lost hunter "
                            + mob.position()
                            + " "
                            + mob.getRemovalReason()
                            + " "
                            + mob.getHealth());
        h.assertTrue(
                book == null || paths > 80, "Missing exterior searches, got " + paths + " slices");
        SlopEvents.LOG.info(
                "MEASURED {} {} for {} hunters, 10 players, 3 bases, {} samples. Mob and event tick {}. Event alone {}",
                book == null ? "vanilla" : "swarm",
                hill ? "hill" : "flat",
                pack.size(),
                TICKS,
                stats(total),
                stats(directing));
    }

    private static String stats(long[] times) {
        Arrays.sort(times);
        return "median "
                + times[TICKS / 2] / 1000
                + " us, p95 "
                + times[TICKS * 95 / 100] / 1000
                + " us";
    }
}
