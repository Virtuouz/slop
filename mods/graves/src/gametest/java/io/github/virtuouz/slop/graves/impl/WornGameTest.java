package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.api.Graves.Given;
import io.github.virtuouz.slop.graves.test.Hook;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What was worn in a place of another mod. */
public final class WornGameTest implements FabricGameTest {
    /** With the same item in the inventory, which must not be mistaken for it. */
    private static ServerPlayer wearing(Party party, Item item) {
        ServerPlayer player = party.join(4, 4);
        player.getInventory().setItem(6, new ItemStack(item));
        Hook.PLACE.put(player, new ItemStack(item));
        Moves.save(player);
        return player;
    }

    private static void is(Party party, ServerPlayer player, Item item, int worn, int inventory) {
        party.is(Hook.PLACE.get(player).is(item) ? 1 : 0, worn, "Worn");
        party.is(Party.on(player, item), inventory, "In the inventory");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void backWhereItWas(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = wearing(party, Items.SHEARS);
            Party.die(player);
            player = party.respawn(player);
            is(party, player, Items.SHEARS, 0, 0);
            GraveStore.forget();
            Graves.give(player, party.grave(player).id());
            is(party, player, Items.SHEARS, 1, 1);
            helper.assertTrue(player.getInventory().getItem(6).is(Items.SHEARS), "Another slot");
        }
        helper.succeed();
    }

    /** Taken, or not wanted there: it goes where there is room. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void elseIntoTheInventory(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = wearing(party, Items.SHEARS);
            Party.die(player);
            player = party.respawn(player);
            Hook.PLACE.put(player, new ItemStack(Items.BRUSH));
            Graves.give(player, party.grave(player).id());
            is(party, player, Items.SHEARS, 0, 2);
            is(party, player, Items.BRUSH, 1, 0);

            ServerPlayer other = wearing(party, Items.STICK);
            Party.die(other);
            other = party.respawn(other);
            Graves.give(other, party.grave(other).id());
            is(party, other, Items.STICK, 0, 2);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void intoItsPlaceWithAFullInventory(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = wearing(party, Items.SHEARS);
            Party.die(player);
            player = party.respawn(player);
            for (int i = 0; i < 36; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
            GraveRecord grave = party.grave(player);
            helper.assertTrue(Graves.give(player, grave.id()) == Given.PART, "Not a part");
            is(party, player, Items.SHEARS, 1, 0);
            helper.assertTrue(Graves.give(player, grave.id()) == Given.NOTHING, "Given twice");
            player.getInventory().clearContent();
            helper.assertTrue(Graves.give(player, grave.id()) == Given.ALL, "Not the rest");
            is(party, player, Items.SHEARS, 1, 1);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPlaceThatFailsCostsNothing(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = wearing(party, Items.SHEARS);
            Party.die(player);
            player = party.respawn(player);
            player.setPos(party.at(4, 2, 4));
            Hook.broken = true;
            try {
                Graves.give(player, party.grave(player).id());
            } finally {
                Hook.broken = false;
            }
            is(party, player, Items.SHEARS, 0, 1);
            party.is(party.lying(Items.SHEARS), 1, "On the ground");
        }
        helper.succeed();
    }

    /** The server dies at each step of a death and of taking. */
    private static void crash(GameTestHelper helper, Step step, boolean death, boolean happened) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = wearing(party, Items.SHEARS);
            if (death) {
                ServerPlayer dying = player;
                player = party.crash(step, player, () -> Party.die(dying));
            } else {
                Party.die(player);
                ServerPlayer taking = party.respawn(player);
                Moves.save(taking);
                GraveRecord grave = party.grave(taking);
                player = party.crash(step, taking, () -> Graves.give(taking, grave.id()));
            }
            boolean onPlayer = death != happened;
            int there = onPlayer ? 1 : 0;
            is(party, player, Items.SHEARS, there, there);
            party.is(party.graves(player).size(), 1 - there, "Graves");
            if (!onPlayer) {
                player = death ? party.respawn(player) : player;
                Graves.give(player, party.grave(player).id());
                is(party, player, Items.SHEARS, 1, 1);
            }
            party.is(party.lying(Items.SHEARS), 0, "On the ground");
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCrashAtAnyStep(GameTestHelper helper) {
        crash(helper, Step.DEATH_WRITTEN, true, false);
        crash(helper, Step.DEATH_ON_PLAYER, true, false);
        crash(helper, Step.DEATH_DONE, true, true);
        crash(helper, Step.TAKE_WRITTEN, false, false);
        crash(helper, Step.TAKE_ON_PLAYER, false, false);
        crash(helper, Step.TAKE_PLAYER_SAVED, false, true);
        crash(helper, Step.TAKE_DONE, false, true);
        helper.succeed();
    }
}
