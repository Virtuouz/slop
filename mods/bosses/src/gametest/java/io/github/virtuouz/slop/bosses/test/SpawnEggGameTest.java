package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.egg.BossEggItem;
import io.github.virtuouz.slop.bosses.egg.BossEggs;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.memory.Facts;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The spawn eggs of the bosses. */
public final class SpawnEggGameTest implements FabricGameTest {
    // High above the tests, where even Celophane has room.
    private static final int UP = 80;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void everyEggSummonsItsBoss(GameTestHelper helper) {
        BlockPos floor = floor(helper);
        ServerPlayer player = player(helper, GameType.CREATIVE);
        List<String> names = BossEggs.all().stream().map(egg -> egg.kind().name()).toList();
        check(
                helper,
                names.equals(
                        List.of("aveline", "morwenna", "celophane", "ondine", "frater", "bula")),
                "eggs of " + names);
        for (BossEggItem item : BossEggs.all()) {
            String name = item.kind().name();
            ItemStack egg = new ItemStack(item);
            use(player, egg, floor);
            List<Boss> bosses = bosses(helper.getLevel(), floor);
            check(helper, bosses.size() == 1, bosses.size() + " bosses from " + name);
            Boss boss = bosses.getFirst();
            check(helper, boss.kind() == item.kind(), name + " gave " + boss.kind().name());
            Vec3 expected = Vec3.atBottomCenterOf(floor.above());
            check(
                    helper,
                    boss.position().distanceTo(expected) < 0.1,
                    name + " stands at " + boss.position() + ", not " + expected);
            check(helper, egg.getCount() == 1, name + "'s egg was used up in creative");
            ItemStack picked = boss.getPickResult();
            check(helper, picked != null && picked.is(item), name + " picks " + picked);
            boss.discard();
        }
        done(helper, player, floor);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEggIsKeptWhereItsBossHasNoRoom(GameTestHelper helper) {
        BlockPos floor = floor(helper);
        BlockPos ceiling = floor.above(2);
        helper.getLevel().setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        for (BossEggItem item : BossEggs.all()) {
            ItemStack egg = new ItemStack(item);
            use(player, egg, floor);
            String name = item.kind().name();
            check(helper, bosses(helper.getLevel(), floor).isEmpty(), name + " without room");
            check(helper, egg.getCount() == 1, name + "'s egg was lost");
        }
        helper.getLevel().removeBlock(ceiling, false);
        done(helper, player, floor);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSpawnerAndADispenserKeepBossEggs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = floor(helper);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        BlockPos at = floor.above();
        for (BossEggItem item : BossEggs.all()) {
            String name = item.kind().name();

            level.setBlockAndUpdate(at, Blocks.SPAWNER.defaultBlockState());
            ItemStack egg = new ItemStack(item);
            use(player, egg, at);
            check(helper, egg.getCount() == 1, "the spawner used up " + name + "'s egg");
            String held =
                    ((SpawnerBlockEntity) level.getBlockEntity(at))
                            .saveWithoutMetadata(level.registryAccess())
                            .toString();
            check(helper, !held.contains("slop_bosses"), "the spawner took " + name);
            check(helper, bosses(level, floor).isEmpty(), name + " at the spawner");
            level.removeBlock(at, false);

            level.setBlockAndUpdate(
                    at,
                    Blocks.DISPENSER
                            .defaultBlockState()
                            .setValue(DispenserBlock.FACING, Direction.EAST));
            DispenserBlockEntity dispenser = (DispenserBlockEntity) level.getBlockEntity(at);
            dispenser.setItem(0, new ItemStack(item));
            level.getBlockState(at).tick(level, at, level.getRandom());
            check(helper, dispenser.getItem(0).is(item), "the dispenser lost " + name + "'s egg");
            check(helper, bosses(level, floor).isEmpty(), name + " from the dispenser");
            dispenser.clearContent();
            level.removeBlock(at, false);
        }
        done(helper, player, floor);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void anEggNeverAsksAGate(GameTestHelper helper) {
        BlockPos floor = floor(helper);
        ServerPlayer player = player(helper, GameType.CREATIVE);
        MinecraftServer server = helper.getLevel().getServer();
        Facts.world(server).clear(SlopBosses.id("slain/aveline"));
        Facts.world(server).clear(SlopBosses.id("slain/ondine"));
        check(
                helper,
                !Gates.check(server, Gates.spawnGate(Bosses.type("morwenna"))).open(),
                "Morwenna's gate is closed");
        BossEggItem morwenna =
                BossEggs.all().stream()
                        .filter(egg -> egg.kind().name().equals("morwenna"))
                        .findFirst()
                        .orElseThrow();
        use(player, new ItemStack(morwenna), floor);
        List<Boss> bosses = bosses(helper.getLevel(), floor);
        check(helper, bosses.size() == 1, bosses.size() + " bosses through a closed gate");
        bosses.forEach(Boss::discard);
        done(helper, player, floor);
    }

    private static void check(GameTestHelper helper, boolean right, String what) {
        helper.assertTrue(right, what);
    }

    /** A stone block high above the test, in chunks that tick. */
    private static BlockPos floor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(4, UP, 4));
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(floor), 1).toList();
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        long giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
        while (!chunks.stream()
                .allMatch(chunk -> level.isPositionEntityTicking(chunk.getWorldPosition()))) {
            if (System.nanoTime() > giveUp) {
                throw new GameTestAssertException("the chunks around the test don't tick");
            }
            if (!level.getChunkSource().pollTask()) {
                LockSupport.parkNanos(100_000);
            }
        }
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        return floor;
    }

    @SuppressWarnings("removal") // the only player of a test with a connection
    private static ServerPlayer player(GameTestHelper helper, GameType mode) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(mode);
        return player;
    }

    /** As a right click on the top of this block. */
    private static void use(ServerPlayer player, ItemStack egg, BlockPos block) {
        player.setItemInHand(InteractionHand.MAIN_HAND, egg);
        Vec3 top = Vec3.atBottomCenterOf(block.above());
        player.gameMode.useItemOn(
                player,
                player.serverLevel(),
                egg,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(top, Direction.UP, block, false));
    }

    private static List<Boss> bosses(ServerLevel level, BlockPos floor) {
        return level.getEntitiesOfClass(
                Boss.class, new AABB(floor).inflate(6, 8, 6), Entity::isAlive);
    }

    private static void done(GameTestHelper helper, ServerPlayer player, BlockPos floor) {
        player.server.getPlayerList().remove(player);
        helper.getLevel().removeBlock(floor, false);
        helper.succeed();
    }
}
