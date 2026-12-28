package io.github.virtuouz.slop.bosses.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.world.phys.Vec3;

/** Every boss, the command, who may join, and the mod on its own. */
public final class SetupGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void everyBossArrivesFightsAndDrops(GameTestHelper helper) {
        Scene scene = new Scene(helper, 80);
        ServerPlayer player = scene.player(0, 22);
        List<Boss> bosses =
                Bosses.kinds().stream().map(kind -> scene.still(kind.name(), 0, 0)).toList();
        double slowest =
                Bosses.kinds().stream()
                        .mapToDouble(kind -> kind.settings().arrivalSeconds())
                        .max()
                        .orElse(0);
        scene.after(
                (int) (slowest * 20) + 5,
                () -> {
                    for (Boss boss : bosses) {
                        BossKind kind = boss.kind();
                        String name = kind.name();
                        scene.check(!boss.isArriving() && boss.bossBar() != null, name);
                        scene.check(
                                boss.getType().is(ConventionalEntityTypeTags.BOSSES),
                                name + " is not in c:bosses");
                        scene.check(boss.parts().size() == kind.parts().size(), name + "'s parts");
                        scene.near(
                                boss.getMaxHealth(),
                                Math.min(boss.settings().health(), 1024),
                                0,
                                name + "'s health");
                        boss.invulnerableTime = 0;
                        boss.hurt(scene.level.damageSources().playerAttack(player), 1_000_000);
                        scene.check(boss.isDeadOrDying(), name + " lives");
                        scene.check(!scene.drops(boss).isEmpty(), name + " drops nothing");
                        scene.drops(boss).forEach(drop -> drop.discard());
                    }
                    scene.end();
                });
    }

    /** The game's own one in twenty would hold and swing everything the wrong way round. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void noBossIsLeftHanded(GameTestHelper helper) {
        for (BossKind kind : Bosses.kinds()) {
            Boss boss = Bosses.type(kind.name()).create(helper.getLevel());
            boss.setLeftHanded(true);
            helper.assertFalse(boss.isLeftHanded(), kind.name() + " is left-handed");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void operatorsCanSummonThem(GameTestHelper helper) {
        Scene scene = new Scene(helper, 81);
        MinecraftServer server = helper.getLevel().getServer();
        Vec3 at = scene.spot(0.5, 0.5);
        var source =
                server.createCommandSourceStack()
                        .withLevel(scene.level)
                        .withPosition(at)
                        .withSuppressedOutput();
        server.getCommands().performPrefixedCommand(source, "slop_bosses spawn frater");
        List<Boss> found =
                scene.level.getEntitiesOfClass(
                        Boss.class, net.minecraft.world.phys.AABB.ofSize(at, 4, 4, 4));
        found.forEach(scene::keep);
        scene.check(found.size() == 1, "Summoned: " + found);
        Boss boss = found.getFirst();
        scene.check(boss.isArriving(), "It arrives");
        server.getCommands().performPrefixedCommand(source, "slop_bosses look mirror");
        scene.check(boss.look().equals("mirror"), "The look");
        server.getCommands().performPrefixedCommand(source, "slop_bosses stage 2");
        scene.check(boss.stage() == 2, "The stage");
        server.getCommands().performPrefixedCommand(source, "slop_bosses play gesture true");
        scene.check(boss.loop().equals("gesture"), "The animation");
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playerWithoutTheModIsToldWhatToInstall(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        // A connection that never said which mod messages it can receive, like a vanilla game.
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        var handler =
                new ServerConfigurationPacketListenerImpl(
                        server,
                        connection,
                        CommonListenerCookie.createInitial(
                                new GameProfile(UUID.randomUUID(), "vanilla"), false));

        ServerConfigurationConnectionEvents.CONFIGURE
                .invoker()
                .onSendConfiguration(handler, server);

        Object sent = channel.readOutbound();
        helper.assertTrue(
                sent instanceof ClientboundDisconnectPacket, "Expected a disconnect, got " + sent);
        String reason = ((ClientboundDisconnectPacket) sent).reason().getString();
        helper.assertTrue(reason.contains("Install Slop Bosses"), "Unclear message: " + reason);
        helper.succeed();
    }

    /** These tests run with no other Slop mod, so everything above works without one. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void worksWithoutOtherSlopMods(GameTestHelper helper) {
        Set<String> slop =
                FabricLoader.getInstance().getAllMods().stream()
                        .map(mod -> mod.getMetadata().getId())
                        .filter(id -> id.startsWith("slop"))
                        .collect(Collectors.toSet());
        helper.assertTrue(
                slop.equals(Set.of("slop_core", "slop_bosses", "slop_bosses_test")),
                "Also here: " + slop);
        helper.assertTrue(!CombatSignals.isActive(), "No combat engine");
        helper.succeed();
    }
}
