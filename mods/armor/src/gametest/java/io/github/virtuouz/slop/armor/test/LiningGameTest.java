package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.near;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.shell.Families;
import io.github.virtuouz.slop.armor.impl.shell.Lining;
import io.github.virtuouz.slop.armor.impl.shell.Linings;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import java.util.Optional;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Each lining does what its text says. */
public final class LiningGameTest implements FabricGameTest {
    /** A player with this lining in the first pieces, whatever their shells. */
    private static ServerPlayer lined(GameTestHelper helper, String lining, int pieces) {
        return lined(helper, SlopArmor.id(lining), pieces);
    }

    private static ServerPlayer lined(GameTestHelper helper, ResourceLocation id, int pieces) {
        ServerPlayer player = ShellGameTest.player(helper);
        for (int i = 0; i < pieces; i++) {
            ShellArmor piece = Shells.PIECES.get(i);
            player.setItemSlot(
                    piece.getEquipmentSlot(),
                    Shells.create(
                            piece, SlopArmor.id(i % 2 == 0 ? "bone" : "rift"), Optional.of(id), 1));
        }
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSecondPieceCountsHalf(GameTestHelper helper) {
        for (int pieces = 0; pieces <= 4; pieces++) {
            ServerPlayer player = lined(helper, "marrow_fat", pieces);
            near(
                    helper,
                    Linings.amount(player, Lining.Does.STORE_FOOD),
                    new double[] {0, 10, 15, 17.5, 18.75}[pieces],
                    pieces + " pieces");
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void marrowFatKeepsWhatIsTooMuch(GameTestHelper helper) {
        ServerPlayer player = lined(helper, "marrow_fat", 1);
        helper.assertTrue(player.canEat(false), "Can't eat when full");
        ItemStack steak = new ItemStack(Items.COOKED_BEEF, 3);
        player.getFoodData().setFoodLevel(18);
        steak = player.eat(player.level(), steak);
        near(helper, Linings.stored(player), 6, "Kept of a steak");
        player.eat(player.level(), steak);
        near(helper, Linings.stored(player), 10, "The most it keeps");
        player.getFoodData().setFoodLevel(10);
        for (int i = 0; i < 20 * 20; i++) {
            player.tickCount++;
            Families.tick(player);
        }
        near(helper, player.getFoodData().getFoodLevel(), 20, "Hunger after a while");
        near(helper, Linings.stored(player), 0, "What is left");
        ShellGameTest.done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void quiverHidePicksArrowsOutOnce(GameTestHelper helper) {
        ServerPlayer player = lined(helper, SlopArmor.id("quiver_hide"), 1);
        near(helper, Linings.amount(player, Lining.Does.SPARE_ARROWS), 0.5, "One piece");
        ServerPlayer all =
                lined(
                        helper,
                        ResourceLocation.fromNamespaceAndPath("slop_armor_test", "all_arrows"),
                        1);
        Arrow arrow =
                new Arrow(
                        helper.getLevel(),
                        all,
                        new ItemStack(Items.ARROW),
                        new ItemStack(Items.BOW));
        arrow.pickup = Arrow.Pickup.ALLOWED;
        arrow.setPos(helper.absoluteVec(new Vec3(6, 2.5, 6)));
        arrow.setDeltaMovement(0, -2, 0);
        helper.getLevel().addFreshEntity(arrow);
        helper.succeedWhen(() -> {
            helper.assertTrue(arrow.isRemoved(), "Still there");
            helper.assertTrue(all.getInventory().countItem(Items.ARROW) == 1, "Not in the quiver");
            helper.getLevel().getServer().getPlayerList().remove(all);
            helper.getLevel().getServer().getPlayerList().remove(player);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void winterPeltFreesTheFeet(GameTestHelper helper) {
        ServerPlayer player = lined(helper, "winter_pelt", 1);
        near(helper, Linings.freed(player, 0.4), 0.76, "On soul sand");
        near(helper, Linings.freed(player, 1.2), 1.2, "Where it is fast");
        ServerPlayer bare = lined(helper, "winter_pelt", 0);
        near(helper, Linings.freed(bare, 0.4), 0.4, "Without it");
        helper.getLevel().getServer().getPlayerList().remove(bare);
        ShellGameTest.done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void burialClothKeepsItsPieceAndBurns(GameTestHelper helper) {
        ServerPlayer player = lined(helper, "burial_cloth", 1);
        ShellArmor legs = Shells.LEGGINGS;
        player.setItemSlot(
                legs.getEquipmentSlot(),
                Shells.create(legs, SlopArmor.id("rift_set"), Optional.empty(), 1));
        player.getInventory().add(new ItemStack(Items.DIRT));
        player.getInventory().dropAll();
        ItemStack kept = player.getItemBySlot(Shells.HELMET.getEquipmentSlot());
        helper.assertTrue(kept.is(Shells.HELMET), "The helmet was dropped");
        helper.assertTrue(
                player.getItemBySlot(legs.getEquipmentSlot()).isEmpty()
                        && player.getInventory().countItem(Items.DIRT) == 0,
                "The rest wasn't dropped");
        ServerPlayer risen = ShellGameTest.player(helper);
        ServerPlayerEvents.COPY_FROM.invoker().copyFromPlayer(player, risen, false);
        ItemStack back = risen.getItemBySlot(Shells.HELMET.getEquipmentSlot());
        helper.assertTrue(back.is(Shells.HELMET), "Not on the risen player");
        helper.assertTrue(ShellArmor.fit(back).lining().isEmpty(), "The lining didn't burn up");
        helper.assertTrue(
                player.getItemBySlot(Shells.HELMET.getEquipmentSlot()).isEmpty(), "There are two");
        helper.getLevel().getServer().getPlayerList().remove(risen);
        ShellGameTest.done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pearlSilkMakesPearlsHarmless(GameTestHelper helper) {
        for (boolean lined : new boolean[] {true, false}) {
            ServerPlayer player =
                    lined(
                            helper,
                            ResourceLocation.fromNamespaceAndPath("slop_armor_test", "all_pearls"),
                            lined ? 1 : 0);
            player.setHealth(20);
            player.invulnerableTime = 0;
            ThrownEnderpearl pearl = new ThrownEnderpearl(helper.getLevel(), player);
            pearl.setPos(helper.absoluteVec(new Vec3(6, 3, 6)));
            pearl.setDeltaMovement(0, -3, 0);
            helper.getLevel().addFreshEntity(pearl);
            pearl.tick();
            pearl.tick();
            helper.assertTrue(pearl.isRemoved(), "The pearl still flies");
            helper.assertTrue((player.getHealth() == 20) == lined, "Health " + player.getHealth());
            helper.assertTrue(
                    player.getInventory().countItem(Items.ENDER_PEARL) == (lined ? 1 : 0),
                    "Pearls in the inventory");
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sleeplessClothKeepsPhantomsAway(GameTestHelper helper) {
        ServerPlayer player = lined(helper, "sleepless_cloth", 1);
        var rest = Stats.CUSTOM.get(Stats.TIME_SINCE_REST);
        player.getStats().setValue(player, rest, 100_000);
        for (int i = 0; i < 20; i++) {
            player.tickCount++;
            Families.tick(player);
        }
        helper.assertTrue(player.getStats().getValue(rest) < 20, "Phantoms would come");
        ShellGameTest.done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hangingThreadHoldsForItsTimeOnce(GameTestHelper helper) {
        ServerPlayer player = lined(helper, "hanging_thread", 1);
        player.setOnGround(false);
        player.setPos(helper.absoluteVec(new Vec3(4, 6, 4)));
        player.setShiftKeyDown(true);
        for (int i = 0; i < 30; i++) {
            player.setDeltaMovement(0, -0.5, 0);
            Linings.move(player);
            near(helper, player.getDeltaMovement().y, 0, "Tick " + i);
        }
        player.setDeltaMovement(0, -0.5, 0);
        Linings.move(player);
        near(helper, player.getDeltaMovement().y, -0.5, "After its time");
        player.setOnGround(true);
        Linings.move(player);
        player.setOnGround(false);
        Linings.move(player);
        near(helper, player.getDeltaMovement().y, 0, "After landing");
        player.setShiftKeyDown(false);
        ShellGameTest.done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anchorClothBrakesAGlide(GameTestHelper helper) {
        ServerPlayer player = lined(helper, "anchor_cloth", 1);
        player.setOnGround(false);
        player.setPos(helper.absoluteVec(new Vec3(4, 6, 4)));
        player.startFallFlying();
        player.setShiftKeyDown(true);
        player.setDeltaMovement(1.5, -1, 0);
        for (int i = 0; i < 20; i++) {
            Linings.move(player);
        }
        helper.assertTrue(player.getDeltaMovement().x < 0.05, "Still fast");
        player.setHealth(20);
        player.invulnerableTime = 0;
        helper.assertFalse(
                player.hurt(player.damageSources().flyIntoWall(), 5), "A wall still hurts");
        player.stopFallFlying();
        player.setShiftKeyDown(false);
        ShellGameTest.done(helper, player);
    }
}
