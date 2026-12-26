package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;

/** Somebody who is down, as another mod says it. */
public final class DownedGameTest implements FabricGameTest {
    private static final Set<UUID> DOWN = Collections.synchronizedSet(new HashSet<>());

    static {
        Downed.when(player -> DOWN.contains(player.getUUID()));
        Downed.neverInsteadOf((player, source) ->
                DOWN.contains(player.getUUID()) && source.is(DamageTypes.CACTUS));
    }

    // The mock server player is who is asked about.
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoeverIsDownIsHeldAndComesLast(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerPlayer other = helper.makeMockServerPlayerInLevel();
        List<ServerPlayer> both = List.of(player, other);
        helper.assertFalse(Downed.is(player) || Downed.is(null) || Held.is(player), "Too early");
        helper.assertTrue(Downed.standingFirst(both).equals(both), "Somebody is missing");
        DOWN.add(player.getUUID());
        helper.assertTrue(Downed.is(player) && Held.is(player), "Not down, or not held");
        helper.assertFalse(Downed.is(other) || Held.is(other), "The other one too");
        helper.assertTrue(Downed.standingFirst(both).equals(List.of(other)), "Not left out");
        helper.assertTrue(
                Downed.isDeadly(player, player.damageSources().cactus())
                        && !Downed.isDeadly(player, player.damageSources().generic())
                        && !Downed.isDeadly(other, other.damageSources().cactus()),
                "Deadly for the wrong one");
        DOWN.add(other.getUUID());
        helper.assertTrue(Downed.standingFirst(both).equals(both), "All down, so nobody is left");
        DOWN.remove(player.getUUID());
        DOWN.remove(other.getUUID());
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.getLevel().getServer().getPlayerList().remove(other);
        helper.succeed();
    }
}
