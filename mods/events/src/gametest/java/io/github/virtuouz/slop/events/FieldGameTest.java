package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.events.EventsGameTest.bags;
import static io.github.virtuouz.slop.events.EventsGameTest.join;
import static io.github.virtuouz.slop.events.EventsGameTest.leave;
import static io.github.virtuouz.slop.events.EventsGameTest.mobs;
import static io.github.virtuouz.slop.events.EventsGameTest.reset;
import static io.github.virtuouz.slop.events.EventsGameTest.restart;

import io.github.virtuouz.slop.core.impl.loot.BagStore;
import java.io.IOException;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
            h.assertTrue(f.book.reason(FIELD, f.player) != null, "No failure explanation");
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
                                                    * orb.saveWithoutId(
                                                                    new net.minecraft.nbt
                                                                            .CompoundTag())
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
