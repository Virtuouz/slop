package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class ArcaneTitleKeywordsGameTest implements FabricGameTest {
    // Far enough above the other tests that area attacks don't reach them.
    private static final int HIGH = 30;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void voidHeraldAppearsBehindItsTargetAfterAWarning(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Mob herald =
                high(
                        helper,
                        spawn(
                                helper,
                                EntityType.ENDERMAN,
                                Tier.NETHERITE,
                                Keywords.VOID_HERALD,
                                Keywords.VENOMOUS));
        herald.setPos(herald.getX(), herald.getY(), herald.getZ() + 3);
        // Looks south, so behind it is north.
        Mob cow = high(helper, helper.spawnWithNoFreeWill(EntityType.COW, POS));
        cow.setYHeadRot(0);
        // Has to survive a miniboss's hit.
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        Vec3 start = herald.position();
        herald.setTarget(cow);
        helper.runAtTickTime(
                20,
                () -> {
                    same(helper, start, herald.position(), "still warning");
                    effect(helper, cow, MobEffects.BLINDNESS, 0);
                });
        helper.runAtTickTime(
                45,
                () -> {
                    helper.assertTrue(herald.getZ() < cow.getZ() - 1, "behind the target");
                    helper.assertTrue(herald.distanceTo(cow) < 4, "close to the target");
                    effect(helper, cow, MobEffects.BLINDNESS, 1);
                    helper.assertFalse(
                            Cooldowns.ready(herald, Keywords.VOID_HERALD.id()), "cooling down");
                    herald.doHurtTarget(cow);
                    effect(helper, cow, MobEffects.POISON, 1);
                    cow.removeAllEffects();
                    herald.setPos(start);
                });
        helper.runAtTickTime(
                90,
                () -> {
                    same(helper, start, herald.position(), "not again during the cooldown");
                    Cooldowns.start(herald, Keywords.VOID_HERALD.id(), 0);
                });
        // The target gets away during the warning.
        helper.runAtTickTime(100, () -> cow.setPos(cow.getX() + 100, cow.getY(), cow.getZ()));
        helper.runAtTickTime(
                130,
                () -> {
                    same(helper, start, herald.position(), "target out of range");
                    effect(helper, cow, MobEffects.BLINDNESS, 0);
                    helper.assertTrue(
                            Cooldowns.ready(herald, Keywords.VOID_HERALD.id()), "no cooldown");
                    cow.discard();
                    herald.discard();
                    floor(helper, Blocks.AIR);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void voidHeraldStaysWithoutASafeSpot(GameTestHelper helper) {
        // Only one block to stand on, under the target.
        helper.setBlock(POS.above(HIGH - 1), Blocks.STONE);
        Mob herald =
                high(
                        helper,
                        spawn(helper, EntityType.ENDERMAN, Tier.NETHERITE, Keywords.VOID_HERALD));
        herald.setPos(herald.getX(), herald.getY(), herald.getZ() + 3);
        Mob cow = high(helper, helper.spawnWithNoFreeWill(EntityType.COW, POS));
        cow.setNoGravity(true);
        Vec3 start = herald.position();
        herald.setTarget(cow);
        helper.runAtTickTime(
                60,
                () -> {
                    same(helper, start, herald.position(), "no safe spot");
                    effect(helper, cow, MobEffects.BLINDNESS, 0);
                    helper.assertTrue(
                            Cooldowns.ready(herald, Keywords.VOID_HERALD.id()), "no cooldown");
                    cow.discard();
                    herald.discard();
                    helper.setBlock(POS.above(HIGH - 1), Blocks.AIR);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hexmotherCursesThoseWhoStayInTheArea(GameTestHelper helper) {
        Mob witch =
                high(
                        helper,
                        spawn(
                                helper,
                                EntityType.WITCH,
                                Tier.NETHERITE,
                                Keywords.HEXMOTHER,
                                Keywords.STALWART));
        Vec3 spot = witch.position().add(3, 0, 0);
        ServerPlayer stays = player(helper, spot);
        ServerPlayer leaves = player(helper, spot);
        witch.setTarget(stays);
        helper.runAtTickTime(
                15,
                () -> {
                    effect(helper, stays, MobEffects.WEAKNESS, 0);
                    leaves.teleportTo(spot.x + 6, spot.y, spot.z);
                });
        helper.runAtTickTime(
                45,
                () -> {
                    effect(helper, stays, MobEffects.WEAKNESS, 1);
                    effect(helper, stays, MobEffects.MOVEMENT_SLOWDOWN, 1);
                    effect(helper, stays, MobEffects.POISON, 1);
                    effect(helper, leaves, MobEffects.WEAKNESS, 0);
                    effect(helper, leaves, MobEffects.POISON, 0);
                    remove(helper, stays, leaves);
                    witch.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hexmotherThatDiesCancelsItsCurse(GameTestHelper helper) {
        Mob witch =
                high(helper, spawn(helper, EntityType.WITCH, Tier.NETHERITE, Keywords.HEXMOTHER));
        ServerPlayer player = player(helper, witch.position().add(3, 0, 0));
        witch.setTarget(player);
        helper.runAtTickTime(15, witch::discard);
        helper.runAtTickTime(
                50,
                () -> {
                    effect(helper, player, MobEffects.WEAKNESS, 0);
                    remove(helper, player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void archsummonerCallsWavesAndResistsWhileTheyLive(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        Mob evoker =
                high(
                        helper,
                        spawn(
                                helper,
                                EntityType.EVOKER,
                                Tier.NETHERITE,
                                Keywords.ARCHSUMMONER,
                                Keywords.VENOMOUS));
        Mob cow = high(helper, helper.spawnWithNoFreeWill(EntityType.COW, POS.south(2)));
        cow.setInvulnerable(true);
        // Keeps the called mobs from despawning when other tests' players are far away.
        ServerPlayer onlooker = player(helper, evoker.position().add(0, 20, 0));
        String timer = Keywords.ARCHSUMMONER.id();
        helper.runAtTickTime(
                15,
                () -> {
                    same(helper, 0, Summons.of(evoker).size(), "without a target");
                    effect(helper, evoker, MobEffects.DAMAGE_RESISTANCE, 0);
                    evoker.setTarget(cow);
                });
        helper.runAtTickTime(
                30,
                () -> {
                    wave(helper, evoker, 2, 2);
                    effect(helper, evoker, MobEffects.DAMAGE_RESISTANCE, 1);
                    MobEffectInstance resistance = evoker.getEffect(MobEffects.DAMAGE_RESISTANCE);
                    helper.assertFalse(
                            resistance.isVisible() || resistance.showIcon(), "hidden effect");
                });
        helper.runAtTickTime(50, () -> Cooldowns.start(evoker, timer, 0));
        helper.runAtTickTime(
                65,
                () -> {
                    wave(helper, evoker, 4, 4);
                    Cooldowns.start(evoker, timer, 0);
                });
        helper.runAtTickTime(
                80,
                () -> {
                    wave(helper, evoker, 4, 4);
                    helper.assertTrue(
                            Cooldowns.ready(evoker, timer), "no cooldown when nothing was called");
                    evoker.setTarget(null);
                    Summons.of(evoker).forEach(Mob::discard);
                });
        helper.runAtTickTime(
                105,
                () -> {
                    effect(helper, evoker, MobEffects.DAMAGE_RESISTANCE, 0);
                    remove(helper, onlooker);
                    cow.discard();
                    evoker.discard();
                    floor(helper, Blocks.AIR);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void arcaneTitlesRefuseOtherMobs(GameTestHelper helper) {
        refused(helper, EntityType.ENDERMITE, Keywords.VOID_HERALD);
        refused(helper, EntityType.EVOKER, Keywords.HEXMOTHER);
        refused(helper, EntityType.WITCH, Keywords.ARCHSUMMONER);
        helper.succeed();
    }

    /** Checks the called mobs, and keeps them where they are. */
    private static void wave(GameTestHelper helper, Mob evoker, int vindicators, int vexes) {
        List<Mob> called = Summons.of(evoker);
        called.forEach(mob -> mob.setNoAi(true));
        same(
                helper,
                vindicators,
                (int) called.stream().filter(mob -> mob instanceof Vindicator).count(),
                "vindicators");
        same(
                helper,
                vexes,
                (int) called.stream().filter(mob -> mob instanceof Vex).count(),
                "vexes");
        for (Mob mob : called) {
            same(helper, Tier.LEATHER, AffixedMobs.get(mob).tier(), "called mob's tier");
            same(helper, 1, AffixedMobs.get(mob).keywords().size(), "called mob's keywords");
            if (mob instanceof Vex vex) {
                same(helper, evoker, vex.getOwner(), "vex owner");
                helper.assertTrue(vex.getBoundOrigin() != null, "vex origin");
            }
        }
    }

    private static void refused(GameTestHelper helper, EntityType<?> type, Keyword keyword) {
        try {
            AffixRequest.parse(EntityType.getKey(type), keyword.id());
            helper.fail(keyword.id() + " should be refused on " + type.toShortString());
        } catch (AffixRequest.InvalidRequestException expected) {
            // Refused.
        }
    }

    private static void floor(GameTestHelper helper, net.minecraft.world.level.block.Block block) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, HIGH + 1, z), block);
            }
        }
    }

    /** Also puts it on the high floor. */
    private static <T extends Mob> T high(GameTestHelper helper, T mob) {
        // Other tests' players can be far enough away to despawn it.
        mob.setPersistenceRequired();
        mob.setPos(mob.getX(), mob.getY() + HIGH, mob.getZ());
        return mob;
    }

    /** A survival player that area attacks can find. */
    private static ServerPlayer player(GameTestHelper helper, Vec3 pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "arcane-test"),
                        false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        cookie.clientInformation()) {
                    @Override
                    public boolean isSpectator() {
                        return false;
                    }

                    @Override
                    public boolean isCreative() {
                        return false;
                    }
                };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    /** Level 0 means it shouldn't have the effect. */
    private static void effect(
            GameTestHelper helper, LivingEntity entity, Holder<MobEffect> effect, int level) {
        MobEffectInstance instance = entity.getEffect(effect);
        same(
                helper,
                level,
                instance == null ? 0 : instance.getAmplifier() + 1,
                effect.getRegisteredName() + " on " + entity.getType().toShortString());
    }
}
