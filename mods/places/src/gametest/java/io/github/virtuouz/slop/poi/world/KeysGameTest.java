package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Locked, hidden and one-way doors as built, and the key of a place from where it is to its vault.
 */
public final class KeysGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_places_test");
    private static final int SEEDS = 24;
    private static final int APART = 64;

    private record Built(Plan plan, BlockPos origin) {
        BlockPos at(int x, int y, int z) {
            return origin.offset(x, y, z);
        }
    }

    private static Built build(ServerLevel level, String poi, long seed, BlockPos at) {
        Recipe recipe = SlopPoi.catalog().recipes().get(poi);
        Site site = new Site("slop_poi:surface", 23, 23, 30, Facing.SOUTH, List.of());
        Plan plan = Planner.standard().plan(recipe, site, seed).plan().orElseThrow();
        SavedPlace place =
                new SavedPlace(
                        at,
                        plan,
                        recipe.styles().get(plan.theme().style()),
                        recipe.histories().get(plan.theme().history()));
        Prepared prepared = Prepared.of(place);
        ChunkPos.rangeClosed(new ChunkPos(at.offset(-2, 0, -2)), new ChunkPos(at.offset(30, 0, 30)))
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
                    PoiWorld.BUILDER.build(prepared, new WorldCanvas(level, area, place));
                });
        return new Built(plan, at);
    }

    private static boolean use(ServerLevel level, Player player, BlockPos pos) {
        return UseBlockCallback.EVENT
                .invoker()
                .interact(
                        player,
                        level,
                        InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false))
                .consumesAction();
    }

    private static BlockPos leaf(Built built, Door door) {
        Box box = door.box();
        boolean alongX = door.facing() == Facing.NORTH || door.facing() == Facing.SOUTH;
        return built.at(
                box.from().x() + (alongX ? box.width() / 2 : 0),
                box.from().y(),
                box.from().z() + (alongX ? 0 : box.length() / 2));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200, batch = "slopPlacesKeys")
    public void doorsAndKeysWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Built> places = new java.util.ArrayList<>();
        int row = 0;
        for (String poi : List.of("slop_places:watch_house", "slop_places:ninth_tollhouse")) {
            for (long seed = 0; seed < SEEDS; seed++) {
                BlockPos at = new BlockPos((int) seed * APART + 2000, 100, 2000 + row * APART);
                places.add(build(level, poi, seed, at));
            }
            row++;
        }
        helper.runAfterDelay(
                60,
                () -> {
                    Map<String, Integer> seen = new TreeMap<>();
                    places.forEach(place -> look(helper, level, place, seen));
                    LOGGER.info("Doors, keys and vaults in {} places: {}", places.size(), seen);
                    for (String one :
                            List.of(
                                    "locked",
                                    "secret",
                                    "vault",
                                    "slop_poi:chest",
                                    "slop_poi:guard",
                                    "slop_poi:frame")) {
                        helper.assertTrue(seen.containsKey(one), "never seen: " + one);
                    }
                    helper.succeed();
                });
    }

    /** One who sells the key still does after a while, without a place to work and once saved. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aCaptiveSellsTheKey(GameTestHelper helper) {
        String poi = "slop_places:watch_house";
        for (int x = 1; x < 4; x++) {
            for (int z = 1; z < 4; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        Villager captive = helper.spawn(EntityType.VILLAGER, new BlockPos(2, 2, 2));
        KeyItem.give(captive, KeyItem.of(poi).orElseThrow());
        helper.runAfterDelay(
                300,
                () -> {
                    var saved = new net.minecraft.nbt.CompoundTag();
                    captive.saveWithoutId(saved);
                    Villager again = EntityType.VILLAGER.create(helper.getLevel());
                    again.load(saved);
                    for (Villager one : List.of(captive, again)) {
                        helper.assertTrue(
                                one.getOffers().stream()
                                        .anyMatch(offer -> KeyItem.opens(offer.getResult(), poi)),
                                "the key isn't for sale: " + one.getVillagerData());
                    }
                    helper.succeed();
                });
    }

    private static void look(
            GameTestHelper helper, ServerLevel level, Built built, Map<String, Integer> seen) {
        String where = built.plan().poi() + " seed " + built.plan().seed() + ": ";
        ItemStack key = KeyItem.of(built.plan().poi()).orElseThrow();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (Door door : built.plan().doors()) {
            if (door.mark() == RoomMap.Mark.OPEN) {
                continue;
            }
            seen.merge(door.mark().name().toLowerCase(java.util.Locale.ROOT), 1, Integer::sum);
            BlockPos pos = leaf(built, door);
            BlockState state = level.getBlockState(pos);
            if (door.mark() == RoomMap.Mark.SECRET) {
                helper.assertTrue(
                        !level.getEntitiesOfClass(Painting.class, new AABB(pos).inflate(1.5))
                                .isEmpty(),
                        where + "no painting before the hidden way at " + pos);
                helper.assertTrue(
                        state.getCollisionShape(level, pos).isEmpty(),
                        where + "the hidden way is blocked by " + state);
                continue;
            }
            helper.assertTrue(
                    state.getBlock() instanceof DoorBlock && !state.getValue(DoorBlock.OPEN),
                    where + "no shut door at " + pos + " but " + state);
            if (door.mark() == RoomMap.Mark.SHORTCUT) {
                BlockPos lever =
                        pos.above(2)
                                .relative(
                                        Direction.byName(
                                                        door.facing()
                                                                .name()
                                                                .toLowerCase(java.util.Locale.ROOT))
                                                .getOpposite());
                BlockState on = level.getBlockState(lever);
                helper.assertTrue(on.is(Blocks.LEVER), where + "no lever but " + on);
                ((LeverBlock) on.getBlock()).pull(on, level, lever, null);
            } else {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIAL_KEY));
                helper.assertTrue(!use(level, player, pos), where + "any key opens it");
                helper.assertTrue(
                        !level.getBlockState(pos).getValue(DoorBlock.OPEN),
                        where + "open to a wrong key");
                player.setItemInHand(InteractionHand.MAIN_HAND, key.copy());
                helper.assertTrue(use(level, player, pos), where + "the key does nothing");
                helper.assertTrue(
                        player.getMainHandItem().getCount() == 1, where + "the door kept the key");
            }
            helper.assertTrue(
                    level.getBlockState(pos).getValue(DoorBlock.OPEN), where + "it didn't open");
        }
        for (Marker marker : built.plan().markers()) {
            BlockPos pos = built.at(marker.pos().x(), marker.pos().y(), marker.pos().z());
            if (marker.kind() == Marker.Kind.KEY) {
                seen.merge(marker.id(), 1, Integer::sum);
                helper.assertTrue(
                        holds(level, pos, built.plan().poi()),
                        where + "no key in " + marker.id() + " at " + pos);
            }
            if (level.getBlockEntity(pos) instanceof VaultBlockEntity vault) {
                seen.merge("vault", 1, Integer::sum);
                helper.assertTrue(
                        ItemStack.isSameItemSameComponents(vault.getConfig().keyItem(), key),
                        where + "the vault wants " + vault.getConfig().keyItem());
                helper.assertTrue(
                        insert(level, pos, vault, player, new ItemStack(Items.TRIAL_KEY)) == 1,
                        where + "the vault took a wrong key");
                helper.assertTrue(
                        insert(level, pos, vault, player, key.copy()) == 0,
                        where + "the vault took no key");
                helper.assertTrue(
                        insert(level, pos, vault, player, key.copy()) == 1,
                        where + "the same player twice");
            }
        }
    }

    /**
     * @return how many of the item are left
     */
    private static int insert(
            ServerLevel level,
            BlockPos pos,
            VaultBlockEntity vault,
            Player player,
            ItemStack stack) {
        // It only looks at a key while somebody is near.
        BlockState state =
                level.getBlockState(pos)
                        .setValue(
                                net.minecraft.world.level.block.VaultBlock.STATE,
                                net.minecraft.world.level.block.entity.vault.VaultState.ACTIVE);
        VaultBlockEntity.Server.tryInsertKey(
                level,
                pos,
                state,
                vault.getConfig(),
                vault.getServerData(),
                vault.getSharedData(),
                player,
                stack);
        return stack.getCount();
    }

    private static boolean holds(ServerLevel level, BlockPos pos, String poi) {
        if (level.getBlockEntity(pos) instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (KeyItem.opens(container.getItem(slot), poi)) {
                    return true;
                }
            }
        }
        AABB near = new AABB(pos).inflate(3);
        return level.getEntitiesOfClass(ItemFrame.class, near).stream()
                        .anyMatch(frame -> KeyItem.opens(frame.getItem(), poi))
                || level.getEntitiesOfClass(Mob.class, near).stream()
                        .anyMatch(mob ->
                                KeyItem.opens(mob.getOffhandItem(), poi)
                                        || mob instanceof AbstractVillager villager
                                                && villager.getOffers().stream()
                                                        .anyMatch(offer ->
                                                                KeyItem.opens(
                                                                        offer.getResult(), poi)));
    }
}
