package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.titles.api.BarInfo;
import io.github.virtuouz.slop.titles.impl.net.BarMessage;
import io.github.virtuouz.slop.titles.impl.net.ShowMessage;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Notches of a boss bar stand where the fight's phases begin, also after a server changes them. */
public final class TitlesBossGameTest implements FabricGameTest {
    private static final Path CONFIG =
            FabricLoader.getInstance().getConfigDir().resolve("slop_bosses.json");

    @GameTest(template = EMPTY_STRUCTURE, batch = "titles_boss", timeoutTicks = 200)
    public void notchesFollowTheFight(GameTestHelper helper) throws IOException {
        ServerLevel level = helper.getLevel();
        String usual = Files.readString(CONFIG);
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "titles-boss"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel sent = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.connection.handleCustomPayload(
                new ServerboundCustomPayloadPacket(
                        new RegistrationPayload(
                                RegistrationPayload.REGISTER,
                                List.of(BarMessage.TYPE.id(), ShowMessage.TYPE.id()))));
        player.setGameMode(GameType.CREATIVE);
        Vec3 spot = helper.absoluteVec(new Vec3(3.5, 2, 3.5));
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);

        Boss boss = Bosses.type("aveline").create(level);
        boss.setNoAi(true);
        boss.moveTo(spot.x, spot.y, spot.z + 3, 180, 0);
        level.addFreshEntity(boss);

        List<Float> before =
                boss.settings().phaseHealth().stream().map(Double::floatValue).toList();
        helper.startSequence()
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        !before.isEmpty() && before.equals(notches(sent)),
                                        "Expected " + before + ", got " + notches(sent)))
                .thenExecute(() -> phases(usual, 0.8, 0.5, 0.1))
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        List.of(0.8F, 0.5F, 0.1F).equals(notches(sent)),
                                        "Not changed: " + notches(sent)))
                .thenExecute(
                        () -> {
                            write(usual);
                            boss.discard();
                            level.getServer().getPlayerList().remove(player);
                        })
                .thenSucceed();
    }

    /** Those of the last message. */
    private static List<Float> notches(EmbeddedChannel sent) {
        sent.flush();
        sent.runPendingTasks();
        return sent.outboundMessages().stream()
                .filter(ClientboundCustomPayloadPacket.class::isInstance)
                .map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
                .filter(BarMessage.class::isInstance)
                .map(message -> ((BarMessage) message).info())
                .reduce((first, last) -> last)
                .map(BarInfo::notches)
                .orElse(List.of());
    }

    private static void phases(String config, double... starts) {
        JsonObject changed = JsonParser.parseString(config).getAsJsonObject();
        JsonArray shares = new JsonArray();
        for (double start : starts) {
            shares.add(start);
        }
        changed.getAsJsonObject("bosses").getAsJsonObject("aveline").add("phase_health", shares);
        write(changed.toString());
    }

    private static void write(String config) {
        try {
            Files.writeString(CONFIG, config);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ConfigFile.all().stream()
                .filter(file -> file.modId().equals("slop_bosses"))
                .forEach(ConfigFile::load);
    }
}
