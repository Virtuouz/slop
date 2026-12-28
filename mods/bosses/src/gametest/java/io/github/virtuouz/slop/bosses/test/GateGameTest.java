package io.github.virtuouz.slop.bosses.test;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.Scenes;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A boss that can't be called before its gate opens, and how the order of the gates reads without
 * Mob Affixes, which isn't here.
 */
public final class GateGameTest implements FabricGameTest {
    private static final ResourceLocation AVELINE_SLAIN = SlopBosses.id("slain/aveline");
    private static final ResourceLocation ONDINE_SLAIN = SlopBosses.id("slain/ondine");
    private static final ResourceLocation DRAGON_SLAIN =
            ResourceLocation.withDefaultNamespace("slain/ender_dragon");

    @GameTest(template = EMPTY_STRUCTURE, batch = "bosses")
    public void withoutMobAffixesTheRestOfTheOrderStillHolds(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Facts world = Facts.world(server);
        world.clear(AVELINE_SLAIN);
        world.clear(ONDINE_SLAIN);
        world.clear(DRAGON_SLAIN);
        helper.assertTrue(open(server, "aveline") && open(server, "ondine"), "nothing to wait for");
        helper.assertTrue(!open(server, "morwenna"), "still after Aveline and Ondine");
        world.record(AVELINE_SLAIN);
        helper.assertTrue(!open(server, "morwenna"), "both of them");
        world.record(ONDINE_SLAIN);
        helper.assertTrue(open(server, "morwenna"), "after both");
        helper.assertTrue(!open(server, "celophane"), "after the dragon");
        world.record(DRAGON_SLAIN);
        helper.assertTrue(open(server, "celophane"), "the dragon is dead");
        world.clear(AVELINE_SLAIN);
        world.clear(ONDINE_SLAIN);
        helper.assertTrue(open(server, "celophane"), "with every step before her skipped");
        world.clear(DRAGON_SLAIN);
        helper.succeed();
    }

    private static boolean open(MinecraftServer server, String boss) {
        return Gates.check(server, Gates.spawnGate(Bosses.type(boss))).open();
    }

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
                                          "entity": "slop_bosses:morwenna", "name": "her"}]}
                                        """))
                        .getOrThrow();
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "gated");
        Vec3 origin = scene.spot(0, 0);
        Facts.world(scene.level.getServer()).clear(AVELINE_SLAIN);
        Facts.world(scene.level.getServer()).clear(ONDINE_SLAIN);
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
                                                .equals(
                                                        "The black sun waits for the ash and the"
                                                                + " dream to die")),
                "the player learns why: " + channel.outboundMessages());

        Facts.world(scene.level.getServer()).record(AVELINE_SLAIN);
        Facts.world(scene.level.getServer()).record(ONDINE_SLAIN);
        SceneRun run = Scenes.play(scene.level, id, entrance, origin).orElseThrow();
        scene.after(
                10,
                () -> {
                    List<Boss> placed =
                            scene.level.getEntitiesOfClass(
                                    Boss.class,
                                    new AABB(scene.floor).inflate(20),
                                    boss -> boss.getType() == Bosses.type("morwenna"));
                    scene.check(placed.size() == 1, "called once open: " + placed);
                    Scenes.stop(scene.level, run);
                    placed.forEach(Boss::discard);
                    scene.level.getServer().getPlayerList().remove(player);
                    Facts.world(scene.level.getServer()).clear(AVELINE_SLAIN);
                    Facts.world(scene.level.getServer()).clear(ONDINE_SLAIN);
                    scene.end();
                });
    }
}
