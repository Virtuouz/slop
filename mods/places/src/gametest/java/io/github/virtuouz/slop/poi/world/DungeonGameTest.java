package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Review;
import io.github.virtuouz.slop.poi.planner.data.Trial;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The dungeons as built: what a chunk of them costs, and a trial from its first mob to its pay. */
public final class DungeonGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_places_test");

    private static KeysGameTest.Built build(ServerLevel level, String poi, long seed, BlockPos at) {
        Recipe recipe = SlopPoi.catalog().recipes().get(poi);
        long start = System.nanoTime();
        Plan plan =
                Planner.standard()
                        .plan(recipe, Review.site(recipe, seed, Integer.MAX_VALUE), seed)
                        .plan()
                        .orElseThrow();
        long planned = System.nanoTime();
        SavedPlace place =
                new SavedPlace(
                        at,
                        plan,
                        recipe.styles().get(plan.theme().style()),
                        recipe.histories().get(plan.theme().history()));
        Prepared prepared = Prepared.of(place);
        long ready = System.nanoTime();
        List<Long> chunks = new ArrayList<>();
        ChunkPos.rangeClosed(
                        new ChunkPos(at.offset(-2, 0, -2)), new ChunkPos(at.offset(130, 0, 130)))
                .forEach(chunk -> {
                    level.setChunkForced(chunk.x, chunk.z, true);
                    level.getChunk(chunk.x, chunk.z);
                    BoundingBox area =
                            new BoundingBox(
                                    chunk.getMinBlockX(),
                                    level.getMinBuildHeight(),
                                    chunk.getMinBlockZ(),
                                    chunk.getMaxBlockX(),
                                    level.getMaxBuildHeight() - 1,
                                    chunk.getMaxBlockZ());
                    long before = System.nanoTime();
                    PoiWorld.BUILDER.build(prepared, new WorldCanvas(level, area, place));
                    chunks.add((System.nanoTime() - before) / 1000);
                });
        chunks.sort(null);
        LOGGER.info(
                "{}: {} rooms, planned in {} ms, prepared in {} ms, {} chunks, a chunk {} us in the"
                        + " middle and {} us at most",
                poi,
                plan.rooms().size(),
                (planned - start) / 1_000_000,
                (ready - planned) / 1_000_000,
                chunks.size(),
                chunks.get(chunks.size() / 2),
                chunks.get(chunks.size() - 1));
        return new KeysGameTest.Built(plan, at);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000, batch = "slopPlacesDungeonSmall")
    public void theNestIsFoughtAndPays(GameTestHelper helper) {
        trial(helper, "slop_places:weavers_prospect", new BlockPos(7000, 80, 7000));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000, batch = "slopPlacesDungeonLarge")
    public void theChoirIsFoughtAndPays(GameTestHelper helper) {
        trial(helper, "slop_places:choir_below", new BlockPos(8000, 80, 8000));
    }

    private static List<Mob> of(ServerLevel level, BlockPos spawner) {
        return level.getEntitiesOfClass(
                Mob.class,
                new AABB(spawner).inflate(24),
                mob -> mob.isAlive() && Watch.of(mob).isEmpty());
    }

    @SuppressWarnings("removal")
    private static void trial(GameTestHelper helper, String poi, BlockPos at) {
        ServerLevel level = helper.getLevel();
        KeysGameTest.Built place = build(level, poi, 3, at);
        List<BlockPos> spawners = new ArrayList<>();
        for (Marker marker : place.plan().markers()) {
            if (marker.kind() == Marker.Kind.LOOT && marker.id().startsWith(Trial.SPAWNER)) {
                BlockPos pos = place.at(marker.pos().x(), marker.pos().y(), marker.pos().z());
                helper.assertTrue(
                        level.getBlockEntity(pos) instanceof TrialSpawnerBlockEntity,
                        "no trial spawner at " + pos);
                spawners.add(pos);
            }
        }
        helper.assertTrue(spawners.size() >= 3, "only " + spawners.size() + " trial spawners");
        BlockPos first = spawners.get(0);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        player.teleportTo(level, first.getX() + 0.5, first.getY() + 1, first.getZ() + 0.5, 0, 0);
        int[] slain = {0};
        helper.onEachTick(() -> {
            player.setHealth(1000);
            if (helper.getTick() % 20 == 0) {
                for (Mob mob : of(level, first)) {
                    mob.kill();
                    slain[0]++;
                }
            }
        });
        helper.succeedWhen(() -> {
            TrialSpawnerState state = level.getBlockState(first).getValue(TrialSpawnerBlock.STATE);
            helper.assertTrue(
                    state == TrialSpawnerState.COOLDOWN, "still " + state + " after " + slain[0]);
            long paid =
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(first).inflate(6)).size();
            LOGGER.info("{}: {} slain, {} items paid", poi, slain[0], paid);
            helper.assertTrue(slain[0] >= 4, "only " + slain[0] + " came");
            helper.assertTrue(paid > 0, "nothing was paid");
            player.discard();
        });
    }
}
