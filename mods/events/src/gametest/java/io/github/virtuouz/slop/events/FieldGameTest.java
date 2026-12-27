package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.events.EventsGameTest.bags;
import static io.github.virtuouz.slop.events.EventsGameTest.join;
import static io.github.virtuouz.slop.events.EventsGameTest.leave;
import static io.github.virtuouz.slop.events.EventsGameTest.mobs;
import static io.github.virtuouz.slop.events.EventsGameTest.reset;
import static io.github.virtuouz.slop.events.EventsGameTest.restart;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.impl.loot.BagStore;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class FieldGameTest implements FabricGameTest {
    private static final ResourceLocation FIELD = ResourceLocation.parse("test:field");

    private static final class Field implements AutoCloseable {
        final ServerLevel level;
        final BlockPos pos;
        final ServerPlayer player;
        EventBook book;
        final EventRun run;

        Field(GameTestHelper h, boolean floor, boolean wall) {
            level = h.getLevel();
            var base = h.absolutePos(new BlockPos(2, 28, 2));
            pos = new BlockPos((base.getX() & ~15) + 8, base.getY(), (base.getZ() & ~15) + 8);
            if (floor)
                for (var block :
                        BlockPos.betweenClosed(pos.offset(-9, -1, -9), pos.offset(9, -1, 9)))
                    level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
            if (wall)
                for (var block :
                        BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 3, 2))) {
                    if (Math.abs(pos.getX() - block.getX()) == 2
                            || Math.abs(pos.getZ() - block.getZ()) == 2)
                        level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
                }
            book = reset(level);
            player = join(h, pos);
            level.random.setSeed(222);
            book.start(FIELD, player);
            run = book.running.get(FIELD);
        }

        void ticks(int n) {
            for (int i = 0; i < n; i++) book.tick();
        }

        @Override
        public void close() {
            reset(level);
            leave(player);
            for (var block : BlockPos.betweenClosed(pos.offset(-9, -1, -9), pos.offset(9, 3, 9)))
                level.setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void openFieldUsesFarEdge(GameTestHelper h) {
        try (var f = new Field(h, true, false)) {
            f.ticks(101);
            h.assertTrue(mobs(f.level, f.run.run).isEmpty(), "Skipped hidden search");
            f.player.moveTo(f.pos.getX() + 4.5, f.pos.getY(), f.pos.getZ() + 0.5, 0, 0);
            f.ticks(130);
            var wave = mobs(f.level, f.run.run);
            h.assertTrue(wave.size() == 2, "Open ground never got a wave");
            for (var mob : wave)
                h.assertTrue(
                        mob.distanceTo(f.player) > 10 && mob.distanceToSqr(f.pos.getCenter()) <= 64,
                        "Wrong edge");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noSiteDoesNotPay(GameTestHelper h) {
        try (var f = new Field(h, false, false)) {
            f.ticks(750);
            h.assertTrue(f.book.running.isEmpty() && bags(f.player) == 0, "Paid for empty wave");
            var reason = f.book.reason(FIELD, f.player);
            h.assertTrue(
                    reason != null
                            && reason.contains("No safe site")
                            && reason.contains("minecraft:spider"),
                    "No failure explanation");
            h.assertTrue(
                    f.book.start(FIELD, f.player) && !f.book.lastFailures.containsKey(FIELD),
                    "Could not retry");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everyPlayerCountsForDistanceAndView(GameTestHelper h) {
        try (var f = new Field(h, false, false)) {
            var here = f.player.position();
            h.assertTrue(SpawnSites.distant(f.level, here.add(0, 0, 24)), "Visible at 24");
            h.assertTrue(!SpawnSites.distant(f.level, here.add(0, 0, 23)), "Visible at 23");
            h.assertTrue(SpawnSites.distant(f.level, here.add(0, 0, -12)), "Unseen at 12");
            h.assertTrue(!SpawnSites.distant(f.level, here.add(0, 0, -11)), "Too close behind");
            var other = join(h, f.pos.north(32));
            try {
                h.assertTrue(
                        !SpawnSites.distant(f.level, here.add(0, 0, -12)),
                        "In second player's view");
                h.assertTrue(
                        !SpawnSites.distant(f.level, here.add(0, 0, -28)),
                        "Too near second player");
            } finally {
                leave(other);
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void partialWaveFinishesNormally(GameTestHelper h) throws IOException {
        try (var f = new Field(h, false, false)) {
            f.level.setBlockAndUpdate(f.pos.east(7).below(), Blocks.STONE.defaultBlockState());
            f.ticks(117);
            var wave = mobs(f.level, f.run.run);
            h.assertTrue(wave.size() == 1, "Wrong number on a single pad");
            f.level.setBlockAndUpdate(f.pos.east(7).below(), Blocks.AIR.defaultBlockState());
            wave.getFirst().hurt(f.level.damageSources().genericKill(), 100);
            f.ticks(1);
            f.book = restart(h, f.book, true);
            f.ticks(30);
            h.assertTrue(
                    f.book.running.isEmpty() && bags(f.player) == 1,
                    "Lost partial wave on restart");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shutdownDuringDeath(GameTestHelper h) throws IOException {
        try (var f = new Field(h, true, true)) {
            f.ticks(110);
            var mob = mobs(f.level, f.run.run).getFirst();
            mob.hurt(f.level.damageSources().genericKill(), 100);
            f.ticks(1);
            mob.baseTick();
            h.assertTrue(!mob.isRemoved(), "Expected a falling body");
            f.book = restart(h, f.book, false);
            h.assertTrue(
                    mobs(f.level, f.run.run).isEmpty() && mob.isRemoved(), "Death left behind");
            f.ticks(30);
            h.assertTrue(mobs(f.level, f.run.run).size() == 1, "Dead mob came back");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void warningOnceAndSavedGrace(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var server = level.getServer();
        var book = reset(level);
        var cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "listener"), false);
        var player =
                new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var sent = new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        try {
            var id = ResourceLocation.parse("test:brief");
            var pos = h.absolutePos(new BlockPos(1, 2, 1));
            player.moveTo(pos.getX(), pos.getY(), pos.getZ());
            h.assertTrue(book.start(id, player), "Custom grace event rejected");
            book.tick();
            player.moveTo(pos.getX() + 10, pos.getY(), pos.getZ());
            for (int i = 0; i < 20; i++) book.tick();
            sent.flush();
            sent.runPendingTasks();
            int count = 0;
            for (Object packet = sent.readOutbound();
                    packet != null;
                    packet = sent.readOutbound()) {
                if (packet instanceof ClientboundSystemChatPacket chat
                        && chat.content().getString().contains("Leaving test:brief")
                        && chat.content().getString().contains("2 seconds")) count++;
                ReferenceCountUtil.release(packet);
            }
            h.assertTrue(count == 1, "Expected one timed warning, got " + count);
            book = restart(h, book, false);
            for (int i = 0; i < 19; i++) book.tick();
            h.assertTrue(book.running.get(id).elapsed == 1, "Clock advanced during grace");
            book.tick();
            h.assertTrue(book.running.isEmpty(), "Lost grace progress on restart");
        } finally {
            leave(player);
            sent.finishAndReleaseAll();
            reset(level);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void missingIsNotDead(GameTestHelper h) {
        try (var f = new Field(h, true, true)) {
            f.ticks(110);
            var wave = mobs(f.level, f.run.run);
            h.assertTrue(wave.size() == 2, "No initial wave");
            wave.getFirst().setHealth(6);
            wave.getFirst().remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            wave.getLast().setHealth(7);
            wave.getLast().moveTo(f.pos.getX() + 12, f.pos.getY(), f.pos.getZ());
            f.ticks(30);
            var back = mobs(f.level, f.run.run);
            h.assertTrue(
                    back.size() == 2
                            && back.stream().allMatch(m -> m.distanceToSqr(f.pos.getCenter()) <= 64)
                            && back.stream().mapToDouble(Mob::getHealth).sum() == 13,
                    "Lost unloaded or wandering survivor");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bodyFallsAndDropsOnce(GameTestHelper h) {
        try (var f = new Field(h, true, true)) {
            f.ticks(110);
            var wave = mobs(f.level, f.run.run);
            var mob = wave.getFirst();
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND));
            mob.setDropChance(EquipmentSlot.MAINHAND, 2);
            mob.hurt(f.level.damageSources().playerAttack(f.player), 100);
            f.ticks(1);
            h.assertTrue(
                    !mob.isRemoved() && f.run.waves.save().size() == 1,
                    "Death animation cut short");
            for (int i = 0; i < 19; i++) mob.baseTick();
            h.assertTrue(!mob.isRemoved() && mob.deathTime == 19, "Missing fall");
            mob.baseTick();
            h.assertTrue(
                    mob.isRemoved() && mob.getRemovalReason() == Entity.RemovalReason.KILLED,
                    "Missing vanilla finish");
            var area = new AABB(f.pos).inflate(10);
            h.assertTrue(
                    f.level.getEntitiesOfClass(ItemEntity.class, area).stream()
                                    .filter(it -> it.getItem().is(Items.DIAMOND))
                                    .count()
                            == 1,
                    "Item dropped incorrectly");
            h.assertTrue(
                    f.level.getEntitiesOfClass(ExperienceOrb.class, area).stream()
                                    .mapToInt(orb ->
                                            orb.getValue()
                                                    * orb.saveWithoutId(new CompoundTag())
                                                            .getInt("Count"))
                                    .sum()
                            == 5,
                    "XP dropped incorrectly");
            wave.getLast().hurt(f.level.damageSources().playerAttack(f.player), 100);
            f.ticks(1);
            h.assertTrue(
                    f.book.running.isEmpty() && mobs(f.level, f.run.run).isEmpty(),
                    "Body left after clear");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void returnDuringGrace(GameTestHelper h) throws IOException {
        try (var f = new Field(h, true, true)) {
            f.ticks(110);
            f.player.moveTo(f.pos.getX() + 9, f.pos.getY(), f.pos.getZ());
            f.ticks(199);
            h.assertTrue(
                    f.book.running.containsKey(FIELD)
                            && f.run.elapsed == 110
                            && mobs(f.level, f.run.run).size() == 2,
                    "Step outside cancelled event");
            f.player.moveTo(f.pos.getX(), f.pos.getY(), f.pos.getZ());
            f.ticks(1);
            h.assertTrue(f.run.elapsed == 111, "Did not resume");
            f.player.setHealth(0);
            f.ticks(199);
            h.assertTrue(f.book.running.containsKey(FIELD), "No time for respawn");
            f.ticks(1);
            h.assertTrue(
                    f.book.running.isEmpty()
                            && mobs(f.level, f.run.run).isEmpty()
                            && bags(f.player) == 0,
                    "Grace never expired");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void earlyAttendanceAloneDoesNotPay(GameTestHelper h) throws IOException {
        try (var f = new Field(h, true, true)) {
            var early = join(h, f.pos);
            f.ticks(100);
            leave(early);
            f.ticks(10);
            var fighter = join(h, f.pos);
            mobs(f.level, f.run.run)
                    .getFirst()
                    .hurt(f.level.damageSources().playerAttack(fighter), 2);
            leave(fighter);
            f.book = restart(h, f.book, true);
            f.ticks(20);
            f.book.skip(f.book.running.get(FIELD));
            var store = BagStore.of(f.level.getServer());
            h.assertTrue(store.of(early.getUUID()).isEmpty(), "Paid for early attendance alone");
            h.assertTrue(
                    store.of(fighter.getUUID()).equals(Map.of(SlopEvents.id("example"), 1))
                            && bags(f.player) == 1,
                    "Lost contributor");
        }
        h.succeed();
    }
}
