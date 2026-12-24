package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.net.StaggerMessage;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * A boss of Mob Affixes with a bar registered through the core, the way that mod will do it: a size
 * by its tier, none during its weak state, and its own boss bar.
 */
public final class StaggerBossGameTest implements FabricGameTest {
    private static final String MARK = "slop_testbed_stagger";

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBossOfMobAffixesHasItsOwnBar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AtomicInteger full = new AtomicInteger();
        ServerBossEvent bossBar =
                new ServerBossEvent(
                        Component.literal("Boss"),
                        BossEvent.BossBarColor.RED,
                        BossEvent.BossBarOverlay.PROGRESS);
        Stagger.register(
                ResourceLocation.fromNamespaceAndPath("slop_testbed_test", "boss"),
                mob ->
                        !mob.getTags().contains(MARK)
                                ? null
                                : new StaggerTarget() {
                                    @Override
                                    public double capacity(Mob boss) {
                                        return WeakStates.isExposed(boss) ? 0 : 150;
                                    }

                                    @Override
                                    public void onFull(Mob boss) {
                                        full.incrementAndGet();
                                    }

                                    @Override
                                    public ServerBossEvent bossBar(Mob boss) {
                                        return bossBar;
                                    }
                                });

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

        Mob boss = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 3.5));
        boss.setNoAi(true);
        boss.addTag(MARK);
        AffixedMobs.assign(
                boss, Tier.NETHERITE, List.of(Keywords.get("gravelord").orElseThrow()), false);
        Behaviors.load(boss);
        bossBar.addPlayer(player);

        for (int i = 0; i < 12; i++) {
            Stagger.add(boss, player, 15);
        }
        helper.assertTrue(full.get() == 1, "Full " + full.get());
        helper.assertFalse(StaggerBars.stunned(boss), "The engine stopped a mod's boss");
        StaggerMessage view = StaggerBars.view(boss).orElseThrow();
        helper.assertTrue(
                view.state() == StaggerMessage.State.FULL
                        && view.bossBar().orElseThrow().equals(bossBar.getId()),
                "Shown " + view);
        helper.runAfterDelay(
                2,
                () -> {
                    boss.discard();
                    helper.runAfterDelay(
                            2,
                            () -> {
                                helper.assertTrue(StaggerBars.view(boss).isEmpty(), "Bar left");
                                bossBar.removeAllPlayers();
                                level.getServer().getPlayerList().remove(player);
                                helper.succeed();
                            });
                });
    }
}
