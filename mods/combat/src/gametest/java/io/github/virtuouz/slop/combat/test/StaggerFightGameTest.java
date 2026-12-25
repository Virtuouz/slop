package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.mixin.WitherBossAccessor;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.Unit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Vanilla bosses that really fight a player, stopped in the middle of an attack. Each has a closed
 * room, so that none of them sees another test.
 */
public final class StaggerFightGameTest implements FabricGameTest {
    private static final String BATCH = "stagger_fights";
    private static final Vec3 PLAYER = new Vec3(1.5, 2, 1.5);
    private static final Vec3 ELSEWHERE = new Vec3(5.5, 2, 1.5);
    private static final Vec3 ACROSS = new Vec3(6.5, 2, 6.5);
    private static final Vec3 BOSS = new Vec3(4.5, 2, 4.5);

    // New players can't be hurt for this long.
    private static final int SAFE = 61;
    private static final int STUN = 60;

    private static final Map<UUID, List<DamageSource>> HURT = new ConcurrentHashMap<>();
    private static final Map<Entity, Integer> SKULLS = new ConcurrentHashMap<>();

    static {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer) {
                HURT.computeIfAbsent(entity.getUUID(), id -> new ArrayList<>()).add(source);
            }
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof WitherSkull skull && skull.getOwner() != null) {
                SKULLS.merge(skull.getOwner(), 1, Integer::sum);
            }
        });
    }

    private static ServerPlayer room(GameTestHelper helper, Block inside) {
        for (int x = 0; x < 8; x++) {
            for (int y = 1; y < 8; y++) {
                for (int z = 0; z < 8; z++) {
                    boolean shell = x == 0 || x == 7 || y == 1 || y == 7 || z == 0 || z == 7;
                    helper.setBlock(x, y, z, shell ? Blocks.BARRIER : inside);
                }
            }
        }
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "stagger-fight"), false);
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
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 2000));
        move(helper, player, PLAYER);
        return player;
    }

    private static void move(GameTestHelper helper, ServerPlayer player, Vec3 to) {
        Vec3 spot = helper.absoluteVec(to);
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, 0, 0);
    }

    /**
     * A guardian picks no target within 3 blocks, and may rest that near for a minute. So the
     * player goes to the corner farther from it: in this room one of the two is always outside.
     */
    private static void keepAway(GameTestHelper helper, ServerPlayer player, Mob guardian) {
        if (guardian.distanceToSqr(player) <= 9) {
            Vec3 at = guardian.position();
            boolean across =
                    at.distanceToSqr(helper.absoluteVec(ACROSS))
                            > at.distanceToSqr(helper.absoluteVec(PLAYER));
            move(helper, player, across ? ACROSS : PLAYER);
        }
    }

    private static <T extends Mob> T boss(GameTestHelper helper, EntityType<T> type, Vec3 at) {
        T mob = helper.spawn(type, at);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        return mob;
    }

    /** How often this mob, or something it shot, hurt the player. */
    private static long hurtBy(ServerPlayer player, Mob mob) {
        return HURT.getOrDefault(player.getUUID(), List.of()).stream()
                .filter(source -> source.getEntity() == mob)
                .count();
    }

    private static void stun(GameTestHelper helper, ServerPlayer player, Mob mob) {
        Stagger.add(mob, player, 1000);
        helper.assertTrue(StaggerBars.stunned(mob), "Not stopped");
        HURT.remove(player.getUUID());
    }

    private static void takesMore(GameTestHelper helper, Mob mob) {
        float before = mob.getHealth();
        mob.invulnerableTime = 0;
        mob.hurt(mob.damageSources().generic(), 10);
        float lost = before - mob.getHealth();
        helper.assertTrue(Math.abs(lost - 12.5F) < 0.01F, "Lost " + lost);
    }

    /** Saved and gone in the middle of a stun, then loaded again: nothing of it comes along. */
    private static void unload(GameTestHelper helper, ServerPlayer player, Mob mob) {
        stun(helper, player, mob);
        helper.runAfterDelay(
                2,
                () -> {
                    CompoundTag saved = new CompoundTag();
                    mob.saveWithoutId(saved);
                    mob.discard();
                    Entity loaded = mob.getType().create(helper.getLevel());
                    loaded.load(saved);
                    Mob back = (Mob) loaded;
                    helper.assertFalse(back.isNoAi(), "Saved without its AI");
                    helper.assertFalse(StaggerBars.stunned(back), "Loaded stopped");
                    helper.runAfterDelay(
                            2,
                            () -> {
                                helper.assertTrue(StaggerBars.view(mob).isEmpty(), "Bar left");
                                helper.getLevel().getServer().getPlayerList().remove(player);
                                helper.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 600)
    public void aFightingWardenStops(GameTestHelper helper) {
        ServerPlayer player = room(helper, Blocks.AIR);
        Warden[] warden = new Warden[1];
        Vec3[] at = new Vec3[1];
        float[] look = new float[2];
        helper.startSequence()
                .thenIdle(SAFE)
                .thenExecute(() -> {
                    warden[0] = boss(helper, EntityType.WARDEN, new Vec3(2.5, 2, 3.5));
                    warden[0].increaseAngerAt(player, 150, false);
                    warden[0].setAttackTarget(player);
                    // Or it digs itself in: a spawn egg's warden has this, a test's doesn't.
                    warden[0]
                            .getBrain()
                            .setMemoryWithExpiry(
                                    MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 10_000);
                    // Only its fists at first.
                    warden[0]
                            .getBrain()
                            .setMemoryWithExpiry(
                                    MemoryModuleType.SONIC_BOOM_COOLDOWN, Unit.INSTANCE, 10_000);
                })
                .thenWaitUntil(
                        () -> helper.assertTrue(hurtBy(player, warden[0]) > 0, "No first blow"))
                // It swings again 18 ticks later.
                .thenExecuteAfter(12, () -> stun(helper, player, warden[0]))
                .thenExecuteAfter(
                        3,
                        () -> {
                            takesMore(helper, warden[0]);
                            at[0] = warden[0].position();
                            look[0] = warden[0].getYRot();
                            look[1] = warden[0].getYHeadRot();
                            move(helper, player, ELSEWHERE);
                        })
                .thenExecuteAfter(
                        STUN - 5,
                        () -> {
                            helper.assertTrue(StaggerBars.stunned(warden[0]), "Over early");
                            helper.assertTrue(hurtBy(player, warden[0]) == 0, "Hurt while stopped");
                            helper.assertTrue(
                                    warden[0].position().distanceTo(at[0]) < 0.05, "Walked on");
                            helper.assertTrue(
                                    warden[0].getYRot() == look[0]
                                            && warden[0].getYHeadRot() == look[1],
                                    "Turned after the player");
                        })
                .thenWaitUntil(() ->
                        helper.assertTrue(hurtBy(player, warden[0]) > 0, "No blow afterwards"))
                // Now its sonic boom, which fires 34 ticks after it starts.
                .thenExecute(() ->
                        warden[0].getBrain().eraseMemory(MemoryModuleType.SONIC_BOOM_COOLDOWN))
                .thenWaitUntil(() ->
                        helper.assertTrue(
                                warden[0]
                                        .getBrain()
                                        .hasMemoryValue(MemoryModuleType.SONIC_BOOM_SOUND_DELAY),
                                "No charge"))
                .thenExecuteAfter(20, () -> stun(helper, player, warden[0]))
                .thenExecuteAfter(
                        STUN,
                        () -> {
                            helper.assertTrue(
                                    hurtBy(player, warden[0]) == 0, "Boomed while stopped");
                            helper.assertFalse(StaggerBars.stunned(warden[0]), "Still stopped");
                            helper.assertFalse(warden[0].isNoAi(), "Without AI");
                        })
                .thenWaitUntil(() ->
                        helper.assertTrue(
                                HURT.getOrDefault(player.getUUID(), List.of()).stream()
                                        .anyMatch(source -> source.is(DamageTypes.SONIC_BOOM)),
                                "No boom afterwards"))
                .thenExecute(() -> unload(helper, player, warden[0]));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 600)
    public void aFightingWitherStops(GameTestHelper helper) {
        ServerPlayer player = room(helper, Blocks.AIR);
        WitherBoss[] wither = new WitherBoss[1];
        Vec3[] at = new Vec3[1];
        int[] skulls = new int[1];
        helper.startSequence()
                .thenIdle(SAFE)
                .thenExecute(() -> {
                    wither[0] = boss(helper, EntityType.WITHER, BOSS);
                    wither[0].setTarget(player);
                    for (int head = 0; head < 3; head++) {
                        wither[0].setAlternativeTarget(head, player.getId());
                    }
                })
                .thenWaitUntil(() ->
                        helper.assertTrue(SKULLS.getOrDefault(wither[0], 0) > 0, "No first skull"))
                .thenExecute(() -> stun(helper, player, wither[0]))
                .thenExecuteAfter(
                        3,
                        () -> {
                            skulls[0] = SKULLS.get(wither[0]);
                            at[0] = wither[0].position();
                            takesMore(helper, wither[0]);
                            move(helper, player, ELSEWHERE);
                        })
                .thenExecuteAfter(
                        2,
                        () -> {
                            float bar =
                                    ((WitherBossAccessor) wither[0])
                                            .slop_combat$bossEvent()
                                            .getProgress();
                            float health = wither[0].getHealth() / wither[0].getMaxHealth();
                            helper.assertTrue(
                                    Math.abs(bar - health) < 0.001F,
                                    "Bar " + bar + ", health " + health);
                        })
                .thenExecuteAfter(
                        STUN - 8,
                        () -> {
                            helper.assertTrue(StaggerBars.stunned(wither[0]), "Over early");
                            helper.assertTrue(
                                    SKULLS.get(wither[0]) == skulls[0], "Shot while stopped");
                            helper.assertTrue(
                                    wither[0].position().subtract(at[0]).horizontalDistance()
                                            < 0.05,
                                    "Flew on from " + at[0] + " to " + wither[0].position());
                        })
                .thenWaitUntil(() ->
                        helper.assertTrue(SKULLS.get(wither[0]) > skulls[0], "No skull afterwards"))
                .thenExecute(() -> unload(helper, player, wither[0]));
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 600)
    public void aChargingElderGuardianStops(GameTestHelper helper) {
        ServerPlayer player = room(helper, Blocks.WATER);
        ElderGuardian[] guardian = new ElderGuardian[1];
        helper.startSequence()
                .thenIdle(SAFE)
                .thenExecute(() -> guardian[0] = boss(helper, EntityType.ELDER_GUARDIAN, BOSS))
                .thenWaitUntil(() -> {
                    keepAway(helper, player, guardian[0]);
                    helper.assertTrue(guardian[0].hasActiveAttackTarget(), "No beam");
                })
                // The beam hurts after 60 ticks.
                .thenExecuteAfter(
                        30,
                        () -> {
                            helper.assertTrue(
                                    guardian[0].hasActiveAttackTarget(), "Beam gone already");
                            stun(helper, player, guardian[0]);
                        })
                .thenExecuteAfter(
                        2,
                        () -> {
                            // What a player's game draws the beam from.
                            helper.assertFalse(
                                    guardian[0].hasActiveAttackTarget(), "Beam still there");
                            takesMore(helper, guardian[0]);
                        })
                .thenExecuteAfter(
                        STUN - 4,
                        () -> {
                            helper.assertTrue(StaggerBars.stunned(guardian[0]), "Over early");
                            helper.assertFalse(
                                    guardian[0].hasActiveAttackTarget(), "Beam came back");
                            helper.assertTrue(
                                    hurtBy(player, guardian[0]) == 0, "Hurt while stopped");
                        })
                .thenWaitUntil(() -> {
                    keepAway(helper, player, guardian[0]);
                    helper.assertTrue(
                            HURT.getOrDefault(player.getUUID(), List.of()).stream()
                                    .anyMatch(source -> source.is(DamageTypes.INDIRECT_MAGIC)),
                            "No beam afterwards");
                })
                .thenExecute(() -> unload(helper, player, guardian[0]));
    }
}
