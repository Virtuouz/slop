package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.near;
import static io.github.virtuouz.slop.armor.test.TestArmor.rolled;

import io.github.virtuouz.slop.armor.impl.gem.Cling;
import io.github.virtuouz.slop.armor.impl.gem.Coffin;
import io.github.virtuouz.slop.armor.impl.gem.GallowsThread;
import io.github.virtuouz.slop.armor.impl.gem.GemItem;
import io.github.virtuouz.slop.armor.impl.gem.Leap;
import io.github.virtuouz.slop.armor.impl.gem.Patience;
import io.github.virtuouz.slop.armor.impl.gem.PatientShell;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.core.impl.gear.GearSettings;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Each gem for armor does what its text says, with the numbers of its file. */
public final class ArmorGemsGameTest implements FabricGameTest {
    private static final Vec3 AT = new Vec3(4, 2, 4);
    // Whom the tests hold, as a possession would.
    private static final Set<UUID> HELD = Collections.synchronizedSet(new HashSet<>());

    static {
        Held.when(player -> HELD.contains(player.getUUID()));
    }

    // The mock server player is what gems are at work for.
    @SuppressWarnings("removal")
    private static ServerPlayer wearing(GameTestHelper helper, String... gems) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(AT));
        for (int i = 0; i < 70; i++) {
            player.tick();
        }
        player.setOnGround(true);
        player.setYRot(0);
        player.setXRot(0);
        if (gems.length > 0) {
            player.setItemSlot(
                    EquipmentSlot.CHEST,
                    rolled(
                            Items.LEATHER_CHESTPLATE,
                            "{rarity:'slop_armor:legendary',gems:['slop_armor:"
                                    + String.join("','slop_armor:", gems)
                                    + "']}"));
        }
        return player;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        leave(helper, player);
        helper.succeed();
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob mob = helper.spawnWithNoFreeWill(type, new BlockPos(4, 2, 6));
        mob.setPos(helper.absoluteVec(new Vec3(4, 2, 6)));
        return mob;
    }

    /** What a hit that no armor softens takes from a player with full health. */
    private static double lost(ServerPlayer player, DamageSource source, float amount) {
        player.invulnerableTime = 0;
        player.setHealth(20);
        player.hurt(source, amount);
        return 20 - player.getHealth();
    }

    private static DamageSource hit(Mob by) {
        return by.damageSources().indirectMagic(by, by);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theLeapWorksOnceInTheAirAndHitsHurtMoreUntilLanding(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "dead_mans_leap");
        Mob husk = mob(helper, EntityType.HUSK);
        helper.assertFalse(Leap.leap(player), "From the ground");
        player.setOnGround(false);
        player.fallDistance = 10;
        HELD.add(player.getUUID());
        helper.assertFalse(Leap.leap(player), "While held");
        HELD.remove(player.getUUID());
        helper.assertTrue(Leap.leap(player), "Not in the air");
        helper.assertFalse(Leap.leap(player), "Twice");
        near(helper, lost(player, hit(husk), 8), 10, "After a leap");
        near(helper, lost(player, player.damageSources().magic(), 8), 8, "No hit");
        // The game forgets a fall as soon as somebody goes up.
        player.fallDistance = 0;
        helper.runAfterDelay(
                2,
                () -> {
                    near(helper, player.fallDistance, 10, "The fall before the leap");
                    player.setOnGround(true);
                });
        helper.runAfterDelay(
                4,
                () -> {
                    near(helper, lost(player, hit(husk), 8), 8, "After landing");
                    player.setOnGround(false);
                    helper.assertTrue(Leap.leap(player), "Not after landing");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withoutTheGemNothingWorks(GameTestHelper helper) {
        ServerPlayer player = wearing(helper);
        player.setOnGround(false);
        helper.assertFalse(Leap.leap(player), "Leap");
        helper.assertFalse(Coffin.sleep(player), "Sleep");
        helper.assertFalse(Patience.cling(player), "Cling");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void platesGrowInPeaceAndEachTakesAThirdOffOneHit(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "patient_shell");
        Mob husk = mob(helper, EntityType.HUSK);
        helper.runAfterDelay(
                50, () -> helper.assertTrue(PatientShell.plates(player) == 0, "Too early"));
        helper.runAfterDelay(
                200,
                () -> {
                    helper.assertTrue(PatientShell.plates(player) == 3, "Not three plates");
                    near(helper, lost(player, player.damageSources().magic(), 9), 9, "No hit");
                    for (int left = 2; left >= 0; left--) {
                        near(helper, lost(player, hit(husk), 9), 6, "With a plate");
                        helper.assertTrue(PatientShell.plates(player) == left, "Plates left");
                    }
                    near(helper, lost(player, hit(husk), 9), 9, "Without one");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void aPlateTakesAWholeSwingOfSmallBlows(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "patient_shell");
        Mob husk = mob(helper, EntityType.HUSK);
        helper.runAfterDelay(
                200,
                () -> {
                    helper.assertTrue(PatientShell.plates(player) == 3, "Not three plates");
                    for (int blow = 1; blow <= 9; blow++) {
                        HitShare.during(
                                husk,
                                1.0 / 3,
                                () -> near(helper, lost(player, hit(husk), 9), 6, "Each blow"));
                        helper.assertTrue(
                                PatientShell.plates(player) == 3 - blow / 3,
                                "After " + blow + ": " + PatientShell.plates(player));
                    }
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void everyAttackBreaksThePlatesAlsoAMiss(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "patient_shell");
        helper.runAfterDelay(
                70,
                () -> {
                    // An arm that moves after using something is no attack.
                    player.connection.handleUseItem(
                            new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 1, 0, 0));
                    swing(player);
                    helper.assertTrue(PatientShell.plates(player) == 1, "Using is no attack");
                });
        helper.runAfterDelay(
                80,
                () -> {
                    swing(player);
                    helper.assertTrue(PatientShell.plates(player) == 0, "A miss");
                });
        helper.runAfterDelay(
                150,
                () -> {
                    helper.assertTrue(PatientShell.plates(player) == 1, "None grew again");
                    Arrow arrow =
                            new Arrow(
                                    helper.getLevel(),
                                    player,
                                    new ItemStack(Items.ARROW),
                                    new ItemStack(Items.BOW));
                    arrow.setDeltaMovement(0, 1, 0);
                    helper.getLevel().addFreshEntity(arrow);
                    helper.assertTrue(PatientShell.plates(player) == 0, "A shot");
                    arrow.discard();
                });
        helper.runAfterDelay(
                220,
                () -> {
                    helper.assertTrue(PatientShell.plates(player) == 1, "None grew a third time");
                    CombatSignals.SWING.invoker().onSwing(player, false);
                    helper.assertTrue(PatientShell.plates(player) == 0, "The engine's swing");
                    done(helper, player);
                });
    }

    private static void swing(ServerPlayer player) {
        player.connection.handleAnimate(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theGrudgeIsAgainstTheLastOneOnly(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "old_grudge");
        Mob husk = mob(helper, EntityType.HUSK);
        Mob other = mob(helper, EntityType.HUSK);
        near(helper, lost(player, hit(husk), 10), 10, "The first hit");
        near(helper, lost(player, hit(husk), 10), 7, "The same again");
        near(helper, lost(player, player.damageSources().magic(), 10), 10, "Nobody");
        near(helper, lost(player, hit(other), 10), 11.5, "Another");
        near(helper, lost(player, hit(other), 10), 7, "Now the last");
        helper.runAfterDelay(
                125,
                () -> {
                    near(helper, lost(player, hit(husk), 10), 10, "Forgotten after 6 s");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void theSleeperIsStiffAndHitsDoLess(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "coffin_sleep");
        Mob husk = mob(helper, EntityType.HUSK);
        helper.assertTrue(Coffin.sleep(player), "Doesn't sleep");
        helper.assertTrue(Held.is(player), "Not held");
        near(helper, lost(player, hit(husk), 10), 4, "Asleep");
        near(helper, lost(player, player.damageSources().magic(), 10), 10, "No hit");
        helper.assertTrue(strike(player, husk) == InteractionResult.FAIL, "Strikes");
        helper.assertTrue(
                UseItemCallback.EVENT
                                .invoker()
                                .interact(player, helper.getLevel(), InteractionHand.MAIN_HAND)
                                .getResult()
                        == InteractionResult.FAIL,
                "Uses an item");
        helper.runAfterDelay(
                45,
                () -> {
                    helper.assertFalse(Held.is(player), "Still held");
                    near(helper, lost(player, hit(husk), 10), 10, "Awake");
                    helper.assertTrue(strike(player, husk) == InteractionResult.PASS, "Can't");
                    helper.assertFalse(Coffin.sleep(player), "Without rest");
                });
        helper.runAfterDelay(
                285,
                () -> {
                    helper.assertTrue(Coffin.sleep(player), "Not after 12 s of rest");
                    done(helper, player);
                });
    }

    private static InteractionResult strike(ServerPlayer player, Mob target) {
        return AttackEntityCallback.EVENT
                .invoker()
                .interact(player, player.level(), InteractionHand.MAIN_HAND, target, null);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whateverGrabsTheSleeperWakesThem(GameTestHelper helper) {
        ServerPlayer grabbed = wearing(helper, "coffin_sleep");
        ServerPlayer possessed = wearing(helper, "coffin_sleep");
        Mob husk = mob(helper, EntityType.HUSK);
        Mob carrier = mob(helper, EntityType.PIG);
        Coffin.sleep(grabbed);
        Coffin.sleep(possessed);
        helper.assertTrue(grabbed.startRiding(carrier, true), "Not carried");
        HELD.add(possessed.getUUID());
        // At once, not only with the next tick.
        near(helper, lost(grabbed, hit(husk), 10), 10, "Carried");
        near(helper, lost(possessed, hit(husk), 10), 10, "Possessed");
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertFalse(Coffin.asleep(grabbed), "Asleep while carried");
                    helper.assertFalse(Coffin.asleep(possessed), "Asleep while possessed");
                    HELD.remove(possessed.getUUID());
                    grabbed.stopRiding();
                    leave(helper, possessed);
                    done(helper, grabbed);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theWallHoldsForThreeSecondsAndForgetsTheFall(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "spiders_patience");
        for (int y = 2; y < 6; y++) {
            helper.setBlock(new BlockPos(5, y, 4), Blocks.STONE);
        }
        player.setOnGround(false);
        player.setShiftKeyDown(true);
        player.setPos(helper.absoluteVec(new Vec3(4, 3, 4.5)));
        helper.assertFalse(Patience.cling(player), "Without a wall");
        player.setPos(helper.absoluteVec(new Vec3(4.7, 3, 4.5)));
        player.fallDistance = 20;
        helper.assertTrue(Patience.cling(player), "Not at the wall");
        near(helper, player.fallDistance, 0, "The fall");
        helper.runAfterDelay(
                50, () -> helper.assertTrue(Patience.clinging(player), "Lets go too early"));
        helper.runAfterDelay(
                70,
                () -> {
                    helper.assertFalse(Patience.clinging(player), "Clings on");
                    helper.assertFalse(Patience.cling(player), "Again without standing");
                    player.setOnGround(true);
                });
        helper.runAfterDelay(
                72,
                () -> {
                    player.setOnGround(false);
                    helper.assertTrue(Patience.cling(player), "Not after standing");
                    player.setShiftKeyDown(false);
                });
        helper.runAfterDelay(
                74,
                () -> {
                    helper.assertFalse(Patience.clinging(player), "Without sneaking");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shortHoldsCostASecondEach(GameTestHelper helper) {
        Cling cling = new Cling();
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(cling.start(60) && cling.hold(60), "Hold " + i);
            cling.end();
        }
        helper.assertFalse(cling.start(60), "A fourth");
        cling.land();
        helper.assertTrue(cling.start(60), "After standing");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void halfAShotIsHeldAndGivenBack(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "swallowed_arrow");
        Mob husk = mob(helper, EntityType.HUSK);
        Arrow arrow =
                new Arrow(
                        helper.getLevel(),
                        husk,
                        new ItemStack(Items.ARROW),
                        new ItemStack(Items.BOW));
        DamageSource shot = arrow.damageSources().indirectMagic(arrow, husk);
        near(helper, lost(player, hit(husk), 10), 10, "No shot");
        near(helper, lost(player, shot, 10), 5, "The first shot");
        near(helper, lost(player, shot, 10), 10, "The second");
        CombatSignals.HIT.invoker().onHit(player, husk, 1, false, 0);
        near(helper, husk.getHealth(), husk.getMaxHealth() - 5, "Given back");
        CombatSignals.HIT.invoker().onHit(player, husk, 1, false, 0);
        near(helper, husk.getHealth(), husk.getMaxHealth() - 5, "Given back twice");
        helper.runAfterDelay(165, () -> near(helper, lost(player, shot, 10), 5, "After 8 s"));
        // Held for 10 s.
        helper.runAfterDelay(
                290,
                () -> {
                    husk.setHealth(husk.getMaxHealth());
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void theThreadPullsAndAHitCutsIt(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "gallows_thread");
        Mob husk = mob(helper, EntityType.HUSK);
        husk.setPos(helper.absoluteVec(new Vec3(1, 2, 1)));
        ActiveGems.skill(player);
        helper.assertFalse(GallowsThread.pulls(player), "Without sneaking");
        player.setShiftKeyDown(true);
        player.setXRot(-90);
        // Above whatever closes the test in.
        player.setPos(helper.absoluteVec(AT.add(0, 60, 0)));
        ActiveGems.skill(player);
        helper.assertFalse(GallowsThread.pulls(player), "Into the sky");
        player.setPos(helper.absoluteVec(AT));
        player.setXRot(0);
        for (int y = 2; y < 5; y++) {
            helper.setBlock(new BlockPos(4, y, 7), Blocks.STONE);
        }
        ActiveGems.skill(player);
        helper.assertTrue(GallowsThread.pulls(player), "Doesn't pull");
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(player.getDeltaMovement().z > 0.4, "Doesn't move");
                    lost(player, hit(husk), 2);
                    helper.assertFalse(GallowsThread.pulls(player), "Not cut");
                    ActiveGems.skill(player);
                    helper.assertFalse(GallowsThread.pulls(player), "Without rest");
                });
        helper.runAfterDelay(
                205,
                () -> {
                    ActiveGems.skill(player);
                    helper.assertTrue(GallowsThread.pulls(player), "Not after 10 s of rest");
                });
        // The test moves nobody, so it is time that ends this one.
        helper.runAfterDelay(
                230,
                () -> {
                    helper.assertFalse(GallowsThread.pulls(player), "Pulls for ever");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aThirdOfAFriendsDamageGoesOverButNeverBelowHalf(GameTestHelper helper) {
        ServerPlayer owner = wearing(helper, "shared_vein");
        ServerPlayer friend = wearing(helper);
        Mob husk = mob(helper, EntityType.HUSK);
        near(helper, lost(friend, hit(husk), 9), 6, "The friend");
        near(helper, owner.getHealth(), 17, "The owner");
        helper.assertTrue(owner.getLastDamageSource().getEntity() == husk, "Another attacker");
        String message = owner.getCombatTracker().getDeathMessage().getString();
        helper.assertTrue(message.contains(husk.getName().getString()), message);
        helper.assertTrue(owner.invulnerableTime == 0, "Protected by it");
        owner.setHealth(11);
        near(helper, lost(friend, hit(husk), 9), 8, "With one to spare");
        near(helper, owner.getHealth(), 10, "Down to half");
        near(helper, lost(friend, hit(husk), 9), 9, "With none to spare");
        near(helper, owner.getHealth(), 10, "Not below half");
        owner.setHealth(20);
        // Far more than the owner has.
        near(helper, lost(friend, hit(husk), 60), 20, "A deadly hit");
        near(helper, owner.getHealth(), 10, "Not killed with them");
        leave(helper, friend);
        done(helper, owner);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoVeinsDontPassDamageBackAndForth(GameTestHelper helper) {
        ServerPlayer one = wearing(helper, "shared_vein");
        ServerPlayer two = wearing(helper, "shared_vein");
        Mob husk = mob(helper, EntityType.HUSK);
        near(helper, lost(one, hit(husk), 9), 6, "The one that was hit");
        near(helper, two.getHealth(), 17, "The other");
        two.setHealth(20);
        two.setPos(two.position().add(9, 0, 0));
        near(helper, lost(one, hit(husk), 9), 9, "Too far away");
        two.setPos(one.position());
        var server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        server.setPvpAllowed(true);
        double hurt = lost(one, two.damageSources().playerAttack(two), 3);
        server.setPvpAllowed(pvp);
        helper.assertTrue(hurt > 0, "The other can't hurt them");
        near(helper, lost(one, hit(husk), 9), 9, "After a quarrel");
        leave(helper, two);
        done(helper, one);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void thereAreEightGemsForEveryPieceAndEachHasAnItem(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (String name :
                List.of(
                        "dead_mans_leap",
                        "patient_shell",
                        "old_grudge",
                        "coffin_sleep",
                        "spiders_patience",
                        "swallowed_arrow",
                        "gallows_thread",
                        "shared_vein")) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("slop_armor", name);
            var gem = Gear.gem(registries, id);
            helper.assertTrue(gem.isPresent(), "No file for " + name);
            helper.assertTrue(
                    gem.get()
                            .slots()
                            .containsAll(
                                    List.of(
                                            GearSlot.HEAD,
                                            GearSlot.CHEST,
                                            GearSlot.LEGS,
                                            GearSlot.FEET)),
                    name + " doesn't fit every piece");
            ItemStack item = GemItem.of(id);
            helper.assertTrue(Gear.gemOf(item).filter(id::equals).isPresent(), "No item " + name);
            helper.assertTrue(
                    item.getHoverName().getString().length() > 3
                            && !item.getHoverName().getString().contains("slop_armor"),
                    "No name for " + name);
            gem.get()
                    .behavior()
                    .describe()
                    .forEach(line ->
                            helper.assertFalse(
                                    line.getString().contains("%s")
                                            || line.getString().contains("gem.slop_armor."),
                                    "Text: " + line.getString()));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachPlaceHasTheGemsOfItsKind(GameTestHelper helper) {
        var expected =
                java.util.Map.of(
                        "webs", 1, "tombs", 2, "bones", 2, "raiders", 2, "gallows", 2, "blood", 2,
                        "deep", 8);
        expected.forEach((name, kinds) -> {
            LootTable table =
                    helper.getLevel()
                            .getServer()
                            .reloadableRegistries()
                            .getLootTable(
                                    ResourceKey.create(
                                            Registries.LOOT_TABLE,
                                            ResourceLocation.fromNamespaceAndPath(
                                                    "slop_armor", "gems/" + name)));
            LootParams params =
                    new LootParams.Builder(helper.getLevel())
                            .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                            .create(LootContextParamSets.CHEST);
            Set<ResourceLocation> found = new HashSet<>();
            // The same seeds every time.
            for (long seed = 1; seed <= 2000; seed++) {
                table.getRandomItems(
                        // Those of small numbers all begin alike.
                        params,
                        seed * 0x9E3779B97F4A7C15L,
                        stack ->
                                Gear.gemOf(stack)
                                        .filter(gem -> gem.getNamespace().equals("slop_armor"))
                                        .ifPresent(found::add));
            }
            helper.assertTrue(found.size() == kinds, name + " has " + found);
        });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theServersLimitIsWhatOthersShow(GameTestHelper helper) {
        ServerPlayer player = wearing(helper, "old_grudge", "patient_shell");
        var settings = GearSettings.synced().orElseThrow();
        try {
            settings.receive(new GearSettings(1));
            long shown =
                    Gear.sockets(player.registryAccess(), Gear.worn(player)).getFirst().stream()
                            .filter(gem -> gem.asleep().isEmpty())
                            .count();
            helper.assertTrue(shown == 1, "Shown at work: " + shown);
            helper.assertTrue(
                    GemBehaviors.active(player).size() == 2, "What is shown changes what works");
        } finally {
            settings.receive(null);
        }
        done(helper, player);
    }
}
