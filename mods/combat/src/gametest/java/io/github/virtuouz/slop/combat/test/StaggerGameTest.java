package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.StaggerMessage;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Stagger bars as the server keeps them. The test data tags the pig as staggerable, for a boss that
 * walks without breaking anything.
 */
public final class StaggerGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 3.5);

    // A mob with this tag has a bar of 30 points from a mod.
    private static final String REGISTERED = "slop_stagger_test";

    private static final Map<Entity, Integer> FULL = new HashMap<>();
    private static final Map<Entity, List<String>> STATES = new HashMap<>();

    static {
        Stagger.register(
                ResourceLocation.fromNamespaceAndPath("slop_combat_test", "bar"),
                mob ->
                        !mob.getTags().contains(REGISTERED)
                                ? null
                                : new StaggerTarget() {
                                    @Override
                                    public double capacity(Mob asked) {
                                        return 30;
                                    }

                                    @Override
                                    public void onFull(Mob full) {
                                        FULL.merge(full, 1, Integer::sum);
                                    }
                                });
        WeakStates.STARTED.register(entity -> note(entity, "started"));
        WeakStates.ENDED.register(entity -> note(entity, "ended"));
    }

    private static void note(LivingEntity entity, String what) {
        STATES.computeIfAbsent(entity, key -> new ArrayList<>()).add(what);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "stagger-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        cookie.clientInformation()) {
                    @Override
                    public boolean isCreative() {
                        return false;
                    }
                };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        player.setOnGround(true);
        return player;
    }

    private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T mob = helper.spawnWithNoFreeWill(type, at);
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    private static void end(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    private static void expectPoints(GameTestHelper helper, Mob mob, double points) {
        helper.assertTrue(
                Math.abs(StaggerBars.points(mob) - points) < 0.01,
                "Points " + StaggerBars.points(mob) + ", not " + points);
    }

    private static StaggerMessage view(Mob mob) {
        return StaggerBars.view(mob).orElseThrow();
    }

    private static void hurt(Mob mob, ServerPlayer player) {
        mob.invulnerableTime = 0;
        mob.hurt(mob.damageSources().playerAttack(player), 1);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void heavyHitsFillTheBarAndLightOnesDont(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob warden = mob(helper, EntityType.WARDEN, NEAR);
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertTrue(
                            Swings.attack(player, 1, AttackMessage.LIGHT), "Light refused");
                    helper.runAfterDelay(7, () -> Swings.hits(player, 1, List.of(warden.getId())));
                });
        helper.runAfterDelay(
                20,
                () -> {
                    helper.assertTrue(warden.getHealth() < 1000, "Not hit");
                    expectPoints(helper, warden, 0);
                    // The bar is there, and empty: a light hit began the fight.
                    helper.assertTrue(view(warden).filled() == 0, "Shown " + view(warden));
                    helper.assertTrue(
                            Swings.attack(player, 2, AttackMessage.HEAVY), "Heavy refused");
                    helper.runAfterDelay(9, () -> Swings.hits(player, 2, List.of(warden.getId())));
                });
        helper.runAfterDelay(
                40,
                () -> {
                    expectPoints(helper, warden, 15);
                    StaggerMessage view = view(warden);
                    helper.assertTrue(
                            view.state() == StaggerMessage.State.FILLING && view.filled() == 28,
                            "Shown " + view);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFullBarStopsAWardenAndItTakesMore(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob warden = mob(helper, EntityType.WARDEN, NEAR);
        Stagger.add(warden, player, 99);
        helper.assertFalse(StaggerBars.stunned(warden), "Stopped early");
        Stagger.add(warden, player, 15);
        helper.assertTrue(StaggerBars.stunned(warden), "Not stopped");
        helper.assertTrue(WeakStates.isExposed(warden), "Not exposed");
        // Nothing goes in meanwhile.
        Stagger.add(warden, player, 200);
        expectPoints(helper, warden, 0);
        StaggerMessage view = view(warden);
        helper.assertTrue(
                view.state() == StaggerMessage.State.FULL
                        && view.filled() == StaggerMessage.STEPS
                        && view.bossBar().isEmpty(),
                "Shown " + view);
        warden.invulnerableTime = 0;
        warden.hurt(warden.damageSources().generic(), 10);
        helper.assertTrue(
                Math.abs(warden.getHealth() - 987.5F) < 0.01F, "Health " + warden.getHealth());
        helper.runAfterDelay(
                30,
                () ->
                        helper.assertTrue(
                                view(warden).filled() < StaggerMessage.STEPS * 3 / 4,
                                "Not running out"));
        helper.runAfterDelay(
                62,
                () -> {
                    helper.assertFalse(StaggerBars.stunned(warden), "Still stopped");
                    helper.assertTrue(
                            STATES.get(warden).equals(List.of("started", "ended")),
                            "States " + STATES.get(warden));
                    warden.invulnerableTime = 0;
                    warden.hurt(warden.damageSources().generic(), 10);
                    helper.assertTrue(
                            Math.abs(warden.getHealth() - 977.5F) < 0.01F,
                            "Health " + warden.getHealth());
                    Stagger.add(warden, player, 15);
                    expectPoints(helper, warden, 15);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aWitherIsStoppedWithItsBossBar(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        WitherBoss wither = mob(helper, EntityType.WITHER, new Vec3(3.5, 2, 5.5));
        wither.setInvulnerableTicks(100);
        Stagger.add(wither, player, 100);
        helper.assertFalse(StaggerBars.stunned(wither), "Stopped while appearing");
        helper.assertTrue(view(wither).state() == StaggerMessage.State.LOCKED, "Not locked");
        wither.setInvulnerableTicks(0);
        Stagger.add(wither, player, 50);
        helper.assertTrue(view(wither).bossBar().isPresent(), "No boss bar");
        Stagger.add(wither, player, 50);
        helper.assertTrue(StaggerBars.stunned(wither), "Not stopped");
        helper.runAfterDelay(
                2,
                () -> {
                    // Killed while stopped: the state ends and nothing stays.
                    wither.discard();
                    helper.runAfterDelay(
                            2,
                            () -> {
                                helper.assertTrue(StaggerBars.view(wither).isEmpty(), "Bar left");
                                helper.assertTrue(
                                        STATES.get(wither).equals(List.of("started", "ended")),
                                        "States " + STATES.get(wither));
                                end(helper, player);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aStoppedBossStandsStill(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        ServerPlayer player = player(helper);
        Mob pig = helper.spawn(EntityType.PIG, new Vec3(1.5, 2, 6.5));
        pig.removeFreeWill();
        Vec3 goal = helper.absoluteVec(new Vec3(7.5, 2, 6.5));
        Vec3[] at = new Vec3[1];
        helper.runAfterDelay(
                10,
                () -> {
                    pig.getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
                    helper.runAfterDelay(
                            5,
                            () -> {
                                Stagger.add(pig, player, 100);
                                helper.runAfterDelay(10, () -> at[0] = pig.position());
                            });
                });
        helper.runAfterDelay(
                60,
                () -> {
                    helper.assertTrue(
                            pig.position().distanceTo(at[0]) < 0.05,
                            "Walked from " + at[0] + " to " + pig.position());
                    helper.assertTrue(pig.getNavigation().isDone(), "Still on its way");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRegisteredBarCallsOnFullOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        husk.addTag(REGISTERED);
        for (int i = 0; i < 4; i++) {
            Stagger.add(husk, player, 15);
        }
        helper.assertTrue(FULL.get(husk) == 1, "Full " + FULL.get(husk));
        helper.assertFalse(StaggerBars.stunned(husk), "The engine stopped a mod's mob");
        helper.assertTrue(view(husk).state() == StaggerMessage.State.FULL, "Not shown full");
        // Its weak state empties it.
        WeakStates.STARTED.invoker().onChange(husk);
        expectPoints(helper, husk, 0);
        Stagger.add(husk, player, 30);
        helper.assertTrue(FULL.get(husk) == 2, "Full " + FULL.get(husk));
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGroupNeedsMoreAndOrdinaryMobsHaveNoBar(GameTestHelper helper) {
        ServerPlayer first = player(helper);
        ServerPlayer second = player(helper);
        Mob husk = mob(helper, EntityType.HUSK, NEAR);
        Stagger.add(husk, first, 1000);
        helper.assertTrue(StaggerBars.view(husk).isEmpty(), "A husk has a bar");
        Mob dragon = mob(helper, EntityType.ENDER_DRAGON, new Vec3(3.5, 4, 5.5));
        Stagger.add(dragon, first, 1000);
        helper.assertTrue(StaggerBars.view(dragon).isEmpty(), "The dragon has a bar");
        dragon.discard();
        Mob warden = mob(helper, EntityType.WARDEN, new Vec3(1.5, 2, 3.5));
        hurt(warden, first);
        hurt(warden, second);
        // 150 for two players.
        Stagger.add(warden, first, 100);
        Stagger.add(warden, second, 49);
        helper.assertFalse(StaggerBars.stunned(warden), "Full too soon");
        Stagger.add(warden, second, 1);
        helper.assertTrue(StaggerBars.stunned(warden), "Not full at 150");
        end(helper, first, second);
    }
}
