package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TrimGameTest.alike;
import static io.github.virtuouz.slop.armor.test.TrimGameTest.gone;
import static io.github.virtuouz.slop.armor.test.TrimGameTest.player;

import io.github.virtuouz.slop.armor.impl.trim.CallHorse;
import io.github.virtuouz.slop.armor.impl.trim.PaleHorse;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the trims of the bosses do. The patterns here are the test's own, under the names that Slop
 * Bosses gives them, as neither mod needs the other. There are no rolls either: the test tells of
 * them as Slop Combat would.
 */
public final class TrimBossGameTest implements FabricGameTest {
    private static final Vec3 MIDDLE = new Vec3(4, 2, 4);
    private static final Set<UUID> FIGHTING = new HashSet<>();

    static {
        MayMove.rule(
                ResourceLocation.parse("slop_armor_test:boss_trims"),
                request ->
                        FIGHTING.contains(request.player().getUUID())
                                ? Optional.of(Component.literal("fight"))
                                : Optional.empty());
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = helper.spawnWithNoFreeWill(type, at);
        mob.setPersistenceRequired();
        return mob;
    }

    // Black Embers

    /** Rolls four blocks along x, a block a tick. */
    private static void rolls(GameTestHelper helper, ServerPlayer player) {
        Vec3 from = helper.absoluteVec(new Vec3(2, 2, 4));
        Vec3 along = helper.absoluteVec(new Vec3(3, 2, 4)).subtract(from);
        player.setPos(from);
        CombatSignals.ROLL.invoker().onRoll(player, from, along);
        for (int i = 1; i <= 4; i++) {
            Vec3 at = from.add(along.scale(i));
            helper.runAfterDelay(i, () -> player.setPos(at));
        }
        helper.runAfterDelay(6, () -> CombatSignals.ROLL_END.invoker().onRollEnd(player));
    }

