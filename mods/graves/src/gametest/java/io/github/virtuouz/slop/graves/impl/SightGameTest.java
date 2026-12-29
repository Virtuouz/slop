package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.api.GraveEvents;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/** What players' games are told of graves, to draw them. */
public final class SightGameTest implements FabricGameTest {
    private static final Set<UUID> SAVED = new HashSet<>();

    static {
        GraveEvents.TIME_UP.register((server, grave) -> SAVED.contains(grave.owner()));
    }

    private static ServerPlayer dead(Party party) {
        ServerPlayer player = party.join(4, 4);
        player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 40));
        Party.die(player);
        return party.respawn(player);
    }

    private static Messages.Standing standing(Party party, ServerPlayer watcher, String what) {
        List<CustomPacketPayload> told = party.told(watcher);
        party.helper.assertTrue(
                told.size() == 1 && told.getFirst() instanceof Messages.Standing,
                what + ": " + told);
        return (Messages.Standing) told.getFirst();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTimeLeftIsToldOnceAndWhenItChanges(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ServerPlayer watcher = party.watcher(5, 5);
            GraveRecord grave = party.grave(player);
            Clocks clocks = party.store().clocks();
            clocks.set(grave.id(), 9000);
            GraveKeeper.look(party.store(), party.level, grave.id());
            Bodies.Place place =
                    party.level
                            .getEntitiesOfClass(
                                    Bodies.Place.class, AABB.ofSize(grave.pos(), 3, 3, 3))
                            .getFirst();
            place.startSeenByPlayer(watcher);
            Messages.Standing told = standing(party, watcher, "On seeing it");
            helper.assertTrue(
                    told.equals(
                            new Messages.Standing(
                                    place.getId(), grave.id(), 9000, grave.whole(), true, false)),
                    "Told " + told);

            clocks.set(grave.id(), 8980);
            GraveKeeper.look(party.store(), party.level, grave.id());
            party.is(party.told(watcher).size(), 0, "Messages a second later");
            clocks.set(grave.id(), 8400);
            GraveKeeper.look(party.store(), party.level, grave.id());
            party.is(standing(party, watcher, "Half a minute later").left(), 8400, "Ticks left");

            Party.with(
                    new GravesConfig(true, 30, true, 1, MerchantRules.DEFAULT),
                    () -> {
                        GraveKeeper.look(party.store(), party.level, grave.id());
                        helper.assertTrue(
                                standing(party, watcher, "Open to all").opens(), "It stays shut");
                    });
            GraveKeeper.look(party.store(), party.level, grave.id());
            helper.assertFalse(standing(party, watcher, "Closed").opens(), "It stays open");

            party.leave(player);
            GraveKeeper.look(party.store(), party.level, grave.id());
            helper.assertFalse(
                    standing(party, watcher, "Without the owner").running(), "It still runs");

            place.stopSeenByPlayer(watcher);
            clocks.set(grave.id(), 1);
            GraveKeeper.look(party.store(), party.level, grave.id());
            party.is(party.told(watcher).size(), 0, "Messages out of sight");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoeverDrawsTheFlameGetsNoParticles(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            GraveRecord grave = party.grave(dead(party));
            ServerPlayer without = party.join(5, 5);
            ServerPlayer with = party.watcher(5, 5);
            party.particles(without);
            Look.burn(party.level, grave.pos(), 1, 0);
            Look.pop(party.level, grave.pos());
            helper.assertTrue(party.particles(without) >= 3, "None without the mod");
            party.is(party.particles(with), 0, "Particles with the mod");
        }
        helper.succeed();
    }

    /** Nothing is written yet, so the grave comes back as it was and pops again. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aCrashWhileTheFlameFallsLosesNothing(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            player.setPos(party.at(4, 2, 4));
            GraveRecord grave = party.grave(player);
            party.store().put(grave.with(State.DUE));
            GraveKeeper.look(party.store(), party.level, grave.id());
            helper.assertTrue(party.store().falling().containsKey(grave.id()), "It doesn't fall");
            GraveStore.forget();
            party.is(Party.in(party.grave(player), Items.DIAMOND), 40, "Diamonds in the grave");
            GraveKeeper.look(party.store(), party.level, grave.id());
            Popping.falls(party.store(), party.level, party.grave(player), Integer.MAX_VALUE);
            party.is(party.count(player, Items.DIAMOND), 40, "Diamonds");
            party.is(party.lying(Items.DIAMOND), 40, "Diamonds on the ground");
        }
        helper.succeed();
    }

    private static void ends(GameTestHelper helper, boolean saved) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = dead(party);
            ServerPlayer watcher = party.watcher(5, 5);
            ServerPlayer far = party.watcher(5, 5);
            far.setPos(party.at(5, 100, 5));
            GraveRecord grave = party.grave(player);
            if (saved) {
                SAVED.add(player.getUUID());
                Popping.timeUp(party.store(), grave);
                helper.assertTrue(party.grave(player).state() == State.SAVED, "Not saved");
            } else {
                party.store().put(grave.with(State.DUE));
                GraveKeeper.look(party.store(), party.level, grave.id());
                party.is(party.graves(player).size(), 1, "Graves while the flame falls");
            }
            var should =
                    new Messages.Ended(
                            grave.id(), grave.pos().x, grave.pos().y, grave.pos().z, saved);
            List<CustomPacketPayload> told = party.told(watcher);
            helper.assertTrue(told.equals(List.of(should)), "Told " + told);
            party.is(party.told(far).size(), 0, "Messages far away");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void poppingIsSentWithItsPlace(GameTestHelper helper) {
        ends(helper, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void beingSavedIsSentWithItsPlace(GameTestHelper helper) {
        ends(helper, true);
    }
}
