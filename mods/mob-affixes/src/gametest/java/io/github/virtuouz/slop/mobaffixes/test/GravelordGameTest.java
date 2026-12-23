package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class GravelordGameTest implements FabricGameTest {
    private static final Keyword TITLE = Keywords.GRAVELORD;
    // The boss gets its target on this tick and starts its move on the next.
    private static final int START = 2;
    private static final BlockPos CORNER = new BlockPos(1, 2, 1);
    private static final BlockPos FAR = new BlockPos(6, 2, 6);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void raisesArmoredZombiesUpToItsLimit(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS, "raise_dead");
        Mob cow = victim(helper, FAR);
        // The guards go after it, and it has to stay alive.
        cow.setInvulnerable(true);
        helper.onEachTick(() ->
                Summons.of(boss)
                        .forEach(guard -> {
                            guard.setPersistenceRequired();
                            guard.setNoAi(true);
                        }));
        List<Item> iron =
                List.of(
                        Items.IRON_BOOTS,
                        Items.IRON_LEGGINGS,
                        Items.IRON_CHESTPLATE,
                        Items.IRON_HELMET);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(36, () -> same(helper, 0, Summons.of(boss).size(), "warning first"));
        helper.runAtTickTime(
                48,
                () -> {
                    same(helper, 4, Summons.of(boss).size(), "first call");
                    for (Mob guard : Summons.of(boss)) {
                        same(helper, EntityType.ZOMBIE, guard.getType(), "guard");
                        int slot = 0;
                        for (ItemStack armor : guard.getArmorSlots()) {
                            same(helper, iron.get(slot++), armor.getItem(), "armor");
                        }
                        noDrops(helper, guard);
                    }
                });
        helper.runAtTickTime(85, () -> Cooldowns.start(boss, "move.raise_dead", 0));
        helper.runAtTickTime(
                140,
                () -> {
                    same(helper, 8, Summons.of(boss).size(), "second call");
                    Cooldowns.start(boss, "move.raise_dead", 0);
                });
        helper.runAtTickTime(
                170,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "not tried at the limit");
                    same(helper, 8, Summons.of(boss).size(), "at the limit");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void cleaveStrikesAfterItsWindUpAndCanBeDodged(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHERITE, TITLE, Keywords.VENOMOUS);
        TestMobs.onlyMoves(boss, TITLE, "cleave");
        Mob cow = victim(helper, POS.south(2));
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                12,
                () -> {
                    same(helper, "cleave", BossPoses.pose(boss, TITLE).move(), "animation");
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                });
        helper.runAtTickTime(
                19,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "cleaved");
                    helper.assertTrue(cow.hasEffect(MobEffects.POISON), "Venomous too");
                    cow.removeAllEffects();
                    cow.setHealth(full);
                });
        // The hit knocked it out of reach.
        helper.runAtTickTime(40, () -> move(helper, cow, POS.south(2)));
        // 12 + 17 ticks of the first and a second of rest, then it swings again.
        helper.runAtTickTime(
                58,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "winding up again");
                    move(helper, cow, new BlockPos(7, 2, 7));
                });
        helper.runAtTickTime(
                75,
                () -> {
                    near(helper, full, cow.getHealth(), "dodged");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void enragedCleaveIsFaster(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS, "cleave", "enraged_cleave");
        boss.setHealth(boss.getMaxHealth() * 0.3F);
        Mob cow = victim(helper, POS.south(2));
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                8,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(boss, TITLE);
                    same(helper, "cleave", pose.move(), "the same animation");
                    helper.assertTrue(pose.strikeIn() <= 8, "shorter wind-up " + pose);
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                });
        helper.runAtTickTime(
                13,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "already struck");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void chainDragHaulsItsTargetIn(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "chain_drag");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        double[] before = {0};
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                28,
                () -> {
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                    before[0] = boss.distanceTo(cow);
                });
        helper.runAtTickTime(
                50,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "hit");
                    double after = boss.distanceTo(cow);
                    helper.assertTrue(
                            after < before[0] - 3, "pulled from " + before[0] + " to " + after);
                    helper.assertTrue(after > 1, "not into the boss " + after);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void chainDragCanBeSidestepped(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "chain_drag");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        BlockPos aside = new BlockPos(6, 2, 1);
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        // The aim no longer follows by now.
        helper.runAtTickTime(28, () -> move(helper, cow, aside));
        helper.runAtTickTime(
                50,
                () -> {
                    near(helper, full, cow.getHealth(), "dodged");
                    helper.assertTrue(
                            cow.position().distanceTo(bottom(helper, aside)) < 1, "not pulled");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void graveBreathWithersAfterItsWarning(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "grave_breath");
        Mob cow = victim(helper, new BlockPos(5, 2, 5));
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(28, () -> near(helper, full, cow.getHealth(), "warning first"));
        helper.runAtTickTime(
                36,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "burned");
                    helper.assertTrue(cow.hasEffect(MobEffects.WITHER), "withers");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void aWallStopsGraveBreath(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "grave_breath");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(15, () -> wall(helper));
        helper.runAtTickTime(
                90,
                () -> {
                    near(helper, full, cow.getHealth(), "behind the wall");
                    helper.assertTrue(!cow.hasEffect(MobEffects.WITHER), "no wither");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void nailsBleedAndSlow(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "nail_volley");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(20, () -> near(helper, full, cow.getHealth(), "warning first"));
        helper.runAtTickTime(
                36,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "nailed");
                    helper.assertTrue(cow.hasEffect(MobEffects.WITHER), "bleeds");
                    helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void nailsCanBeSidestepped(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "nail_volley");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(20, () -> move(helper, cow, new BlockPos(7, 2, 0)));
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, full, cow.getHealth(), "dodged");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void graspingDeadHoldTheirMark(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "grasping_dead");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        helper.runAtTickTime(29, () -> near(helper, full, cow.getHealth(), "warning first"));
        helper.runAtTickTime(
                36,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "seized");
                    same(
                            helper,
                            4,
                            cow.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier(),
                            "held fast");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void graspingDeadCanBeEscaped(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "grasping_dead");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        // The marks stay put by now. Far beyond the outer circles.
        helper.runAtTickTime(24, () -> move(helper, cow, new BlockPos(0, 2, 7)));
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, full, cow.getHealth(), "escaped");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void dyingCancelsItsMovesAndSpells(GameTestHelper helper) {
        floor(helper);
        Mob grasper = boss(helper, CORNER, "grasping_dead");
        Mob thrower = boss(helper, new BlockPos(6, 2, 1), "nail_volley");
        Mob cow = victim(helper, FAR);
        float full = cow.getHealth();
        helper.runAtTickTime(
                START,
                () -> {
                    grasper.setTarget(cow);
                    thrower.setTarget(cow);
                });
        helper.runAtTickTime(20, () -> kill(helper, grasper));
        // The nails are in the air.
        helper.runAtTickTime(START + 21, () -> kill(helper, thrower));
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, full, cow.getHealth(), "nothing struck");
                    helper.assertTrue(!Behaviors.isAttacking(grasper), "cancelled");
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void beatsItsGravestoneWhenEnraged(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS, "enrage");
        Mob cow = victim(helper, POS.south(2));
        float full = cow.getHealth();
        helper.runAtTickTime(START, () -> boss.setHealth(boss.getMaxHealth() * 0.3F));
        helper.runAtTickTime(
                10,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(boss, TITLE);
                    same(helper, "enrage", pose.move(), "animation");
                    helper.assertTrue(pose.enraged(), "enraged");
                });
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, full, cow.getHealth(), "only for show");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "gravelord_calm_hands")
    public void threeCirclesOfHands(GameTestHelper helper) {
        countCircles(helper, false, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "gravelord_angry_hands")
    public void enragedRaisesFiveCirclesOfHands(GameTestHelper helper) {
        countCircles(helper, true, 5);
    }

    /** Each circle bursts with one column of souls, which a player's game is told about. */
    private static void countCircles(GameTestHelper helper, boolean enraged, int circles) {
        floor(helper);
        Mob boss = boss(helper, CORNER, "grasping_dead");
        if (enraged) {
            boss.setHealth(boss.getMaxHealth() * 0.3F);
        }
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "grave-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.CREATIVE);
        Vec3 stand = bottom(helper, FAR);
        player.teleportTo(level, stand.x, stand.y, stand.z, 0, 0);
        Mob cow = victim(helper, FAR);
        int[] columns = {0};
        helper.onEachTick(() -> {
            Object sent;
            while ((sent = channel.readOutbound()) != null) {
                if (sent instanceof ClientboundLevelParticlesPacket packet
                        && packet.getParticle() == ParticleTypes.SOUL
                        && packet.getCount() == 8) {
                    columns[0]++;
                }
            }
        });
        helper.runAtTickTime(START, () -> boss.setTarget(cow));
        // Past the roar, when enraged.
        helper.runAtTickTime(
                100,
                () -> {
                    level.getServer().getPlayerList().remove(player);
                    same(helper, circles, columns[0], "circles");
                    done(helper, boss, cow);
                });
    }

    private static Mob boss(GameTestHelper helper, BlockPos pos, String... moves) {
        Mob boss = spawn(helper, EntityType.ZOMBIE, Tier.NETHERITE, TITLE);
        boss.setPos(bottom(helper, pos));
        TestMobs.onlyMoves(boss, TITLE, moves);
        return boss;
    }

    /** A target that can take a miniboss's hits, and can be pushed and pulled. */
    private static Mob victim(GameTestHelper helper, BlockPos pos) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, pos);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        return cow;
    }

    private static Vec3 bottom(GameTestHelper helper, BlockPos pos) {
        return Vec3.atBottomCenterOf(helper.absolutePos(pos));
    }

    private static void move(GameTestHelper helper, Mob mob, BlockPos to) {
        Vec3 at = bottom(helper, to);
        mob.teleportTo(at.x, at.y, at.z);
    }

    private static void kill(GameTestHelper helper, Mob mob) {
        mob.hurt(helper.getLevel().damageSources().generic(), 10000);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    /** Across the floor, between the corners. */
    private static void wall(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(x, y, 7 - x, Blocks.STONE);
            }
        }
    }

    private static void noDrops(GameTestHelper helper, Mob mob) {
        CompoundTag tag = new CompoundTag();
        mob.saveWithoutId(tag);
        ListTag chances = tag.getList("ArmorDropChances", 5);
        for (int i = 0; i < 4; i++) {
            same(helper, 0F, chances.getFloat(i), "drop chance");
        }
    }

    private static void done(GameTestHelper helper, Mob boss, Mob cow) {
        boss.discard();
        cow.discard();
        helper.succeed();
    }
}
