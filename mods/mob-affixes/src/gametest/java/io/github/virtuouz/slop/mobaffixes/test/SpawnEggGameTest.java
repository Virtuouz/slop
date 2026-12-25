package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The spawn eggs of the creative tab. */
public final class SpawnEggGameTest implements FabricGameTest {
    // High above the tests, where even the largest mob has room.
    private static final int UP = 60;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void everyEggGivesItsMobAndTier(GameTestHelper helper) {
        BlockPos floor = floor(helper);
        ServerPlayer player = player(helper, GameType.CREATIVE);
        for (SpawnEggs.Family family : SpawnEggs.FAMILIES) {
            for (Tier tier : SpawnEggs.TIERS) {
                String what = EntityType.getKey(family.type()) + " " + tier;
                ItemStack egg = SpawnEggs.stack(family.type(), tier);
                use(player, egg, floor);
                List<Mob> mobs = mobs(helper.getLevel(), floor, family.type());
                TestMobs.same(helper, 1, mobs.size(), "mobs from " + what);
                Mob mob = mobs.getFirst();
                TestMobs.same(helper, tier, AffixedMobs.get(mob).tier(), "tier of " + what);
                helper.assertTrue(
                        !AffixedMobs.get(mob).keywords().isEmpty(), "no keywords on " + what);
                // A chicken jockey sits higher.
                Entity stands = mob.getRootVehicle();
                Vec3 expected = Vec3.atBottomCenterOf(floor.above());
                helper.assertTrue(
                        stands.position().distanceTo(expected) < 0.1,
                        what + " stands at " + stands.position() + ", not " + expected);
                TestMobs.same(helper, 1, egg.getCount(), "eggs left in creative of " + what);
                clear(helper.getLevel(), floor);
            }
        }
        done(helper, player, floor);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEggIsKeptWhereThereIsNoRoom(GameTestHelper helper) {
        BlockPos floor = floor(helper);
        // Nothing may break it, so a miniboss can't make its room either.
        BlockPos ceiling = floor.above(2);
        helper.getLevel().setBlockAndUpdate(ceiling, Blocks.OBSIDIAN.defaultBlockState());
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        for (Tier tier : List.of(Tier.DIAMOND, Tier.NETHER_STAR)) {
            ItemStack egg = SpawnEggs.stack(EntityType.ENDERMAN, tier);
            use(player, egg, floor);
            TestMobs.same(
                    helper,
                    0,
                    mobs(helper.getLevel(), floor, EntityType.ENDERMAN).size(),
                    "mobs without room at " + tier);
            TestMobs.same(helper, 1, egg.getCount(), "eggs kept at " + tier);
        }
        helper.getLevel().removeBlock(ceiling, false);
        done(helper, player, floor);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEggUsedOnItsMobGivesTheTierToo(GameTestHelper helper) {
        BlockPos floor = floor(helper);
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        use(player, SpawnEggs.stack(EntityType.SKELETON, Tier.LEATHER), floor);
        Mob first = mobs(helper.getLevel(), floor, EntityType.SKELETON).getFirst();
        ItemStack egg = SpawnEggs.stack(EntityType.SKELETON, Tier.IRON);
        player.setItemInHand(InteractionHand.MAIN_HAND, egg);
        first.interact(player, InteractionHand.MAIN_HAND);
        List<Mob> mobs = mobs(helper.getLevel(), floor, EntityType.SKELETON);
        TestMobs.same(helper, 2, mobs.size(), "skeletons");
        helper.assertTrue(
                mobs.stream().anyMatch(mob -> AffixedMobs.get(mob).tier() == Tier.IRON),
                "no iron skeleton");
        TestMobs.same(helper, 0, egg.getCount(), "eggs left");
        clear(helper.getLevel(), floor);
        done(helper, player, floor);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSpawnerAndADispenserKeepTheEggsOfMinibosses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = floor(helper);
        ServerPlayer player = player(helper, GameType.SURVIVAL);

        BlockPos spawner = floor.above();
        level.setBlockAndUpdate(spawner, Blocks.SPAWNER.defaultBlockState());
        ItemStack egg = SpawnEggs.stack(EntityType.ZOMBIE, Tier.NETHERITE);
        use(player, egg, spawner);
        TestMobs.same(helper, 1, egg.getCount(), "miniboss eggs left after the spawner");
        helper.assertTrue(
                !((SpawnerBlockEntity) level.getBlockEntity(spawner))
                        .saveWithoutMetadata(level.registryAccess())
                        .toString()
                        .contains("minecraft:zombie"),
                "the spawner took the miniboss's egg");
        level.removeBlock(spawner, false);

        BlockPos at = floor.above();
        level.setBlockAndUpdate(
                at,
                Blocks.DISPENSER
                        .defaultBlockState()
                        .setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity dispenser = (DispenserBlockEntity) level.getBlockEntity(at);
        dispenser.setItem(0, SpawnEggs.stack(EntityType.ZOMBIE, Tier.NETHER_STAR));
        dispense(level, at);
        TestMobs.same(helper, 1, dispenser.getItem(0).getCount(), "miniboss eggs left");
        TestMobs.same(helper, 0, mobs(level, floor, EntityType.ZOMBIE).size(), "zombies");

        dispenser.setItem(0, SpawnEggs.stack(EntityType.ZOMBIE, Tier.GOLD));
        dispense(level, at);
        List<Mob> zombies = mobs(level, floor, EntityType.ZOMBIE);
        TestMobs.same(helper, 1, zombies.size(), "dispensed zombies");
        TestMobs.same(helper, Tier.GOLD, AffixedMobs.get(zombies.getFirst()).tier(), "tier");
        helper.assertTrue(dispenser.getItem(0).isEmpty(), "the gold egg wasn't used up");
        level.removeBlock(at, false);
        clear(level, floor);
        done(helper, player, floor);
    }

    private static void dispense(ServerLevel level, BlockPos at) {
        level.getBlockState(at).tick(level, at, level.getRandom());
    }

    private static BlockPos floor(GameTestHelper helper) {
        TestMobs.loadAround(helper);
        BlockPos floor = helper.absolutePos(TestMobs.POS).above(UP);
        helper.getLevel().setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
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

    private static List<Mob> mobs(ServerLevel level, BlockPos floor, EntityType<?> type) {
        return level.getEntitiesOfClass(Mob.class, around(floor), mob -> mob.getType() == type);
    }

    private static AABB around(BlockPos floor) {
        return new AABB(floor).inflate(6, 8, 6);
    }

    private static void clear(ServerLevel level, BlockPos floor) {
        level.getEntities((Entity) null, around(floor), entity -> !(entity instanceof Player))
                .forEach(Entity::discard);
    }

    private static void done(GameTestHelper helper, ServerPlayer player, BlockPos floor) {
        player.server.getPlayerList().remove(player);
        helper.getLevel().removeBlock(floor, false);
        helper.succeed();
    }
}
