package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.choice.ChoiceEntry;
import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import io.github.virtuouz.slop.core.api.choice.Choices;
import io.github.virtuouz.slop.core.impl.choice.ChoicePrediction;
import io.github.virtuouz.slop.core.impl.choice.ChoiceRequest;
import io.github.virtuouz.slop.core.impl.choice.ChoiceServer;
import io.github.virtuouz.slop.core.impl.choice.ChoiceUpdate;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** A player has three stones, of which the first two are awake. */
public final class ChoiceGameTest implements FabricGameTest, ModInitializer, Choices.Provider {
    private static final ResourceLocation STONES = TestGear.id("stones");
    private static final ChoiceEntry A =
            new ChoiceEntry(TestGear.id("a"), new ItemStack(Items.DIAMOND), 17, 0, 0);
    private static final ChoiceEntry B =
            new ChoiceEntry(TestGear.id("b"), new ItemStack(Items.EMERALD), -1, 400, 200);
    private static final ChoiceEntry C =
            new ChoiceEntry(TestGear.id("c"), new ItemStack(Items.QUARTZ), 1, 0, 0);
    private static final ChoiceRow START = new ChoiceRow(List.of(A, B, C), 2, Optional.empty());
    private static final Map<ServerPlayer, ChoiceRow> ROWS = new WeakHashMap<>();

    @Override
    public void onInitialize() {
        Choices.register(STONES, this);
    }

    @Override
    public Optional<ChoiceRow> row(ServerPlayer player) {
        return Optional.ofNullable(ROWS.get(player));
    }

    @Override
    public void save(ServerPlayer player, ChoiceRow row) {
        ROWS.put(player, row);
    }

    private static ChoiceRequest choose(ChoiceEntry entry) {
        return new ChoiceRequest(1, STONES, entry.id(), Optional.empty());
    }