    /** Pushes a mob over the middle of the line, and says whether it came across. */
    private static boolean crosses(GameTestHelper helper, Mob mob, double speed) {
        Vec3 from = helper.absoluteVec(new Vec3(4, 2, 2));
        Vec3 to = helper.absoluteVec(new Vec3(4, 2, 6));
        mob.setPos(from);
        for (int i = 0; i < 4 / speed + 1; i++) {
            mob.move(MoverType.SELF, to.subtract(from).normalize().scale(speed));
        }
        return mob.position().subtract(from).dot(to.subtract(from).normalize()) > 2.5;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void ordinaryMobsDontCrossTheFire(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, MIDDLE);
        alike(helper, player, "slop_bosses:morwenna", 1);
        Mob zombie = mob(helper, EntityType.ZOMBIE, new Vec3(4, 2, 2));
        Mob spider = mob(helper, EntityType.SPIDER, new Vec3(4, 2, 2));
        Mob warden = mob(helper, EntityType.WARDEN, new Vec3(4, 2, 2));
        Wolf wolf = (Wolf) mob(helper, EntityType.WOLF, new Vec3(4, 2, 2));
        wolf.tame(player);
        helper.assertTrue(crosses(helper, zombie, 0.2), "Something else holds it");
        rolls(helper, player);
        helper.runAfterDelay(
                10,
                () -> {
                    float health = zombie.getHealth();
                    for (double speed : new double[] {0.1, 0.5, 2}) {
                        helper.assertTrue(
                                !crosses(helper, zombie, speed), "A zombie crossed at " + speed);
                        helper.assertTrue(
                                !crosses(helper, spider, speed), "A spider crossed at " + speed);
                    }
                    helper.assertTrue(crosses(helper, warden, 0.2), "It stops a boss");
                    helper.assertTrue(crosses(helper, wolf, 0.2), "It stops a pet");
                    // One that was there first gets out.
                    zombie.setPos(helper.absoluteVec(new Vec3(4, 2, 4.1)));
                    Vec3 before = zombie.position();
                    Vec3 out = helper.absoluteVec(new Vec3(4, 2, 6)).subtract(before);
                    zombie.move(MoverType.SELF, out.normalize());
                    helper.assertTrue(
                            zombie.position().distanceTo(before) > 0.9, "It is stuck in the fire");
                    helper.assertTrue(zombie.getHealth() == health, "It hurts");
                });
        // Two seconds from when each ember was lit.
        helper.runAfterDelay(
                50,
                () -> {
                    helper.assertTrue(crosses(helper, zombie, 0.2), "It burns on");
                    alike(helper, player, "slop_bosses:morwenna", 0);
                    rolls(helper, player);
                });
        helper.runAfterDelay(
                60,
                () -> {
                    helper.assertTrue(crosses(helper, zombie, 0.2), "Fire without the trim");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    private static void platform(ServerPlayer player, Block block) {
        BlockPos under = player.blockPosition().below();
        for (BlockPos at : BlockPos.betweenClosed(under.offset(-6, 0, -6), under.offset(6, 0, 6))) {
            player.level().setBlockAndUpdate(at, block.defaultBlockState());
        }
    }

    /** How many of eight directions let a mob come within reach of the player. */
    private static int open(Mob mob, Vec3 center) {
        int open = 0;
        for (int i = 0; i < 8; i++) {
            Vec3 way = Vec3.directionFromRotation(0, i * 45 + 20);
            mob.setPos(center.add(way.scale(5)));
            for (int j = 0; j < 40; j++) {
                Vec3 to = center.subtract(mob.position());
                mob.move(MoverType.SELF, to.normalize().scale(Math.min(0.25, to.length())));
            }
            if (mob.position().distanceTo(center) < 2) {
                open++;
            }
        }
        return open;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void fourPiecesCloseARingThatRests(GameTestHelper helper) {
        // On floors high up, with nothing around that would hold the zombie.
        ServerPlayer three = player(helper, MIDDLE);
        ServerPlayer four = player(helper, MIDDLE);
        Vec3 high = helper.absoluteVec(MIDDLE).add(0, 40, 0);
        three.setPos(high);
        four.setPos(high.add(0, 20, 0));
        platform(three, Blocks.STONE);
        platform(four, Blocks.STONE);
        alike(helper, three, "slop_bosses:morwenna", 3);
        alike(helper, four, "slop_bosses:morwenna", 4);
        Mob zombie = mob(helper, EntityType.ZOMBIE, MIDDLE);
        for (ServerPlayer player : List.of(three, four)) {
            CombatSignals.ROLL.invoker().onRoll(player, player.position(), new Vec3(1, 0, 0));
            CombatSignals.ROLL_END.invoker().onRollEnd(player);
        }
        // The first ember lies under them, so the way ends there in any case: ask further out.
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(open(zombie, three.position()) == 8, "A ring with three");
                    int open = open(zombie, four.position());
                    helper.assertTrue(open == 0, "The ring is open in " + open + " directions");
                });
        helper.runAfterDelay(
                125,
                () -> {
                    helper.assertTrue(open(zombie, four.position()) == 8, "The ring stays");
                    CombatSignals.ROLL.invoker().onRoll(four, four.position(), new Vec3(1, 0, 0));
                    CombatSignals.ROLL_END.invoker().onRollEnd(four);
                    helper.assertTrue(open(zombie, four.position()) == 8, "A ring without a rest");
                    platform(three, Blocks.AIR);
                    platform(four, Blocks.AIR);
                    gone(helper, three, four);
                    helper.succeed();
                });
    }

    // Little Doom

    private static void pearl(GameTestHelper helper, ServerPlayer player, Vec3 at) {
        ThrownEnderpearl pearl = new ThrownEnderpearl(helper.getLevel(), player);
        pearl.setPos(helper.absoluteVec(at));
        pearl.setDeltaMovement(0, -1, 0);
        helper.getLevel().addFreshEntity(pearl);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aPearlDrawsEnemiesTogether(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(1, 2, 1));
        ServerPlayer other = player(helper, new Vec3(4, 2, 7));
        alike(helper, player, "slop_bosses:celophane", 1);
        Vec3 center = helper.absoluteVec(MIDDLE);
        List<Mob> drawn =
                List.of(
                        mob(helper, EntityType.HUSK, new Vec3(1.2, 2, 4)),
                        mob(helper, EntityType.HUSK, new Vec3(6.8, 2, 4)));
        List<Entity> stay =
                List.of(
                        other,
                        mob(helper, EntityType.WARDEN, new Vec3(4, 2, 1.2)),
                        mob(helper, EntityType.VILLAGER, new Vec3(6.5, 2, 6.5)));
        List<Vec3> before = stay.stream().map(Entity::position).toList();
        pearl(helper, player, MIDDLE.add(0, 1, 0));
        helper.runAfterDelay(
                30,
                () -> {
                    for (Mob husk : drawn) {
                        double far = husk.position().subtract(center).horizontalDistance();
                        helper.assertTrue(far < 1.6, "Still " + far + " away");
                    }
                    for (int i = 0; i < stay.size(); i++) {
                        double moved =
                                stay.get(i).position().subtract(before.get(i)).horizontalDistance();
                        helper.assertTrue(
                                moved < 0.05, stay.get(i).getName().getString() + " was drawn");
                    }
                    // Taken off, a pearl is a pearl.
                    alike(helper, player, "slop_bosses:celophane", 0);
                    drawn.getFirst().setPos(helper.absoluteVec(new Vec3(1.2, 2, 4)));
                    pearl(helper, player, MIDDLE.add(0, 1, 0));
                });
        helper.runAfterDelay(
                55,
                () -> {
                    double far = drawn.getFirst().position().subtract(center).horizontalDistance();
                    helper.assertTrue(far > 2.5, "Drawn without the trim");
                    gone(helper, player, other);
                    helper.succeed();
                });
    }

    // Champion's Step

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBlowAfterARollCarriesFurtherWithMorePieces(GameTestHelper helper) {
        floor(helper);
        mob(helper, EntityType.ZOMBIE, new Vec3(7, 2, 4));
        // 5.4 between them, of which the last one stays.
        for (int pieces : new int[] {0, 1, 3, 4}) {
            ServerPlayer player = player(helper, new Vec3(1, 2, 4));
            alike(helper, player, "slop_bosses:aveline", pieces);
            player.lookAt(
                    net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                    helper.absoluteVec(new Vec3(7, 3.2, 4)));
            player.setOnGround(true);
            player.hurtMarked = false;
            CombatSignals.ROLL.invoker().onRoll(player, player.position(), new Vec3(1, 0, 0));
            CombatSignals.ROLL_END.invoker().onRollEnd(player);
            CombatSignals.SWING.invoker().onSwing(player, false);
            helper.runAfterDelay(
                    1,
                    () -> {
                        boolean carried = player.getDeltaMovement().horizontalDistance() > 1;
                        helper.assertTrue(
                                carried == pieces >= 3,
                                pieces + (carried ? " pieces carry" : " pieces don't carry"));
                        gone(helper, player);
                    });
        }
        helper.runAfterDelay(3, helper::succeed);
    }

    // Lingering Breath

    private static void splash(
            GameTestHelper helper,
            ServerPlayer player,
            Item bottle,
            net.minecraft.core.Holder<Potion> potion,
            Vec3 at) {
        ThrownPotion thrown = new ThrownPotion(helper.getLevel(), player);
        thrown.setItem(PotionContents.createItemStack(bottle, potion));
        thrown.setPos(helper.absoluteVec(at));
        thrown.setDeltaMovement(0, -1, 0);
        helper.getLevel().addFreshEntity(thrown);
    }

    private static List<AreaEffectCloud> clouds(GameTestHelper helper) {
        return helper.getLevel()
                .getEntitiesOfClass(
                        AreaEffectCloud.class, AABB.ofSize(helper.absoluteVec(MIDDLE), 9, 9, 9));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void splashPotionsLeaveACloud(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(1, 2, 1));
        splash(helper, player, Items.SPLASH_POTION, Potions.SWIFTNESS, MIDDLE);
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(clouds(helper).isEmpty(), "A cloud without the trim");
                    alike(helper, player, "slop_bosses:ondine", 1);
                    splash(helper, player, Items.SPLASH_POTION, Potions.WATER, MIDDLE);
                });
        helper.runAfterDelay(
                10,
                () -> {
                    helper.assertTrue(clouds(helper).isEmpty(), "A cloud of water");
                    splash(helper, player, Items.LINGERING_POTION, Potions.SWIFTNESS, MIDDLE);
                });
        helper.runAfterDelay(
                15,
                () -> {
                    helper.assertTrue(clouds(helper).size() == 1, "A lingering potion left more");
                    clouds(helper).forEach(Entity::discard);
                    splash(helper, player, Items.SPLASH_POTION, Potions.SWIFTNESS, MIDDLE);
                });
        helper.runAfterDelay(
                20,
                () -> {
                    List<AreaEffectCloud> clouds = clouds(helper);
                    helper.assertTrue(clouds.size() == 1, clouds.size() + " clouds");
                    helper.assertTrue(clouds.getFirst().getDuration() == 60, "Not three seconds");
                    helper.assertTrue(clouds.getFirst().getOwner() == player, "Nobody's cloud");
                });
        helper.runAfterDelay(
                95,
                () -> {
                    helper.assertTrue(clouds(helper).isEmpty(), "It stays");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    // One Hand Too Many

    /** Uses up what is in a hand, as the game does when a block is placed or a snowball thrown. */
    private static void useUp(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Item item = stack.getItem();
        stack.shrink(stack.getCount());
        player.awardStat(Stats.ITEM_USED.get(item));
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aThirdHandRefillsWhatIsUsedUp(GameTestHelper helper) {
        ServerPlayer player = player(helper, MIDDLE);
        alike(helper, player, "slop_bosses:frater", 1);
        var inventory = player.getInventory();
        inventory.selected = 0;
        inventory.setItem(0, new ItemStack(Items.TORCH));
        inventory.setItem(20, new ItemStack(Items.TORCH, 30));
        inventory.setItem(21, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SNOWBALL));
        inventory.setItem(22, new ItemStack(Items.SNOWBALL, 5));
        helper.runAfterDelay(
                2,
                () -> {
                    useUp(player, InteractionHand.MAIN_HAND);
                    useUp(player, InteractionHand.OFF_HAND);
                });
        helper.runAfterDelay(
                4,
                () -> {
                    helper.assertTrue(player.getMainHandItem().getCount() == 30, "Nothing came");
                    helper.assertTrue(count(player, Items.TORCH) == 30, "Torches out of nothing");
                    helper.assertTrue(
                            player.getOffhandItem().isEmpty(), "One piece serves the other hand");
                    // Dropped or put away isn't used up.
                    inventory.setItem(20, new ItemStack(Items.TORCH, 7));
                    inventory.setItem(0, ItemStack.EMPTY);
                });
        helper.runAfterDelay(
                6,
                () -> {
                    helper.assertTrue(player.getMainHandItem().isEmpty(), "Refilled all the same");
                    inventory.setItem(0, new ItemStack(Items.TOTEM_OF_UNDYING));
                });
        helper.runAfterDelay(8, () -> useUp(player, InteractionHand.MAIN_HAND));
        helper.runAfterDelay(
                10,
                () -> {
                    helper.assertTrue(player.getMainHandItem().isEmpty(), "A second totem");
                    gone(helper, player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void morePiecesReplaceToolsAndReachIntoBoxes(GameTestHelper helper) {
        ServerPlayer two = player(helper, MIDDLE);
        ServerPlayer four = player(helper, MIDDLE);
        alike(helper, two, "slop_bosses:frater", 2);
        alike(helper, four, "slop_bosses:frater", 4);
        for (ServerPlayer player : List.of(two, four)) {
            var inventory = player.getInventory();
            inventory.selected = 0;
            ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
            pick.setDamageValue(pick.getMaxDamage() - 1);
            inventory.setItem(0, pick);
            ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
            worn.setDamageValue(7);
            inventory.setItem(10, worn);
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(
                    DataComponents.CONTAINER,
                    ItemContainerContents.fromItems(
                            List.of(
                                    new ItemStack(Items.DIRT, 3),
                                    ItemStack.EMPTY,
                                    new ItemStack(Items.TORCH, 9),
                                    new ItemStack(Items.TORCH, 4))));
            inventory.setItem(11, box);
            ItemStack bundle = new ItemStack(Items.BUNDLE);
            bundle.set(
                    DataComponents.BUNDLE_CONTENTS,
                    new BundleContents(List.of(new ItemStack(Items.SNOWBALL, 2))));
            inventory.setItem(12, bundle);
        }
        helper.runAfterDelay(
                2,
                () -> {
                    for (ServerPlayer player : List.of(two, four)) {
                        player.getMainHandItem().hurtAndBreak(5, player, EquipmentSlot.MAINHAND);
                    }
                });
        helper.runAfterDelay(
                4,
                () -> {
                    helper.assertTrue(two.getMainHandItem().isEmpty(), "Two replace a tool");
                    helper.assertTrue(four.getMainHandItem().getDamageValue() == 7, "Four don't");
                    for (ServerPlayer player : List.of(two, four)) {
                        player.getInventory().setItem(0, new ItemStack(Items.TORCH));
                    }
                });
        helper.runAfterDelay(
                6,
                () -> {
                    useUp(two, InteractionHand.MAIN_HAND);
                    useUp(four, InteractionHand.MAIN_HAND);
                });
        helper.runAfterDelay(
                8,
                () -> {
                    helper.assertTrue(two.getMainHandItem().isEmpty(), "Two reach into a box");
                    helper.assertTrue(
                            four.getMainHandItem().getCount() == 9, "Four don't reach into a box");
                    List<ItemStack> left =
                            four.getInventory().getItem(11).get(DataComponents.CONTAINER).stream()
                                    .toList();
                    helper.assertTrue(
                            left.size() == 4
                                    && left.get(0).getCount() == 3
                                    && left.get(2).isEmpty()
                                    && left.get(3).getCount() == 4,
                            "The box holds " + left);
                    four.getInventory().setItem(0, new ItemStack(Items.SNOWBALL));
                });
        helper.runAfterDelay(10, () -> useUp(four, InteractionHand.MAIN_HAND));
        helper.runAfterDelay(
                12,
                () -> {
                    helper.assertTrue(four.getMainHandItem().isEmpty(), "Bundles without gold");
                    gone(helper, two, four);
                    helper.succeed();
                });
    }

    // The Pale Horse

    private static void call(ServerPlayer player) {
        player.setShiftKeyDown(true);
        CallHorse.call(player);
        player.setShiftKeyDown(false);
    }

    private static List<PaleHorse> horses(ServerPlayer owner) {
        return owner.serverLevel()
                .getEntitiesOfClass(
                        PaleHorse.class,
                        owner.getBoundingBox().inflate(12),
                        horse -> owner.getUUID().equals(horse.getOwnerUUID()));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aPaleHorseComesForItsRiderOnly(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, MIDDLE);
        ServerPlayer other = player(helper, MIDDLE);
        player.getInventory().clearContent();
        call(player);
        helper.assertTrue(horses(player).isEmpty(), "It came without the trim");
        alike(helper, player, "slop_bosses:bula", 1);
        FIGHTING.add(player.getUUID());
        call(player);
        helper.assertTrue(horses(player).isEmpty(), "It came into a fight");
        FIGHTING.remove(player.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        call(player);
        helper.assertTrue(horses(player).isEmpty(), "It came to a full hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        call(player);
        call(player);
        helper.assertTrue(horses(player).size() == 1, horses(player).size() + " horses");
        PaleHorse horse = horses(player).getFirst();
        horse.mobInteract(other, InteractionHand.MAIN_HAND);
        helper.assertTrue(!horse.isVehicle(), "Somebody else rides it");
        float looks = player.getYRot();
        horse.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                Mth.degreesDifferenceAbs(looks, player.getYRot()) < 1,
                "Getting on should not turn the rider");
        helper.assertTrue(player.getVehicle() == horse, "It can't be ridden");
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(horse.isAlive(), "It left its rider");
                    helper.assertTrue(
                            !horse.canStandOnFluid(Fluids.WATER.defaultFluidState()),
                            "One piece goes over water");
                    player.stopRiding();
                });
        helper.runAfterDelay(
                8,
                () -> {
                    helper.assertTrue(horse.isRemoved(), "It stays without a rider");
                    call(player);
                    helper.assertTrue(horses(player).isEmpty(), "It needs no rest");
                    gone(helper, player, other);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void withFourItGoesOverWaterButNotIntoAFight(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, MIDDLE);
        player.getInventory().clearContent();
        alike(helper, player, "slop_bosses:bula", 4);
        call(player);
        PaleHorse horse = horses(player).getFirst();
        horse.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(
                            horse.canStandOnFluid(Fluids.WATER.defaultFluidState()),
                            "It sinks in water");
                    helper.assertTrue(
                            !horse.canStandOnFluid(Fluids.LAVA.defaultFluidState()),
                            "It goes over lava");
                    FIGHTING.add(player.getUUID());
                });
        helper.runAfterDelay(
                20,
                () -> {
                    helper.assertTrue(
                            horse.isRemoved() && !player.isPassenger(), "It came into a fight");
                    FIGHTING.remove(player.getUUID());
                    gone(helper, player);
                    helper.succeed();
                });
    }

    /** It is nobody's any more once the armor is off or its rider has left. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theHorseLeavesWithTheTrimOrItsRider(GameTestHelper helper) {
        floor(helper);
        ServerPlayer undresses = player(helper, new Vec3(2, 2, 2));
        ServerPlayer leaves = player(helper, new Vec3(6, 2, 6));
        for (ServerPlayer player : List.of(undresses, leaves)) {
            player.getInventory().clearContent();
            alike(helper, player, "slop_bosses:bula", 4);
            call(player);
        }
        PaleHorse one = horses(undresses).getFirst();
        PaleHorse two = horses(leaves).getFirst();
        alike(helper, undresses, "slop_bosses:bula", 0);
        gone(helper, leaves);
        helper.runAfterDelay(
                3,
                () -> {
                    helper.assertTrue(one.isRemoved(), "It stays without the trim");
                    helper.assertTrue(two.isRemoved(), "It stays without its owner");
                    gone(helper, undresses);
                    helper.succeed();
                });
    }
}
