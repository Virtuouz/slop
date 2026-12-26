package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.StaggerMessage;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Both mods together: a real heavy swing and a real perfect block fill the last of a boss's bar,
 * and its weak state starts. The creeper boss gets there through its great blast.
 */
public final class StaggerBossGameTest implements FabricGameTest {
    private static final String BATCH = "stagger_bosses";
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);

    // New players can't be hurt for this long.
    private static final int SAFE = 61;

    // One heavy swing or perfect block short of the netherite bar.
    private static final double ALMOST = 135;

    @BeforeBatch(batch = BATCH)
    public void keepBlocks(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
    }

    @AfterBatch(batch = BATCH)
    public void breakBlocksAgain(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(true, level.getServer());
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 400)
    public void aHeavySwingStaggersABoss(GameTestHelper helper) {
        heavy(helper, EntityType.ZOMBIE, Keywords.GRAVELORD);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 600)
    public void aHeavySwingStaggersTheCreeper(GameTestHelper helper) {
        heavy(helper, EntityType.CREEPER, Keywords.WALKING_CATACLYSM);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 400)
    public void aPerfectBlockStaggersABoss(GameTestHelper helper) {
        block(helper, EntityType.ZOMBIE, Keywords.GRAVELORD);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 600)
    public void aPerfectBlockStaggersTheCreeper(GameTestHelper helper) {
        block(helper, EntityType.CREEPER, Keywords.WALKING_CATACLYSM);
    }

    /** Netherite health counts for 55 percent more while the combat engine is installed. */
    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void aBossIsTougherWithSlopCombat(GameTestHelper helper) {
        Mob boss = boss(helper, EntityType.ZOMBIE, Keywords.GRAVELORD);
        float before = boss.getHealth();
        boss.hurt(helper.getLevel().damageSources().magic(), 31);
        float lost = before - boss.getHealth();
        // Magic ignores armor, so only the combat setting is left.
        helper.assertTrue(Math.abs(lost - 31 / 1.55) < 0.01, "Lost " + lost);
        boss.discard();
        helper.succeed();
    }

    /** Slop Combat makes swings stronger and nothing else, so an arrow does its full damage. */
    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void anArrowDoesItsFullDamageToABoss(GameTestHelper helper) {
        // Not the zombie, whose plates stop most of an arrow.
        Mob boss = boss(helper, EntityType.CREEPER, Keywords.WALKING_CATACLYSM);
        Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        float before = boss.getHealth();
        boss.hurt(helper.getLevel().damageSources().arrow(arrow, null), 31);
        float byArrow = before - boss.getHealth();
        boss.invulnerableTime = 0;
        before = boss.getHealth();
        // Armor weakens this as much as an arrow, so only the combat setting is left.
        boss.hurt(helper.getLevel().damageSources().cactus(), 31);
        float byOther = before - boss.getHealth();
        helper.assertTrue(
                byOther > 1 && Math.abs(byArrow - 1.55 * byOther) < 0.01,
                "An arrow took " + byArrow + ", a cactus " + byOther);
        boss.discard();
        helper.succeed();
    }

    private static void heavy(
            GameTestHelper helper, EntityType<? extends Mob> type, Keyword title) {
        ServerPlayer player = player(helper);
        Mob boss = boss(helper, type, title);
        helper.runAfterDelay(
                SAFE,
                () -> {
                    fillAlmost(helper, player, boss);
                    helper.assertTrue(
                            Swings.attack(player, 1, AttackMessage.HEAVY), "Heavy refused");
                    helper.runAfterDelay(
                            4,
                            () ->
                                    helper.assertTrue(
                                            Swings.hits(player, 1, List.of(boss.getId())),
                                            "Hit refused"));
                    helper.runAfterDelay(14, () -> exposes(helper, player, boss));
                });
    }

    private static void block(
            GameTestHelper helper, EntityType<? extends Mob> type, Keyword title) {
        ServerPlayer player = player(helper);
        Mob boss = boss(helper, type, title);
        helper.runAfterDelay(
                SAFE,
                () -> {
                    fillAlmost(helper, player, boss);
                    helper.assertTrue(Blocks.raise(player, 1), "Block refused");
                    player.hurt(helper.getLevel().damageSources().mobAttack(boss), 4);
                    Blocks.request(player, 1, false);
                    exposes(helper, player, boss);
                });
    }

    private static void fillAlmost(GameTestHelper helper, ServerPlayer player, Mob boss) {
        Stagger.add(boss, player, ALMOST);
        helper.assertTrue(StaggerBars.points(boss) == ALMOST, "Points " + StaggerBars.points(boss));
        helper.assertFalse(WeakStates.isExposed(boss), "Exposed early");
    }

    /** The creeper's blast is aimed at whoever it fights, so it gets the player only now. */
    private static void exposes(GameTestHelper helper, ServerPlayer player, Mob boss) {
        boss.setTarget(player);
        helper.assertFalse(StaggerBars.stunned(boss), "The engine stopped a mod's boss");
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(WeakStates.isExposed(boss), "No weak state");
                    StaggerMessage view = StaggerBars.view(boss).orElseThrow();
                    helper.assertTrue(
                            view.state() == StaggerMessage.State.LOCKED
                                    && StaggerBars.points(boss) == 0,
                            "Bar not emptied: " + view);
                    helper.assertTrue(view.bossBar().isPresent(), "Not under the boss bar");
                })
                .thenExecute(boss::discard)
                .thenExecuteAfter(
                        2,
                        () -> {
                            helper.assertTrue(StaggerBars.view(boss).isEmpty(), "Bar left");
                            helper.getLevel().getServer().getPlayerList().remove(player);
                        })
                .thenSucceed();
    }

    private static Mob boss(GameTestHelper helper, EntityType<? extends Mob> type, Keyword title) {
        Mob boss = type.create(helper.getLevel());
        Vec3 spot = helper.absoluteVec(new Vec3(3.5, 2, 3.5));
        boss.moveTo(spot.x, spot.y, spot.z, 180, 0);
        boss.setNoAi(true);
        AffixedMobs.assign(boss, Tier.NETHERITE, List.of(title), false);
        helper.getLevel().addFreshEntity(boss);
        return boss;
    }

    private static ServerPlayer player(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
            }
        }
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "stagger-boss"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        player.setOnGround(true);
        return player;
    }
}
