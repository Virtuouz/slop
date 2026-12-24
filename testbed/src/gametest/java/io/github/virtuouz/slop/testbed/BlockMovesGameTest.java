package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Blocks against the moves of Mob Affixes, and the Slop Weapons effects that wait for them. */
public final class BlockMovesGameTest implements FabricGameTest {
    // A new player is safe for 60 ticks.
    private static final int SAFE = 61;
    // Longer than any of these moves with its recovery.
    private static final int ROUND = 100;

    private static final Map<UUID, List<String>> BLOCKS = new ConcurrentHashMap<>();

    static {
        CombatSignals.BLOCK.register((defender, source, prevented) ->
                BLOCKS.computeIfAbsent(defender.getUUID(), id -> new ArrayList<>()).add("block"));
        CombatSignals.PERFECT_BLOCK.register((defender, source, prevented) ->
                BLOCKS.computeIfAbsent(defender.getUUID(), id -> new ArrayList<>()).add("perfect"));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void blocksSetOffTheWeaponsEffects(GameTestHelper helper) {
        ServerPlayer player =
                SwingEffectGameTest.player(
                        helper,
                        SwingEffectGameTest.weapon(
                                helper, List.of("testbed_block", "testbed_perfect_block")));
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        husk.setNoAi(true);
        helper.runAfterDelay(
                SAFE,
                () -> {
                    helper.assertTrue(Blocks.raise(player, 1), "Block refused");
                    player.hurt(helper.getLevel().damageSources().mobAttack(husk), 4);
                    expectActed(helper, player, List.of("testbed_perfect_block"));
                });
        helper.runAfterDelay(
                SAFE + 12,
                () -> {
                    player.hurt(helper.getLevel().damageSources().mobAttack(husk), 4);
                    expectActed(helper, player, List.of("testbed_perfect_block", "testbed_block"));
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    private static void expectActed(
            GameTestHelper helper, ServerPlayer player, List<String> effects) {
        List<String> acted = SwingEffectGameTest.ACTED.getOrDefault(player.getUUID(), List.of());
        helper.assertTrue(acted.equals(effects), "Acted: " + acted);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aBossesMeleeHitCanBeBlocked(GameTestHelper helper) {
        against(helper, "zombie ancient gravelord", "cleave", 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aShockwaveCanBeBlockedFromTheFrontOnly(GameTestHelper helper) {
        against(helper, "zombie iron grave_slam", "grave_slam", 3.5);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aProjectileCanBeBlocked(GameTestHelper helper) {
        against(helper, "skeleton iron rune_arrow", "rune_arrow", 7);
    }

    /**
     * The mob does the move four times at a player who stands south of nothing: unblocked, to learn
     * when and how hard it hits, blocked early, blocked in time, and with their back to it.
     */
    private static void against(GameTestHelper helper, String mob, String move, double mobAt) {
        ServerPlayer player =
                SwingEffectGameTest.player(helper, SwingEffectGameTest.weapon(helper, List.of()));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        var server = helper.getLevel().getServer();
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 2, mobAt));
        // A new one for every round, gone at its first hit, so that no move of its own follows.
        Mob[] boss = {null};
        float[] plain = {0};
        int[] delay = {0};
        int[] started = {0};

        Runnable start =
                () -> {
                    player.setHealth(player.getMaxHealth());
                    player.invulnerableTime = 0;
                    boss[0] = spawn(helper, mob, at);
                    BLOCKS.remove(player.getUUID());
                    started[0] = server.getTickCount();
                    server.getCommands()
                            .performPrefixedCommand(
                                    server.createCommandSourceStack().withSuppressedOutput(),
                                    "affix move "
                                            + boss[0].getStringUUID()
                                            + " "
                                            + move
                                            + " "
                                            + player.getStringUUID());
                };
        helper.onEachTick(() -> {
            if (started[0] == 0 || player.getHealth() >= player.getMaxHealth()) {
                return;
            }
            if (delay[0] == 0) {
                delay[0] = server.getTickCount() - started[0];
                plain[0] = player.getMaxHealth() - player.getHealth();
            }
            boss[0].discard();
        });
        helper.onEachTick(() -> {
            if (boss[0] != null
                    && BLOCKS.getOrDefault(player.getUUID(), List.of()).contains("perfect")) {
                boss[0].discard();
            }
        });
        helper.runAfterDelay(SAFE, start);
        helper.runAfterDelay(
                SAFE + ROUND,
                () -> {
                    helper.assertTrue(delay[0] > 6, move + " didn't hit: " + delay[0]);
                    start.run();
                    helper.assertTrue(Blocks.raise(player, 1), "Block refused");
                });
        // Lowered well before the next raise, which may then be perfect.
        helper.runAfterDelay(
                SAFE + 2 * ROUND - 20,
                () -> {
                    expect(helper, player, plain[0] * 0.4F, "Blocked", "block");
                    Blocks.lower(player);
                });
        helper.runAfterDelay(
                SAFE + 2 * ROUND,
                () -> {
                    start.run();
                    helper.runAfterDelay(
                            delay[0] - 3,
                            () -> helper.assertTrue(Blocks.raise(player, 2), "Block refused"));
                });
        helper.runAfterDelay(
                SAFE + 3 * ROUND,
                () -> {
                    expect(helper, player, 0, "Perfect", "perfect");
                    player.setYRot(180);
                    player.setYHeadRot(180);
                    start.run();
                });
        helper.runAfterDelay(
                SAFE + 4 * ROUND,
                () -> {
                    expect(helper, player, plain[0], "From behind", null);
                    server.getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    private static Mob spawn(GameTestHelper helper, String mob, Vec3 at) {
        var server = helper.getLevel().getServer();
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack().withPosition(at).withSuppressedOutput(),
                        "affix spawn " + mob);
        EntityType<?> type = EntityType.byString(mob.split(" ")[0]).orElseThrow();
        Mob spawned =
                helper
                        .getLevel()
                        .getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(1.5))
                        .stream()
                        .filter(found -> !found.isRemoved() && found.getType() == type)
                        .findFirst()
                        .orElseThrow();
        // Now and then a zombie comes as a child on a chicken, which is not the mob that moves.
        if (spawned.getVehicle() instanceof Entity mount) {
            spawned.stopRiding();
            mount.discard();
        }
        if (spawned instanceof Zombie zombie) {
            zombie.setBaby(false);
        }
        spawned.setNoAi(true);
        // A random sword in its hand would change how hard one round hits.
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            spawned.setItemSlot(slot, ItemStack.EMPTY);
        }
        spawned.moveTo(at.x, at.y, at.z, 180, 0);
        spawned.setYBodyRot(180);
        spawned.setYHeadRot(180);
        return spawned;
    }

    private static void expect(
            GameTestHelper helper, ServerPlayer player, float lost, String what, String signal) {
        float got = player.getMaxHealth() - player.getHealth();
        helper.assertTrue(Math.abs(got - lost) < 0.01F, what + ": lost " + got + ", not " + lost);
        List<String> signals = BLOCKS.getOrDefault(player.getUUID(), List.of());
        List<String> expected = signal == null ? List.of() : List.of(signal);
        helper.assertTrue(signals.equals(expected), what + ": " + signals);
    }
}
