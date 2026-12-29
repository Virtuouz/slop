package io.github.virtuouz.slop.factions;

import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.github.virtuouz.slop.core.impl.perf.Snapshot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Repeat with -PwithoutFactions to leave the feature jar out of the server. */
public final class ComparisonGameTest implements FabricGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("slop_factions_test");

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_night", timeoutTicks = 260)
    public void aVillageAtNight(GameTestHelper helper) {
        int high = 64;
        Field field = new Field(helper, high, 8);
        // One sleeping room behind a wall. Outside it the two sides can see one another.
        for (int z = 1; z < 8; z++)
            for (int y = 0; y < 3; y++) helper.setBlock(3, high + y, z, Blocks.STONE);
        BlockPos head = new BlockPos(1, high, 3);
        var bed =
                Blocks.RED_BED
                        .defaultBlockState()
                        .setValue(BedBlock.FACING, net.minecraft.core.Direction.NORTH);
        helper.getLevel().setBlock(helper.absolutePos(head.south()), bed, 2);
        helper.getLevel()
                .setBlock(helper.absolutePos(head), bed.setValue(BedBlock.PART, BedPart.HEAD), 2);
        var level = helper.getLevel();
        var pos = helper.absolutePos(head);

        helper.assertBlockPresent(Blocks.RED_BED, head);
        if (level.getPoiManager().getType(pos).isEmpty())
            level.getPoiManager()
                    .add(pos, PoiTypes.forState(level.getBlockState(pos)).orElseThrow());
        var home =
                level.getPoiManager()
                        .take(type -> type.is(PoiTypes.HOME), (type, at) -> at.equals(pos), pos, 2);
        helper.assertTrue(home.isPresent(), "No bed to claim");
        Mob resident = field.spawn(EntityType.VILLAGER, 2, 5);
        Mob night = field.spawn(EntityType.ZOMBIE, 5, 3);
        Mob raider = field.spawn(EntityType.VINDICATOR, 6, 4);
        helper.assertTrue(
                level.isVillage(night.blockPosition()) && level.isVillage(raider.blockPosition()),
                "Outside village");
        int[] targets = {0};
        helper.onEachTick(() -> {
            if (night.getTarget() == raider || raider.getTarget() == night) targets[0]++;
        });
        helper.runAtTickTime(
                200,
                () -> {
                    LOG.info(
                            "MEASURED village loaded={} ticks=200 resident={} zombie={} vindicator={} rivalTicks={}",
                            Field.LOADED,
                            resident.getHealth(),
                            night.getHealth(),
                            raider.getHealth(),
                            targets[0]);
                    for (Mob mob : List.of(resident, night, raider))
                        helper.assertTrue(
                                mob.getHealth() == mob.getMaxHealth(), "Somebody was hurt");
                    helper.assertTrue(targets[0] == 0, "A faction attacked in the village");
                    helper.assertBlockPresent(Blocks.RED_BED, head);
                    level.getPoiManager().release(pos);
                    field.close();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_cost", timeoutTicks = 400)
    public void aHundredMobs(GameTestHelper helper) {
        Field field = new Field(helper, 160, 12);
        List<Mob> crowd = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            EntityType<? extends Mob> kind = i < 50 ? EntityType.ZOMBIE : EntityType.VINDICATOR;
            Mob mob = field.spawn(kind, 1.5 + i % 10, 1.5 + i / 10);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            mob.setHealth(1000);
            mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
            crowd.add(mob);
        }
        if (Field.LOADED) Field.Settings.enable(false);
        helper.runAtTickTime(
                60,
                () -> {
                    if (Field.LOADED) Field.Settings.enable(true);
                    Recorder.start(helper.getLevel().getServer());
                });
        helper.runAtTickTime(
                261,
                () -> {
                    Recorder.stop();
                    Snapshot sample = Recorder.snapshot();
                    long targets = crowd.stream().filter(m -> m.getTarget() != null).count();
                    long hurt = crowd.stream().filter(m -> m.getHealth() < 1000).count();
                    long totalSearches =
                            sample.parts().stream()
                                    .mapToLong(p -> p.work(Perf.Work.ENTITY_SEARCHES))
                                    .sum();
                    LOG.info(
                            "MEASURED 50+50 loaded={} ticks={} players={} targets={} hurt={} wall ns p50/p95={}/{} CPU ns p50/p95={}/{} all searches={}",
                            Field.LOADED,
                            sample.ticks(),
                            sample.players(),
                            targets,
                            hurt,
                            percentile(sample.tickNanos(), 50),
                            percentile(sample.tickNanos(), 95),
                            percentile(sample.cpuNanos(), 50),
                            percentile(sample.cpuNanos(), 95),
                            totalSearches);
                    for (String name : List.of("targets", "damage")) {
                        var part = sample.part("slop_factions", name);
                        LOG.info(
                                "MEASURED {} calls={} ns/tick={} searches={} found={} paths={}",
                                name,
                                part.calls(),
                                part.serverNanos() / sample.ticks(),
                                part.work(Perf.Work.ENTITY_SEARCHES),
                                part.work(Perf.Work.ENTITIES_FOUND),
                                part.work(Perf.Work.PATHS));
                    }
                    helper.assertTrue(
                            crowd.stream().allMatch(Mob::isAlive), "Lost some of the hundred");
                    helper.assertTrue(
                            Field.LOADED ? hurt > 0 && targets > 0 : hurt == 0 && targets == 0,
                            "Wrong crowd or nobody fought");
                    helper.assertTrue(
                            sample.part("slop_factions", "targets").work(Perf.Work.ENTITY_SEARCHES)
                                    <= 1100,
                            "More than one search per mob per second");
                    field.close();
                    helper.succeed();
                });
    }

    private static long percentile(long[] values, int percent) {
        return Arrays.stream(values).sorted().toArray()[values.length * percent / 100];
    }

    /** Same player data on both servers, including an attachment the baseline doesn't know. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "factions_removal")
    public void playerWithStandingLoads(GameTestHelper h) {
        try (Field field = new Field(h, 116, 8)) {
            var player = field.player;
            player.getInventory()
                    .setItem(3, net.minecraft.world.item.Items.DIAMOND.getDefaultInstance());
            var saved = player.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            var attachments = saved.getCompound("fabric:attachments");
            var standing = new net.minecraft.nbt.CompoundTag();
            standing.putInt("slop_factions:night", -9);
            attachments.put("slop_factions:standing", standing);
            saved.put("fabric:attachments", attachments);
            player.getInventory().clearContent();
            player.load(saved);
            h.assertTrue(
                    player.getInventory().getItem(3).is(net.minecraft.world.item.Items.DIAMOND),
                    "Lost inventory");
            if (Field.LOADED)
                h.assertTrue(
                        SlopFactions.standing(player, SlopFactions.id("night")) == -9,
                        "Wrong standing");
        }
        h.succeed();
    }
}
