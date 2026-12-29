package io.github.virtuouz.slop.vigils.test;

import io.github.virtuouz.slop.core.api.event.LastCamp;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Fires;
import io.github.virtuouz.slop.vigils.fire.Known;
import io.github.virtuouz.slop.vigils.fire.Stance;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;

/** Placing, changing, taking and losing fires. */
public final class FiresGameTest implements FabricGameTest {
    @GameTest(template = Stage.EMPTY, batch = "slop_vigils_dusk")
    public void cannotSetOutAtDusk(GameTestHelper helper) {
        try (Stage stage = new Stage(helper)) {
            ServerPlayer alice = stage.join(3.5, 5.5);
            Fire here = stage.place(alice, 3, 3);
            Fire there = stage.far(alice);
            // The event has started, but the blocks haven't refreshed yet.
            Staged.bloodMoon = true;
            stage.travel(alice, here, there);
            helper.assertTrue(!Journeys.isOn(alice), "Set out under the blood moon");
            stage.told(alice, "why.out_here");
        } finally {
            Staged.bloodMoon = false;
        }
        helper.succeed();
    }

    @GameTest(template = Stage.EMPTY)
    public void onlyTheOwnerTakesItAlong(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        ServerPlayer bob = stage.join(5.5, 5.5);
        ServerPlayer gone = stage.join(5.5, 5.5);
        Fire fire = stage.place(alice, 3, 3);
        helper.assertTrue(fire.open() && Known.knows(alice, fire.id()), "Not public or unknown");
        Known.teach(bob, fire);
        Known.teach(gone, fire);
        Visits.change(alice, fire.id(), "  Hollow\u00a7c Oak  ", false);
        fire = stage.at(helper.getLevel(), fire.at().pos());
        helper.assertTrue(
                !fire.name().contains("\u00a7") && fire.name().startsWith("Hollow"),
                "Named " + fire.name());
        helper.assertBlockProperty(new BlockPos(3, 2, 3), Vigil.STANCE, Stance.CLOSED);
        stage.leave(gone);

        BlockPos pos = fire.at().pos();
        bob.gameMode.destroyBlock(pos);
        stage.told(bob, "not_yours");
        helper.assertBlockPresent(Vigil.BLOCK, new BlockPos(3, 2, 3));

        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        alice.setItemInHand(InteractionHand.MAIN_HAND, pick);
        alice.gameMode.destroyBlock(pos);
        var drops =
                helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2));
        helper.assertTrue(
                drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
                "Dropped " + drops.size());
        ItemStack taken = drops.getFirst().getItem().copy();
        drops.getFirst().discard();
        helper.assertTrue(
                taken.is(Vigil.ITEM)
                        && taken.has(DataComponents.CUSTOM_NAME)
                        && taken.getOrDefault(Vigil.CLOSED, false),
                "Forgot its name or that it is private");
        stage.told(bob, "lost");
        helper.assertTrue(Fires.of(bob.server).get(fire.id()) == null, "Still in the list");
        helper.assertTrue(!Known.knows(alice, fire.id()), "The owner keeps a dead entry");

        Fire again = stage.place(alice, 5, 3, taken);
        helper.assertTrue(
                !again.id().equals(fire.id()) && again.name().equals(fire.name()) && !again.open(),
                "Not the same but new: " + again);
        ServerPlayer back = stage.join(gone.getGameProfile());
        stage.told(back, "lost");
        helper.assertTrue(Known.knows(back, fire.id()), "The entry is gone without a trace");
        Visits.forget(back, again.id(), fire.id());
        helper.assertTrue(!Known.knows(back, fire.id()), "Can't be struck");
        stage.close();
        helper.succeed();
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 200, batch = "slop_vigils_blood_moon")
    public void theBloodMoonPutsThemOut(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(3.5, 5.5);
        Fire here = stage.place(alice, 3, 3);
        Fire there = stage.far(alice);
        BlockPos pos = new BlockPos(3, 2, 3);
        stage.travel(alice, here, there);
        helper.runAfterDelay(20, () -> Staged.bloodMoon = true);
        helper.runAfterDelay(
                50,
                () -> {
                    helper.assertTrue(!Journeys.isOn(alice), "Travels through the blood moon");
                    stage.told(alice, "why.out_here");
                    helper.assertBlockProperty(pos, Vigil.STANCE, Stance.OUT);
                    helper.assertTrue(
                            helper.getBlockState(pos).getLightEmission() == 0, "Still gives light");
                    Staged.bloodMoon = false;
                });
        helper.runAfterDelay(
                120,
                () -> {
                    helper.assertBlockProperty(pos, Vigil.STANCE, Stance.OPEN);
                    helper.assertBlockProperty(pos, Vigil.MOVING, false);
                    stage.travel(alice, here, there);
                    helper.assertTrue(Journeys.isOn(alice), "Doesn't burn again");
                    stage.close();
                    helper.succeed();
                });
    }

    @GameTest(template = Stage.EMPTY)
    public void aHundredFiresAreNoTrouble(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        var end = alice.server.getLevel(Level.END);
        BlockPos corner = new BlockPos(3000, 100, 3000);
        var state = Vigil.BLOCK.defaultBlockState();
        for (int i = 0; i < 100; i++) {
            BlockPos pos = corner.offset(i % 10 * 2, 0, i / 10 * 2);
            end.setBlockAndUpdate(pos, state);
            Vigil.BLOCK.setPlacedBy(end, pos, state, alice, new ItemStack(Vigil.ITEM));
        }
        helper.assertTrue(Known.of(alice).size() == 100, "Knows " + Known.of(alice).size());
        Fire here = stage.place(alice, 3, 3);
        long before = System.nanoTime();
        for (int i = 0; i < 200; i++) {
            Visits.listFor(alice, here);
        }
        long each = (System.nanoTime() - before) / 200 / 1000;
        SlopVigils.LOGGER.info("The list of a hundred fires takes {} microseconds", each);
        helper.assertTrue(Visits.listFor(alice, here).others().size() == 100, "Not all listed");
        stage.close();
        helper.succeed();
    }

    /** The world of the tests knows no silver. */
    @GameTest(template = Stage.EMPTY)
    public void goldStandsInForSilver(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        helper.assertTrue(
                recipes.byKey(SlopVigils.id("campfire")).isEmpty()
                        && recipes.byKey(SlopVigils.id("campfire_from_gold")).isPresent(),
                "Not the recipe with gold alone");
        helper.succeed();
    }

    @GameTest(template = Stage.EMPTY)
    public void onlyPicturesOfTheOwnersLastFire(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        var player = stage.join(1.5, 1.5);
        var guest = stage.join(5.5, 5.5);
        helper.assertTrue(LastCamp.look(player).isEmpty(), "Invented a keeper");
        stage.place(player, 1, 3);
        var last = stage.place(player, 4, 3);
        Known.teach(guest, last);
        Visits.change(player, last.id(), "Still", false);
        var at = last.at().pos();
        var level = helper.getLevel();
        level.setBlockAndUpdate(at.south(), Blocks.CHEST.defaultBlockState());
        var bed = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.WEST);
        level.setBlock(at.north(), bed.setValue(BedBlock.PART, BedPart.HEAD), 2);
        level.setBlock(at.north().east(), bed, 2);
        var look = LastCamp.look(player).orElseThrow();
        helper.assertTrue(
                look.fire().is(Vigil.BLOCK)
                        && look.fire().getValue(Vigil.STANCE) == Stance.CLOSED
                        && look.fire().getValue(Vigil.FACING)
                                == level.getBlockState(at).getValue(Vigil.FACING)
                        && look.bed().equals(new BlockPos(0, 0, -1))
                        && look.foot() == Direction.EAST
                        && look.chest().equals(new BlockPos(0, 0, 1)),
                "Lost the stance or arrangement");
        helper.assertTrue(LastCamp.look(guest).isEmpty(), "Copied somebody else's vigil");
        stage.close();
        helper.succeed();
    }
}
