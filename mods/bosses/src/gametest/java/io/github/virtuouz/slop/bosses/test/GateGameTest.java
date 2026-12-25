package io.github.virtuouz.slop.bosses.test;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.scene.SceneDefinition;
import io.github.virtuouz.slop.bosses.scene.SceneRun;
import io.github.virtuouz.slop.bosses.scene.Scenes;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A boss that can't be called before its gate opens. The gate is a test one. */
public final class GateGameTest implements FabricGameTest {
    private static final ResourceLocation CALLED =
            ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "called");

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses", timeoutTicks = 200)
    public void aSceneCantCallItsBossBeforeTheGateOpens(GameTestHelper helper) {
        Scene scene = new Scene(helper, 44);
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "caller"), false);
        ServerPlayer player =
                new ServerPlayer(
                        scene.level.getServer(),
                        scene.level,
                        cookie.gameProfile(),
                        cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        scene.level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        scene.move(player, scene.spot(0, 10));
        SceneDefinition entrance =
                SceneDefinition.CODEC
                        .parse(
                                scene.level
                                        .registryAccess()
                                        .createSerializationContext(JsonOps.INSTANCE),
                                JsonParser.parseString(
                                        """
                                        {"steps": [{"at": 0, "type": "slop_bosses:place_entity",
                                          "entity": "slop_bosses:ondine", "name": "her"}]}
                                        """))
                        .getOrThrow();
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "gated");
        Vec3 origin = scene.spot(0, 0);
        Facts.world(scene.level.getServer()).clear(CALLED);
        channel.outboundMessages().clear();

        Optional<SceneRun> refused = Scenes.play(scene.level, id, entrance, origin);
        channel.runPendingTasks();
        scene.check(refused.isEmpty(), "refused");
        scene.check(
                channel.outboundMessages().stream()
                        .anyMatch(message ->
                                message instanceof ClientboundSystemChatPacket chat
                                        && chat.overlay()
                                        && chat.content()
                                                .getString()
                                                .equals("Something still sleeps in its silk")),
                "the player learns why: " + channel.outboundMessages());

        Facts.world(scene.level.getServer()).record(CALLED);
        SceneRun run = Scenes.play(scene.level, id, entrance, origin).orElseThrow();
        scene.after(
                10,
                () -> {
                    List<Boss> placed =
                            scene.level.getEntitiesOfClass(
                                    Boss.class,
                                    new AABB(scene.floor).inflate(20),
                                    boss -> boss.getType() == Bosses.type("ondine"));
                    scene.check(placed.size() == 1, "called once open: " + placed);
                    Scenes.stop(scene.level, run);
                    placed.forEach(Boss::discard);
                    scene.level.getServer().getPlayerList().remove(player);
                    Facts.world(scene.level.getServer()).clear(CALLED);
                    scene.end();
                });
    }
}
