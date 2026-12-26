package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TrimGameTest.alike;
import static io.github.virtuouz.slop.armor.test.TrimGameTest.gone;
import static io.github.virtuouz.slop.armor.test.TrimGameTest.player;

import io.github.virtuouz.slop.armor.impl.trim.SculkKin;
import io.github.virtuouz.slop.armor.impl.trim.SeenPlaces;
import io.github.virtuouz.slop.armor.impl.trim.TargetMessage;
import io.github.virtuouz.slop.armor.impl.trim.Wayfinder;
import io.github.virtuouz.slop.core.api.world.StructureSearch.Place;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/** Trims about sculk and about far places. */
public final class TrimSenseGameTest implements FabricGameTest {
    private static final Vec3 AT = new Vec3(4, 2, 4);
    private static final BlockPos SENSOR = new BlockPos(4, 2, 6);

    // Silence

    @GameTest(template = EMPTY_STRUCTURE)
    public void sculkHearsUpToThreePieces(GameTestHelper helper) {
        helper.setBlock(SENSOR, Blocks.SCULK_SENSOR);
        ServerPlayer player = player(helper, AT);
        alike(helper, player, "silence", 4);
        helper.getLevel().gameEvent(player, GameEvent.BLOCK_PLACE, player.position());
        helper.runAfterDelay(
                15,
                () -> {
                    helper.assertTrue(!heard(helper), "Heard one of its own");
                    helper.assertTrue(
                            SculkShriekerBlockEntity.tryGetPlayer(player) == null,
                            "Shriekers know them");
                    alike(helper, player, "silence", 3);
                    helper.assertTrue(
                            SculkShriekerBlockEntity.tryGetPlayer(player) == player,
                            "Shriekers don't know them with three pieces");
                    helper.getLevel().gameEvent(player, GameEvent.BLOCK_PLACE, player.position());
                });
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(heard(helper), "Didn't hear three pieces");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    private static boolean heard(GameTestHelper helper) {
        return SculkSensorBlock.getPhase(helper.getBlockState(SENSOR)) != SculkSensorPhase.INACTIVE;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1400)
    public void theWardenSparesItsOwnUntilStruck(GameTestHelper helper) {
        // The mock player counts as creative, whom no Warden hunts.
        ServerPlayer player = new Listener<>(helper, AT, TargetMessage.TYPE).player;
        Warden warden = helper.spawnWithNoFreeWill(EntityType.WARDEN, new BlockPos(2, 2, 2));
        alike(helper, player, "silence", 3);
        helper.assertTrue(warden.canTargetEntity(player), "Spares three pieces");
        alike(helper, player, "silence", 4);
        helper.assertTrue(!warden.canTargetEntity(player), "Hunts four pieces");
        warden.hurt(player.damageSources().playerAttack(player), 1);
        helper.assertTrue(warden.canTargetEntity(player), "Lets itself be hit");
        // Taking the armor off and on again is no way out.
        alike(helper, player, "silence", 0);
        alike(helper, player, "silence", 4);
        helper.runAfterDelay(
                1190, () -> helper.assertTrue(!SculkKin.isKin(player), "Forgave too early"));
        helper.runAfterDelay(
                1210,
                () -> {
                    helper.assertTrue(SculkKin.isKin(player), "Doesn't forgive");
                    warden.discard();
                    gone(helper, player);
                    helper.succeed();
                });
    }

    // Wayfinder

    @GameTest(template = EMPTY_STRUCTURE)
    public void seenPlacesStayWithThePlayer(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        ChunkPos first = new ChunkPos(-7, 12);
        ChunkPos second = new ChunkPos(300, -4000);
        SeenPlaces.add(player, Level.NETHER, first);
        SeenPlaces.add(player, Level.NETHER, second);
        SeenPlaces.add(player, Level.NETHER, first);
        SeenPlaces.add(player, Level.OVERWORLD, second);
        ServerPlayer again =
                helper.getLevel()
                        .getServer()
                        .getPlayerList()
                        .respawn(player, false, Entity.RemovalReason.KILLED);
        seen(helper, again, first, second, "After a death");
        CompoundTag saved = again.saveWithoutId(new CompoundTag());
        ServerPlayer loaded = player(helper, AT);
        loaded.load(saved);
        seen(helper, loaded, first, second, "After a restart");
        gone(helper, again, loaded);
        helper.succeed();
    }

    private static void seen(
            GameTestHelper helper, ServerPlayer player, ChunkPos a, ChunkPos b, String when) {
        var nether = SeenPlaces.of(player, Level.NETHER);
        var overworld = SeenPlaces.of(player, Level.OVERWORLD);
        helper.assertTrue(
                nether.size() == 2
                        && nether.contains(a.toLong())
                        && nether.contains(b.toLong())
                        && overworld.size() == 1
                        && overworld.contains(b.toLong()),
                when + ": " + nether + " and " + overworld);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theOldestPlacesAreForgottenFirst(GameTestHelper helper) {
        ServerPlayer player = player(helper, AT);
        for (int i = 0; i <= 4096; i++) {
            SeenPlaces.add(player, Level.END, new ChunkPos(i, 0));
        }
        var seen = SeenPlaces.of(player, Level.END);
        helper.assertTrue(seen.size() == 4096, seen.size() + " kept");
        helper.assertTrue(!seen.contains(new ChunkPos(0, 0).toLong()), "The oldest is kept");
        gone(helper, player);
        helper.succeed();
    }

    /** In a real Nether: to one place, into it, and on to the next. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100000)
    public void theCompassLeadsFromPlaceToPlace(GameTestHelper helper) {
        var listener = new Listener<>(helper, AT, TargetMessage.TYPE);
        ServerPlayer player = listener.player;
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        player.setInvulnerable(true);
        player.setNoGravity(true);
        player.teleportTo(nether, 8, 100, 8, 0, 0);
        alike(helper, player, "wayfinder", 4);
        Place[] places = new Place[2];
        helper.onEachTick(() -> {
            Place now = Wayfinder.target(player).orElse(null);
            if (places[0] == null) {
                if (player.getInventory().isEmpty() || now == null) {
                    helper.assertTrue(
                            now == null || player.getInventory().contains(Wayfinder::isCompass),
                            "Searches without a compass");
                    if (helper.getTick() == 100) {
                        player.getInventory().add(new ItemStack(Items.COMPASS));
                    }
                    return;
                }
                places[0] = now;
                // Whoever has been there without the trim has been there too.
                alike(helper, player, "wayfinder", 0);
                var structure =
                        nether.registryAccess()
                                .registryOrThrow(Registries.STRUCTURE)
                                .get(now.structure());
                BlockPos middle =
                        nether.getChunk(now.chunk().x, now.chunk().z, ChunkStatus.STRUCTURE_STARTS)
                                .getStartForStructure(structure)
                                .getBoundingBox()
                                .getCenter();
                player.teleportTo(nether, middle.getX(), middle.getY(), middle.getZ(), 0, 0);
                // As their first step there does, and the chunks around them are loaded.
                nether.getChunkSource().move(player);
            } else if (places[1] == null) {
                if (SeenPlaces.of(player, Level.NETHER).contains(places[0].chunk().toLong())) {
                    alike(helper, player, "wayfinder", 4);
                    if (now != null && !now.equals(places[0])) {
                        places[1] = now;
                    }
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(places[1] != null, "Never led on: " + places[0]);
            var told = listener.told().stream().map(TargetMessage::target).toList();
            helper.assertTrue(
                    told.stream().anyMatch(target -> target.isPresent()), "Their game isn't told");
            gone(helper, player);
        });
    }
}
