package io.github.virtuouz.slop.poi.world;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What is in the containers of a place, and how those behave who live and are held there. */
public final class ResidentsGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_places_test");
    private static final int OPENINGS = 200;

    private static void fill(GameTestHelper helper, BlockPos pos, BlockState state, String table) {
        helper.setBlock(pos, state);
        ((RandomizableContainer) helper.getBlockEntity(pos))
                .setLootTable(
                        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table)),
                        helper.getLevel().random.nextLong());
    }

    private static BlockState barrel() {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.SOUTH);
    }

    /** What comes out of a table over many openings, by item. */
    private static Map<String, Integer> opened(GameTestHelper helper, String table) {
        BlockPos pos = new BlockPos(1, 2, 1);
        Map<String, Integer> found = new TreeMap<>();
        Map<String, Integer> blades = new TreeMap<>();
        for (int i = 0; i < OPENINGS; i++) {
            helper.setBlock(pos, Blocks.AIR);
            fill(helper, pos, barrel(), table);
            Container container = (Container) helper.getBlockEntity(pos);
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty()) {
                    String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                    found.merge(id, 1, Integer::sum);
                    if (id.startsWith("slop_weapons:")) {
                        blades.merge(stack.getHoverName().getString(), 1, Integer::sum);
                    }
                }
            }
            container.clearContent();
        }
        helper.setBlock(pos, Blocks.AIR);
        LOGGER.info("{} over {} openings: {}, blades {}", table, OPENINGS, found, blades);
        return found;
    }

    private static boolean food(String id) {
        return BuiltInRegistries.ITEM
                .get(ResourceLocation.parse(id))
                .components()
                .has(net.minecraft.core.component.DataComponents.FOOD);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aKitchenBarrelHoldsFood(GameTestHelper helper) {
        Map<String, Integer> found = opened(helper, "slop_poi:themes/small/kitchen");
        int all = found.values().stream().mapToInt(Integer::intValue).sum();
        int food =
                found.entrySet().stream()
                        .filter(e -> food(e.getKey()) || e.getKey().endsWith(":sugar"))
                        .mapToInt(Map.Entry::getValue)
                        .sum();
        int blades =
                found.entrySet().stream()
                        .filter(e -> e.getKey().startsWith("slop_weapons:"))
                        .mapToInt(Map.Entry::getValue)
                        .sum();
        helper.assertTrue(food > all * 0.85, "only " + food + " of " + all + " is food");
        helper.assertTrue(
                !found.containsKey("minecraft:stick"), "a weapon that isn't there left its stick");
        if (FabricLoader.getInstance().isModLoaded("slop_weapons")) {
            helper.assertTrue(
                    blades > OPENINGS * 0.04 && blades < OPENINGS * 0.18,
                    blades + " blades in " + OPENINGS + " barrels");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anArmoryChestHoldsGearFirst(GameTestHelper helper) {
        Map<String, Integer> found = opened(helper, "slop_poi:themes/armory");
        int all = found.values().stream().mapToInt(Integer::intValue).sum();
        int gear =
                found.entrySet().stream()
                        .filter(e ->
                                BuiltInRegistries.ITEM
                                                .get(ResourceLocation.parse(e.getKey()))
                                                .getDefaultMaxStackSize()
                                        == 1)
                        .mapToInt(Map.Entry::getValue)
                        .sum();
        helper.assertTrue(gear * 2 > all, "only " + gear + " of " + all + " is gear");
        helper.succeed();
    }

    /** As with any chest of the game: a hopper below empties it, and breaking it drops it all. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void hoppersAndBreakingWork(GameTestHelper helper) {
        BlockPos above = new BlockPos(2, 3, 2);
        helper.setBlock(
                above.below(),
                Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        fill(helper, above, barrel(), "slop_poi:themes/small/storeroom");
        BlockPos broken = new BlockPos(6, 2, 6);
        fill(helper, broken, barrel(), "slop_poi:themes/small/storeroom");
        helper.getLevel().destroyBlock(helper.absolutePos(broken), true);
        helper.succeedWhen(() -> {
            Container hopper = (Container) helper.getBlockEntity(above.below());
            helper.assertTrue(!hopper.isEmpty(), "the hopper got nothing");
            List<ItemEntity> dropped = helper.getEntities(EntityType.ITEM, broken, 3);
            helper.assertTrue(
                    dropped.stream().anyMatch(item -> !item.getItem().is(Items.BARREL)),
                    "nothing fell out of the broken barrel");
        });
    }

    private static Mob spawn(
            GameTestHelper helper, EntityType<? extends Mob> type, BlockPos at, Canvas.Duty kind) {
        Mob mob = type.create(helper.getLevel());
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(at));
        mob.moveTo(pos.x, pos.y, pos.z, 0, 0);
        mob.setPersistenceRequired();
        Watch.set(mob, new Watch(helper.absolutePos(at), Direction.SOUTH, kind));
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** They see each other all the time, and still one is held and the other holds. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void guardsStayAndCaptivesLive(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        // A cell two blocks wide.
        for (int x = 0; x < 4; x++) {
            for (int y = 2; y < 4; y++) {
                helper.setBlock(x, y, 2, Blocks.IRON_BARS);
                helper.setBlock(3, y, 0, Blocks.IRON_BARS);
                helper.setBlock(3, y, 1, Blocks.IRON_BARS);
                helper.setBlock(0, y, 0, Blocks.IRON_BARS);
                helper.setBlock(0, y, 1, Blocks.IRON_BARS);
            }
        }
        Mob captive =
                spawn(helper, EntityType.VILLAGER, new BlockPos(1, 2, 1), Canvas.Duty.CAPTIVE);
        BlockPos post = new BlockPos(5, 2, 5);
        Mob guard = spawn(helper, EntityType.VINDICATOR, post, Canvas.Duty.POST);
        helper.runAfterDelay(20, () -> guard.setDeltaMovement(-0.6, 0.2, 0));
        helper.runAfterDelay(
                360,
                () -> {
                    helper.assertTrue(captive.isAlive(), "the captive is dead");
                    helper.assertTrue(
                            captive.getHealth() == captive.getMaxHealth(), "the captive was hurt");
                    helper.assertTrue(guard.getTarget() == null, "the guard is after the captive");
                    Vec3 home = Vec3.atBottomCenterOf(helper.absolutePos(post));
                    helper.assertTrue(
                            guard.position().distanceTo(home) < 1.5,
                            "the guard left its post by " + guard.position().distanceTo(home));
                    var saved = new net.minecraft.nbt.CompoundTag();
                    guard.saveWithoutId(saved);
                    Mob again = EntityType.VINDICATOR.create(helper.getLevel());
                    again.load(saved);
                    helper.assertTrue(
                            Watch.of(again).isPresent(), "the post is forgotten when saved");
                    helper.succeed();
                });
    }

    /** A room full of things one can jump on, and everybody who may live in one. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1400)
    public void nobodyClimbsTheFurniture(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                boolean wall = x == 0 || z == 0 || x == 7 || z == 7;
                helper.setBlock(x, 1, z, Blocks.STONE);
                for (int y = 2; y < 5; y++) {
                    helper.setBlock(x, y, z, wall ? Blocks.STONE : Blocks.AIR);
                }
            }
        }
        for (int x = 2; x < 7; x += 2) {
            for (int z = 2; z < 7; z += 2) {
                helper.setBlock(x, 2, z, Blocks.BARREL);
            }
        }
        List<EntityType<? extends Mob>> types =
                List.of(
                        EntityType.PILLAGER,
                        EntityType.VINDICATOR,
                        EntityType.EVOKER,
                        EntityType.ZOMBIE);
        List<Mob> mobs = new java.util.ArrayList<>();
        for (int i = 0; i < types.size(); i++) {
            BlockPos at = new BlockPos(1 + 2 * (i % 2), 2, 1 + 2 * (i / 2));
            mobs.add(spawn(helper, types.get(i), at, Canvas.Duty.ROOM));
        }
        double floor = helper.absolutePos(new BlockPos(0, 2, 0)).getY();
        java.util.Set<String> climbed = new java.util.TreeSet<>();
        java.util.Set<String> walked = new java.util.TreeSet<>();
        List<Vec3> first = mobs.stream().map(Mob::position).toList();
        helper.onEachTick(() -> {
            for (int i = 0; i < mobs.size(); i++) {
                Mob mob = mobs.get(i);
                if (mob.onGround() && mob.getY() > floor + 0.7) {
                    climbed.add(mob.getType().toShortString());
                }
                if (mob.position().distanceTo(first.get(i)) > 1.2) {
                    walked.add(mob.getType().toShortString());
                }
            }
        });
        helper.runAfterDelay(
                1200,
                () -> {
                    LOGGER.info("Walked about: {}, climbed: {}", walked, climbed);
                    helper.assertTrue(climbed.isEmpty(), "on the furniture: " + climbed);
                    helper.assertTrue(walked.size() >= 2, "only these walked: " + walked);
                    helper.succeed();
                });
    }
}
