package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TrimGameTest.alike;
import static io.github.virtuouz.slop.armor.test.TrimGameTest.gone;
import static io.github.virtuouz.slop.armor.test.TrimGameTest.player;

import io.github.virtuouz.slop.armor.impl.trim.OresMessage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Trims that help with trees, ore, meat and fields. */
public final class TrimGatherGameTest implements FabricGameTest {
    // Out of the way of what falls and grows in the middle.
    private static final Vec3 ASIDE = new Vec3(1.5, 2, 1.5);
    private static final BlockPos STUMP = new BlockPos(4, 2, 4);

    private static final Set<BlockPos> CLAIMED = new HashSet<>();
    private static final Map<UUID, List<BlockPos>> BROKEN = new HashMap<>();

    static {
        PlayerBlockBreakEvents.BEFORE.register(
                (level, player, pos, state, entity) -> !CLAIMED.contains(pos));
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) ->
                BROKEN.computeIfAbsent(player.getUUID(), key -> new ArrayList<>())
                        .add(pos.immutable()));
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityType.ITEM).stream()
                .map(ItemEntity::getItem)
                .filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }

    private static void holds(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    private static boolean breaks(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        return player.gameMode.destroyBlock(helper.absolutePos(at));
    }

    // Wild

    /** Five logs high, with leaves around the upper two. */
    private static void tree(GameTestHelper helper, boolean grown) {
        BlockState leaves =
                Blocks.OAK_LEAVES
                        .defaultBlockState()
                        .setValue(LeavesBlock.PERSISTENT, !grown)
                        .setValue(LeavesBlock.DISTANCE, 1);
        for (int y = 0; y < 5; y++) {
            helper.setBlock(STUMP.above(y), Blocks.OAK_LOG);
            if (y >= 3) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    helper.setBlock(STUMP.above(y).relative(side), leaves);
                }
            }
        }
    }

    private static List<Integer> standing(GameTestHelper helper) {
        return IntStream.range(0, 5)
                .filter(y -> helper.getBlockState(STUMP.above(y)).is(Blocks.OAK_LOG))
                .boxed()
                .toList();
    }

    /** What is left of the tree a moment after somebody chops its lowest log. */
    private static void chops(
            GameTestHelper helper, ServerPlayer player, List<Integer> left, String when) {
        helper.assertTrue(breaks(helper, player, STUMP), "Couldn't chop at all");
        helper.runAfterDelay(
                6,
                () -> {
                    helper.assertTrue(
                            standing(helper).equals(left), when + ": left " + standing(helper));
                    CLAIMED.remove(helper.absolutePos(STUMP.above(3)));
                    gone(helper, player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wildFellsATreeLogByLog(GameTestHelper helper) {
        tree(helper, true);
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "wild", 1);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        holds(player, axe);
        helper.assertTrue(breaks(helper, player, STUMP), "Couldn't chop at all");
        helper.runAfterDelay(
                6,
                () -> {
                    helper.assertTrue(
                            standing(helper).isEmpty(), "Still there: " + standing(helper));
                    helper.assertTrue(
                            axe.getDamageValue() == 5, "Wear of the axe: " + axe.getDamageValue());
                    int logs = dropped(helper, Items.OAK_LOG);
                    helper.assertTrue(logs == 5, logs + " logs dropped");
                    List<BlockPos> told = BROKEN.get(player.getUUID());
                    helper.assertTrue(told.size() == 5, "Other mods were told of " + told);
                    gone(helper, player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wildLeavesHousesStanding(GameTestHelper helper) {
        tree(helper, false);
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "wild", 4);
        chops(helper, player, List.of(1, 2, 3, 4), "Leaves that somebody placed");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wildRestsWhileSneaking(GameTestHelper helper) {
        tree(helper, true);
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "wild", 4);
        player.setShiftKeyDown(true);
        chops(helper, player, List.of(1, 2, 3, 4), "Sneaking");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wildDoesNothingForBuilders(GameTestHelper helper) {
        tree(helper, true);
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "wild", 4);
        player.setGameMode(GameType.CREATIVE);
        chops(helper, player, List.of(1, 2, 3, 4), "In creative mode");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wildStopsAtWhatIsProtected(GameTestHelper helper) {
        tree(helper, true);
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "wild", 4);
        CLAIMED.add(helper.absolutePos(STUMP.above(3)));
        chops(helper, player, List.of(3, 4), "The fourth log is protected");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wildSparesTheLastBitOfATool(GameTestHelper helper) {
        tree(helper, true);
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "wild", 4);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        axe.setDamageValue(axe.getMaxDamage() - 3);
        holds(player, axe);
        chops(helper, player, List.of(2, 3, 4), "Two uses and a last one");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wildFellsNoMoreThanItsStep(GameTestHelper helper) {
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        BlockPos low = new BlockPos(3, 2, 3);
        for (BlockPos at : BlockPos.betweenClosed(low, low.offset(2, 2, 2))) {
            helper.setBlock(at, Blocks.OAK_LOG);
            helper.setBlock(at.getX(), 5, at.getZ(), leaves);
        }
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "wild", 1);
        breaks(helper, player, STUMP);
        helper.runAfterDelay(
                10,
                () -> {
                    long left =
                            BlockPos.betweenClosedStream(low, low.offset(2, 2, 2))
                                    .filter(at -> helper.getBlockState(at).is(Blocks.OAK_LOG))
                                    .count();
                    helper.assertTrue(left == 27 - 1 - 16, left + " logs left");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    /** Vex and others ask whether a block may be broken, and don't break it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aQuestionFellsNothing(GameTestHelper helper) {
        tree(helper, true);
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "wild", 4);
        BlockPos at = helper.absolutePos(STUMP);
        PlayerBlockBreakEvents.BEFORE
                .invoker()
                .beforeBlockBreak(
                        helper.getLevel(), player, at, helper.getLevel().getBlockState(at), null);
        helper.runAfterDelay(
                6,
                () -> {
                    helper.assertTrue(standing(helper).size() == 5, "" + standing(helper));
                    gone(helper, player);
                    helper.succeed();
                });
    }

    // Rib

    @GameTest(template = EMPTY_STRUCTURE)
    public void ribSmeltsAndGivesOneMore(GameTestHelper helper) {
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "rib", 1);
        holds(player, new ItemStack(Items.IRON_PICKAXE));
        mines(helper, player, Blocks.IRON_ORE, 10);
        mines(helper, player, Blocks.STONE, 1);
        helper.assertTrue(dropped(helper, Items.RAW_IRON) == 0, "Raw iron");
        int iron = dropped(helper, Items.IRON_INGOT);
        helper.assertTrue(iron == 11, iron + " iron from ten ores");
        helper.assertTrue(dropped(helper, Items.COBBLESTONE) == 1, "Only ore is smelted");
        // The count goes on whatever is worn: the 12th to the 20th.
        alike(helper, player, "rib", 4);
        mines(helper, player, Blocks.DEEPSLATE_IRON_ORE, 10);
        iron = dropped(helper, Items.IRON_INGOT) - iron;
        helper.assertTrue(iron == 13, iron + " iron from ten more, of which every fourth counts");
        gone(helper, player);
        helper.succeed();
    }

    private static void mines(GameTestHelper helper, ServerPlayer player, Block block, int times) {
        for (int i = 0; i < times; i++) {
            helper.setBlock(STUMP, block);
            breaks(helper, player, STUMP);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ribLeavesSilkTouchAlone(GameTestHelper helper) {
        ServerPlayer player = player(helper, ASIDE);
        alike(helper, player, "rib", 4);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        pickaxe.enchant(
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.SILK_TOUCH),
                1);
        holds(player, pickaxe);
        mines(helper, player, Blocks.IRON_ORE, 8);
        helper.assertTrue(
                dropped(helper, Items.IRON_ORE) == 8 && dropped(helper, Items.IRON_INGOT) == 0,
                "Ore: " + dropped(helper, Items.IRON_ORE));
        gone(helper, player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ribCooksOnlyItsWearersKills(GameTestHelper helper) {
        ServerPlayer player = player(helper, ASIDE);
        ServerPlayer other = player(helper, ASIDE);
        alike(helper, player, "rib", 1);
        kill(helper, player);
        helper.assertTrue(
                dropped(helper, Items.COOKED_BEEF) > 0 && dropped(helper, Items.BEEF) == 0,
                "The wearer's beef is raw");
        kill(helper, other);
        helper.assertTrue(dropped(helper, Items.BEEF) > 0, "Somebody else's beef is cooked");
        gone(helper, player, other);
        helper.succeed();
    }

    private static void kill(GameTestHelper helper, ServerPlayer player) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, STUMP);
        cow.hurt(player.damageSources().playerAttack(player), 1000);
    }

    // Raiser

    /** The game's own mock player always counts as creative, who get no drops. */
    private static ServerPlayer survivor(GameTestHelper helper) {
        return new Listener<>(helper, ASIDE, OresMessage.TYPE).player;
    }

    /** Seven by seven of ripe wheat around the middle. */
    private static void field(GameTestHelper helper) {
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                helper.setBlock(
                        x,
                        1,
                        z,
                        Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                helper.setBlock(x, 2, z, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
            }
        }
    }

    private static InteractionResult clicks(GameTestHelper helper, ServerPlayer player) {
        BlockPos at = helper.absolutePos(STUMP);
        return player.gameMode.useItemOn(
                player,
                helper.getLevel(),
                player.getMainHandItem(),
                InteractionHand.MAIN_HAND,
                new BlockHitResult(at.getCenter(), Direction.UP, at, false));
    }

    private static long young(GameTestHelper helper) {
        return BlockPos.betweenClosedStream(1, 2, 1, 7, 2, 7)
                .filter(at -> helper.getBlockState(at).equals(Blocks.WHEAT.defaultBlockState()))
                .count();
    }

    @GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
    public void raiserHarvestsAndSowsAgain(GameTestHelper helper) {
        field(helper);
        ServerPlayer player = survivor(helper);
        alike(helper, player, "raiser", 1);
        BlockPos claimed = helper.absolutePos(STUMP.north());
        CLAIMED.add(claimed);
        helper.assertTrue(clicks(helper, player).consumesAction(), "The click did nothing");
        helper.runAfterDelay(
                5,
                () -> {
                    CLAIMED.remove(claimed);
                    long young = young(helper);
                    helper.assertTrue(
                            young == 8, young + " of three by three, of which one is protected");
                    int wheat = dropped(helper, Items.WHEAT);
                    helper.assertTrue(wheat == 8, wheat + " wheat");
                    alike(helper, player, "raiser", 2);
                    helper.assertTrue(
                            !clicks(helper, player).consumesAction(), "Harvested what is young");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
    public void raiserLeavesTheClickToSneakers(GameTestHelper helper) {
        field(helper);
        ServerPlayer player = survivor(helper);
        alike(helper, player, "raiser", 4);
        player.setShiftKeyDown(true);
        helper.assertTrue(!clicks(helper, player).consumesAction(), "Harvested while sneaking");
        player.setShiftKeyDown(false);
        alike(helper, player, "raiser", 0);
        helper.assertTrue(!clicks(helper, player).consumesAction(), "Harvested without the trim");
        helper.assertTrue(young(helper) == 0, young(helper) + " harvested");
        gone(helper, player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void raiserHarvestsNetherWart(GameTestHelper helper) {
        helper.setBlock(STUMP.below(), Blocks.SOUL_SAND);
        helper.setBlock(
                STUMP,
                Blocks.NETHER_WART
                        .defaultBlockState()
                        .setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE));
        ServerPlayer player = survivor(helper);
        alike(helper, player, "raiser", 1);
        clicks(helper, player);
        helper.assertBlockState(
                STUMP, state -> state.getValue(NetherWartBlock.AGE) == 0, () -> "Not sown again");
        // Two to four, less the one that was sown.
        int wart = dropped(helper, Items.NETHER_WART);
        helper.assertTrue(wart >= 1 && wart <= 3, wart + " wart");
        gone(helper, player);
        helper.succeed();
    }

    // Bolt

    @GameTest(template = EMPTY_STRUCTURE)
    public void boltShowsMoreOfTheSameKind(GameTestHelper helper) {
        var wearer = new Listener<>(helper, ASIDE, OresMessage.TYPE);
        var other = new Listener<>(helper, ASIDE, OresMessage.TYPE);
        alike(helper, wearer.player, "bolt", 1);
        BlockPos near = STUMP.east(2);
        BlockPos deep = STUMP.above(4);
        helper.setBlock(STUMP, Blocks.IRON_ORE);
        helper.setBlock(near, Blocks.IRON_ORE);
        helper.setBlock(deep, Blocks.DEEPSLATE_IRON_ORE);
        helper.setBlock(STUMP.west(2), Blocks.GOLD_ORE);
        helper.setBlock(STUMP.above(7), Blocks.IRON_ORE);
        breaks(helper, wearer.player, STUMP);
        helper.runAfterDelay(
                4,
                () -> {
                    List<OresMessage> told = wearer.told();
                    helper.assertTrue(told.size() == 1, "Told " + told);
                    List<BlockPos> wanted =
                            List.of(helper.absolutePos(near), helper.absolutePos(deep));
                    helper.assertTrue(
                            told.getFirst().ores().equals(wanted),
                            told.getFirst().ores() + ", not " + wanted);
                    helper.assertTrue(other.told().isEmpty(), "Somebody else is told");
                    helper.setBlock(STUMP.above(7), Blocks.AIR);
                    gone(helper, wearer.player, other.player);
                    helper.succeed();
                });
    }

    /**
     * The widest search takes several ticks, and shows only so many. In an ore that no test nearby
     * has.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void boltShowsNoMoreThanTheSettingsAllow(GameTestHelper helper) {
        var wearer = new Listener<>(helper, ASIDE, OresMessage.TYPE);
        alike(helper, wearer.player, "bolt", 4);
        for (BlockPos at : BlockPos.betweenClosed(2, 2, 3, 5, 5, 5)) {
            helper.setBlock(at, Blocks.NETHER_QUARTZ_ORE);
        }
        breaks(helper, wearer.player, STUMP);
        helper.runAfterDelay(
                4,
                () -> {
                    List<OresMessage> told = wearer.told();
                    helper.assertTrue(
                            told.size() == 1 && told.getFirst().ores().size() == 32,
                            "Told " + told);
                    for (BlockPos at : BlockPos.betweenClosed(2, 2, 3, 5, 5, 5)) {
                        helper.setBlock(at, Blocks.AIR);
                    }
                    helper.setBlock(STUMP, Blocks.NETHER_QUARTZ_ORE);
                    breaks(helper, wearer.player, STUMP);
                });
        helper.runAfterDelay(
                12,
                () -> {
                    helper.assertTrue(wearer.told().isEmpty(), "Told of nothing");
                    gone(helper, wearer.player);
                    helper.succeed();
                });
    }
}
