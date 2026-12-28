package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.core.impl.trait.Traits;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** The metals without the combat engine, by the game's own attacks. */
@SuppressWarnings("removal")
public final class TraitAloneGameTest implements FabricGameTest {
    private static ServerPlayer player(GameTestHelper helper, Item item) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        return player;
    }

    /** One full attack, and what it took. */
    private static float attack(ServerPlayer player, Mob enemy) {
        for (int i = 0; i < 40; i++) {
            player.doTick();
        }
        player.resetFallDistance();
        player.setOnGround(true);
        enemy.invulnerableTime = 0;
        float before = enemy.getHealth();
        player.attack(enemy);
        return before - enemy.getHealth();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aRestStandsInForARoll(GameTestHelper helper) {
        helper.assertFalse(CombatSignals.isActive(), "The engine is here");
        ServerPlayer metal = player(helper, Items.GOLDEN_SHOVEL);
        ServerPlayer plain = player(helper, Items.GOLDEN_SHOVEL);
        plain.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_SHOVEL));
        Mob enemy = helper.spawnWithNoFreeWill(EntityType.CREEPER, 1, 2, 1);
        enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        enemy.setHealth(1000);
        float[] hits = new float[2];
        // An arrow doesn't spend what the weapon in the hand has built up.
        helper.runAfterDelay(
                69,
                () -> {
                    Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
                    arrow.setOwner(metal);
                    new Volley(metal, new ItemStack(Items.BOW), false).attach(arrow);
                    Volley.hit(arrow, enemy, 1);
                });
        helper.runAfterDelay(
                70,
                () -> {
                    // Both do the same damage without the metal.
                    hits[0] = attack(plain, enemy);
                    hits[1] = attack(metal, enemy);
                });
        // Not in the same tick, where it would be the same blow.
        helper.runAfterDelay(
                72,
                () -> {
                    float usual = hits[0];
                    float rested = hits[1];
                    float next = attack(metal, enemy);
                    helper.assertTrue(
                            Math.abs(rested / usual - 1.3) < 0.005,
                            "Rested " + rested + " of " + usual);
                    helper.assertTrue(
                            Math.abs(next / usual - 0.9) < 0.005, "Then " + next + " of " + usual);
                    MinecraftServer server = helper.getLevel().getServer();
                    server.getPlayerList().remove(metal);
                    server.getPlayerList().remove(plain);
                    helper.succeed();
                });
    }

    /** What fifty players cost each tick. Only written down, as it depends on the machine. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "trait_cost", timeoutTicks = 200)
    public void fiftyPlayers(GameTestHelper helper) throws ReflectiveOperationException {
        MinecraftServer server = helper.getLevel().getServer();
        Method tick = Traits.class.getDeclaredMethod("tick", List.class, long.class);
        tick.setAccessible(true);
        for (Item item : List.of(Items.WOODEN_SHOVEL, Items.GOLDEN_SHOVEL)) {
            List<ServerPlayer> players = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                players.add(player(helper, item));
            }
            long now = server.getTickCount();
            long start = 0;
            int times = 20_000;
            for (int i = 0; i < 2 * times; i++) {
                if (i == times) {
                    // The first half only warms it up.
                    start = System.nanoTime();
                }
                tick.invoke(null, players, now + i);
            }
            SlopCore.LOGGER.info(
                    "Traits of 50 players with {}: {} microseconds a tick",
                    item,
                    (System.nanoTime() - start) / 1000.0 / times);
            players.forEach(server.getPlayerList()::remove);
        }
        helper.succeed();
    }
}
