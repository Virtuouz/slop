package io.github.virtuouz.slop.graves.impl;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The merchant itself. What it sells isn't its business. */
public final class SorrowGameTest implements FabricGameTest {
    private static Sorrow come(Party party, Sorrow.Dealing dealing) {
        Sorrow sorrow = Sorrow.come(party.level, party.at(4, 2, 4), 0, dealing);
        party.helper.assertTrue(sorrow != null, "It didn't come");
        return sorrow;
    }

    private static Sorrow arrived(Party party, Sorrow.Dealing dealing) {
        Sorrow sorrow = come(party, dealing);
        until(party, sorrow, Clip.IDLE, 226);
        return sorrow;
    }

    private static void ticks(Sorrow sorrow, int count) {
        for (int i = 0; i < count; i++) {
            sorrow.tick();
        }
    }

    /** It has to do that after exactly so many ticks. */
    private static void until(Party party, Sorrow sorrow, Clip clip, int ticks) {
        Clip before = sorrow.clip();
        ticks(sorrow, ticks - 1);
        party.helper.assertTrue(sorrow.clip() == before, before + " was cut off");
        sorrow.tick();
        party.helper.assertTrue(sorrow.clip() == clip, sorrow.clip() + " instead of " + clip);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itCanBeDealtWithBeforeItHasFullyArrived(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 6);
            List<ServerPlayer> used = new ArrayList<>();
            Sorrow sorrow = come(party, (one, who) -> used.add(who));
            ticks(sorrow, 79);
            player.interactOn(sorrow, InteractionHand.MAIN_HAND);
            party.is(used.size(), 0, "Dealings before 4 seconds");
            sorrow.tick();
            player.interactOn(sorrow, InteractionHand.MAIN_HAND);
            party.is(used.size(), 1, "Dealings after 4 seconds");
            sorrow.begin(player);
            helper.assertTrue(sorrow.clip() == Clip.ARRIVE, "The rest of it doesn't arrive");
            until(party, sorrow, Clip.KNEEL, 226 - 80);
            sorrow.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itKneelsUntilTheLastCustomerIsDone(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer one = party.join(4, 6);
            ServerPlayer other = party.join(5, 6);
            Sorrow sorrow = arrived(party, (it, who) -> true);
            sorrow.begin(one);
            sorrow.begin(other);
            sorrow.tick();
            until(party, sorrow, Clip.KNEEL_IDLE, 61);
            sorrow.traded();
            sorrow.tick();
            until(party, sorrow, Clip.KNEEL_IDLE, 53);
            sorrow.end(one);
            ticks(sorrow, 50);
            helper.assertTrue(sorrow.clip() == Clip.KNEEL_IDLE, "It rose before the other one");
            // The other one simply goes away.
            other.setPos(party.at(4, 2, 20));
            ticks(sorrow, 21);
            helper.assertTrue(sorrow.clip() == Clip.RISE, "It kneels for nobody");
            until(party, sorrow, Clip.IDLE, 57 - 1);
            sorrow.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itLeavesTheWorldInItsOwnTime(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 6);
            Sorrow sorrow = arrived(party, (it, who) -> true);
            sorrow.begin(player);
            ticks(sorrow, 100);
            sorrow.leave();
            helper.assertTrue(!sorrow.isOpen(), "Somebody can still deal with it");
            sorrow.begin(player);
            sorrow.tick();
            helper.assertTrue(sorrow.clip() == Clip.RISE, "It doesn't rise");
            until(party, sorrow, Clip.LEAVE, 57);
            ticks(sorrow, 240);
            helper.assertTrue(!sorrow.isRemoved(), "It was gone before it had left");
            sorrow.tick();
            helper.assertTrue(sorrow.isRemoved(), "It never left");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingHarmsOrMovesIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 6);
            Sorrow sorrow = arrived(party, (it, who) -> true);
            Vec3 at = sorrow.position();
            float health = sorrow.getHealth();
            player.getInventory().setItem(0, new ItemStack(Items.NETHERITE_SWORD));
            player.attack(sorrow);
            helper.assertTrue(sorrow.clip() == Clip.HURT, "It doesn't feel the blow");
            sorrow.tick();
            player.attack(sorrow);
            until(party, sorrow, Clip.IDLE, 92);
            party.level.explode(
                    null,
                    at.x,
                    at.y + 1,
                    at.z + 2,
                    4,
                    net.minecraft.world.level.Level.ExplosionInteraction.NONE);
            sorrow.push(1, 1, 1);
            sorrow.hurt(sorrow.damageSources().genericKill(), Float.MAX_VALUE);
            ticks(sorrow, 40);
            helper.assertTrue(sorrow.getHealth() == health, "It was hurt");
            helper.assertTrue(sorrow.position().distanceTo(at) < 0.01, "It was moved");
            helper.assertTrue(!sorrow.shouldBeSaved(), "It would be saved");
            sorrow.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void itIsNoHorseToAnybody(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 6);
            Sorrow sorrow = arrived(party, (it, who) -> false);
            player.interactOn(sorrow, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getVehicle() == null, "Somebody sits in the empty saddle");
            helper.assertTrue(sorrow.clip() == Clip.SMELL, "It doesn't smell the hand");
            for (var item : List.of(Items.GOLDEN_APPLE, Items.LEAD, Items.NAME_TAG, Items.SADDLE)) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                player.interactOn(sorrow, InteractionHand.MAIN_HAND);
                party.is(Party.on(player, item), 1, item + " left");
            }
            helper.assertTrue(sorrow.getLeashHolder() == null, "It is on a lead");
            helper.assertTrue(!player.startRiding(sorrow), "It can be ridden");
            sorrow.discard();
        }
        helper.succeed();
    }

    /** Or the whole horse would show for a moment before it arrives. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void gamesHearOfItBeforeTheySeeIt(GameTestHelper helper) {
        Party party = new Party(helper);
        ServerPlayer player = party.watcher(4, 6);
        Sorrow sorrow = come(party, (it, who) -> true);
        helper.runAfterDelay(
                5,
                () -> {
                    List<String> order = party.order(player, sorrow);
                    helper.assertTrue(
                            order.size() >= 2
                                    && order.get(0).equals("merchant")
                                    && order.get(1).equals("horse"),
                            "The game was told " + order);
                    sorrow.leave();
                    for (int i = 0; i < 230 && sorrow.clip() != Clip.LEAVE; i++) {
                        sorrow.tick();
                    }
                    List<CustomPacketPayload> told = party.told(player);
                    helper.assertTrue(
                            told.contains(new Messages.Merchant(sorrow.getId(), Clip.LEAVE, 0)),
                            "It left, and the game was told " + told);
                    sorrow.discard();
                    party.close();
                    helper.succeed();
                });
    }
}