    private static ChoiceRequest swap(ChoiceEntry left, ChoiceEntry right) {
        return new ChoiceRequest(2, STONES, left.id(), Optional.of(right.id()));
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyWhatIsAwakeNowForThisPlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        ROWS.put(player, START);
        ROWS.put(other, START);
        try {
            ChoiceServer.receive(player, choose(C));
            ChoiceServer.receive(
                    player, new ChoiceRequest(1, STONES, TestGear.id("gone"), Optional.empty()));
            ChoiceServer.receive(
                    player, new ChoiceRequest(1, TestGear.id("other"), B.id(), Optional.empty()));
            ChoiceServer.receive(player, swap(A, C));
            ChoiceServer.receive(player, swap(B, A));
            helper.assertTrue(ROWS.get(player) == START, "A forged request reached save");
            ChoiceServer.receive(player, choose(B));
            helper.assertTrue(
                    ROWS.get(player).selected().equals(Optional.of(B.id())),
                    "Can't select a resting stone");
            helper.assertTrue(ROWS.get(other) == START, "Changed another player's row");
            ChoiceServer.receive(player, swap(B, C));
            ChoiceRow moved = ROWS.get(player);
            helper.assertTrue(
                    moved.entries().equals(List.of(A, C, B))
                            && moved.selected().equals(Optional.of(A.id())),
                    "Old selection fell asleep");
            ChoiceServer.receive(player, choose(B));
            ChoiceServer.receive(player, swap(B, C));
            helper.assertTrue(ROWS.get(player) == moved, "Accepted stale messages");
            ROWS.remove(player);
            ChoiceServer.receive(player, choose(C));
            helper.assertFalse(ROWS.containsKey(player), "Brought back a missing row");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
            helper.getLevel().getServer().getPlayerList().remove(other);
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void theFightLocksOnlyTheOrder(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ROWS.put(player, START);
        try {
            var mob = helper.spawn(EntityType.ZOMBIE, 1, 1, 1);
            helper.assertFalse(Choices.locked(player), "Locked at rest");
            mob.hurt(player.damageSources().playerAttack(player), 1);
            helper.assertTrue(Choices.locked(player), "Free after attacking");
            ChoiceServer.receive(player, swap(B, C));
            helper.assertTrue(ROWS.get(player) == START, "Reordered during a fight");
            ChoiceServer.receive(player, choose(B));
            helper.assertTrue(
                    ROWS.get(player).selected().equals(Optional.of(B.id())),
                    "Selection locked too");
            player.tickCount += CombatTracker.RESET_COMBAT_STATUS_TIME + 1;
            helper.assertFalse(Choices.locked(player), "Locked after the fight");
            player.getCombatTracker().recordDamage(player.damageSources().mobAttack(mob), 1);
            ChoiceServer.receive(player, swap(B, C));
            helper.assertTrue(
                    ROWS.get(player).entries().equals(START.entries()),
                    "Reordered after getting hit");
            player.tickCount += CombatTracker.RESET_COMBAT_STATUS_TIME + 1;
            player.getCombatTracker().recheckStatus();
            ChoiceServer.receive(player, swap(B, C));
            helper.assertTrue(ROWS.get(player).awake(C.id()), "Still locked after combat");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void deathEndsTheFight(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.tickCount = 5000;
        var mob = helper.spawn(EntityType.ZOMBIE, 1, 1, 1);
        mob.hurt(player.damageSources().playerAttack(player), 1);
        helper.assertTrue(Choices.locked(player), "No fight");
        var players = helper.getLevel().getServer().getPlayerList();
        ServerPlayer again = players.respawn(player, false, Entity.RemovalReason.KILLED);
        try {
            helper.assertFalse(Choices.locked(again), "Still in the fight of the last life");
        } finally {
            players.remove(again);
        }
        helper.succeed();
    }

    private static ChoiceUpdate update(int number, ChoiceRow row) {
        return new ChoiceUpdate(number, Optional.of(new ChoiceUpdate.View(STONES, row, false)));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rapidPressesAndCorrection(GameTestHelper helper) {
        var game = new ChoicePrediction();
        var buf =
                new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            ChoiceUpdate.CODEC.encode(buf, update(0, START));
            game.receive(ChoiceUpdate.CODEC.decode(buf));
            helper.assertTrue(game.view().orElseThrow().row().equals(START), "Lost part of a row");
            ChoiceRequest first = game.step(-1).orElseThrow();
            helper.assertTrue(first.entry().equals(B.id()), "Didn't wrap back");
            ChoiceRequest.CODEC.encode(buf, first);
            helper.assertTrue(ChoiceRequest.CODEC.decode(buf).equals(first), "Request changed");
            ChoiceRequest second = game.step(1).orElseThrow();
            helper.assertTrue(second.entry().equals(A.id()), "Didn't wrap forward at the limit");
            game.receive(update(first.number(), START.choose(B.id())));
            helper.assertTrue(
                    game.view().orElseThrow().row().equals(START), "Old reply undid second press");
            game.receive(update(second.number(), START.choose(B.id())));
            helper.assertTrue(
                    game.view().orElseThrow().row().equals(START.choose(B.id())),
                    "Server correction ignored");
            game.step(1);
            game.receive(update(0, new ChoiceRow(List.of(B, C), 1, Optional.empty())));
            helper.assertTrue(
                    game.view().orElseThrow().row().selected().equals(Optional.of(B.id())),
                    "Predicted a missing entry");
            helper.assertTrue(game.step(1).isEmpty(), "Cycled a single active entry");
            game.receive(new ChoiceUpdate(0, Optional.empty()));
            helper.assertTrue(
                    game.view().isEmpty() && game.step(-1).isEmpty(), "Kept a missing row");
            var asleep = new ChoiceRow(START.entries(), 0, START.selected());
            helper.assertTrue(
                    asleep.step(1).selected().isEmpty(), "Selected with no active places");
        } finally {
            buf.release();
        }
        helper.succeed();
    }
}
