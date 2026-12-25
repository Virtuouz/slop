package io.github.virtuouz.slop.core.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.github.virtuouz.slop.core.impl.effect.EffectsPayload;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Drawings: what goes to whom, and when. Each in a batch of its own, as all players see them. */
public final class EffectsGameTest implements FabricGameTest {
    /** A player of whose packets the particles can be read back. */
    private static final class Watcher {
        final ServerPlayer player;
        private final EmbeddedChannel channel;

        Watcher(GameTestHelper helper, boolean withTheCore) {
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new GameProfile(UUID.randomUUID(), "watcher"), false);
            player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            ClientInformation.createDefault());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            if (withTheCore) {
                player.connection.handleCustomPayload(
                        new ServerboundCustomPayloadPacket(
                                new RegistrationPayload(
                                        RegistrationPayload.REGISTER,
                                        List.of(EffectsPayload.TYPE.id()))));
            }
            player.setGameMode(GameType.CREATIVE);
            player.setNoGravity(true);
            Vec3 at = helper.absoluteVec(new Vec3(0, 2, 0));
            player.teleportTo(at.x, at.y, at.z);
            take();
        }

        /** The drawings and the game's particle packets since the last call. */
        List<Object> take() {
            channel.runPendingTasks();
            List<Object> taken = new ArrayList<>();
            Object sent;
            while ((sent = channel.readOutbound()) != null) {
                see(sent, taken);
            }
            return taken;
        }

        private static void see(Object sent, List<Object> into) {
            if (sent instanceof ClientboundBundlePacket bundle) {
                bundle.subPackets().forEach(packet -> see(packet, into));
            } else if (sent instanceof ClientboundLevelParticlesPacket particles) {
                into.add(particles);
            } else if (sent instanceof ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof EffectsPayload effects) {
                into.add(effects);
            }
        }

        void leave(GameTestHelper helper) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    private static List<EffectsPayload.Drawing> drawings(List<Object> taken) {
        return taken.stream()
                .filter(EffectsPayload.class::isInstance)
                .flatMap(payload -> ((EffectsPayload) payload).drawings().stream())
                .toList();
    }

    private static List<ClientboundLevelParticlesPacket> packets(List<Object> taken) {
        return taken.stream()
                .filter(ClientboundLevelParticlesPacket.class::isInstance)
                .map(ClientboundLevelParticlesPacket.class::cast)
                .toList();
    }

    // Set by a test and drawn by a handler that registered after the core's own.
    private static Runnable late;

    static {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (late != null) {
                late.run();
                late = null;
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "effects_late")
    public void whatIsDrawnAtTheEndOfATickGoesOutInIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Watcher watcher = new Watcher(helper, true);
        int[] drawnIn = {-1};
        helper.runAfterDelay(
                2,
                () -> {
                    watcher.take();
                    late =
                            () -> {
                                drawnIn[0] = level.getServer().getTickCount();
                                Effects.dot(level, ParticleTypes.FLAME, watcher.player.position());
                            };
                });
        // Game tests run inside the tick, before its end handlers. So what is there one tick
        // after the drawing was asked for went out in the very tick it was drawn in.
        helper.runAfterDelay(
                3,
                () -> {
                    List<Object> taken = watcher.take();
                    helper.assertTrue(
                            drawnIn[0] == level.getServer().getTickCount() - 1,
                            "drawn in " + drawnIn[0] + ", now " + level.getServer().getTickCount());
                    helper.assertTrue(taken.size() == 1, "sent " + taken.size());
                    watcher.leave(helper);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "effects_one")
    public void allOfATickGoesInOneMessageWithWhatIsNear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Watcher watcher = new Watcher(helper, true);
        Vec3 here = watcher.player.position();
        Vec3 off = here.add(48, 0, 0);
        helper.runAfterDelay(
                2,
                () -> {
                    watcher.take();
                    for (int i = 0; i < 100; i++) {
                        Effects.dot(level, ParticleTypes.FLAME, here.add(i * 0.1, 0, 0));
                    }
                    Effects.ring(level, ParticleTypes.FLAME, here, 3, 0.5, 24);
                    Effects.dot(level, ParticleTypes.FLAME, off);
                    Effects.warn(level, ParticleTypes.SOUL, new Shape.Dot(off));
                });
        helper.runAfterDelay(
                4,
                () -> {
                    List<Object> taken = watcher.take();
                    helper.assertTrue(taken.size() == 1, "sent " + taken.size());
                    List<EffectsPayload.Drawing> drawings = drawings(taken);
                    // The far decoration is left out; the far warning isn't.
                    helper.assertTrue(drawings.size() == 102, "drawings " + drawings.size());
                    helper.assertTrue(drawings.get(101).warning(), "the far warning");
                    watcher.leave(helper);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "effects_vanilla")
    public void withoutTheCoreAFewPacketsKeepEveryWarning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Watcher watcher = new Watcher(helper, false);
        Vec3 here = watcher.player.position();
        helper.runAfterDelay(
                2,
                () -> {
                    watcher.take();
                    for (int i = 0; i < 50; i++) {
                        Effects.dot(level, ParticleTypes.FLAME, here);
                    }
                    Effects.warn(
                            level, ParticleTypes.SOUL, new Shape.Arc(here, 40, 0, Math.PI * 2, 64));
                    for (int i = 0; i < 24; i++) {
                        double angle = Math.PI * 2 * i / 24;
                        Vec3 at = here.add(Math.cos(angle) * 3, 0, Math.sin(angle) * 3);
                        Effects.warn(level, ParticleTypes.SMOKE, new Shape.Dot(at));
                    }
                });
        helper.runAfterDelay(
                4,
                () -> {
                    List<ClientboundLevelParticlesPacket> packets = packets(watcher.take());
                    long decoration =
                            packets.stream()
                                    .filter(p -> p.getParticle() == ParticleTypes.FLAME)
                                    .count();
                    var ring =
                            packets.stream()
                                    .filter(p -> p.getParticle() == ParticleTypes.SOUL)
                                    .toList();
                    var dots =
                            packets.stream()
                                    .filter(p -> p.getParticle() == ParticleTypes.SMOKE)
                                    .toList();
                    helper.assertTrue(packets.size() <= 17, "packets " + packets.size());
                    helper.assertTrue(decoration == 0, "decoration goes first: " + decoration);
                    helper.assertTrue(
                            ring.size() >= 8 && dots.size() >= 8, ring.size() + " " + dots.size());
                    // All round the ring, and shown though it is farther than particles usually
                    // are.
                    helper.assertTrue(
                            ring.stream().anyMatch(p -> p.getX() > here.x + 20)
                                    && ring.stream().anyMatch(p -> p.getX() < here.x - 20)
                                    && ring.stream().anyMatch(p -> p.getZ() > here.z + 20)
                                    && ring.stream().anyMatch(p -> p.getZ() < here.z - 20),
                            "not all round");
                    helper.assertTrue(
                            ring.stream()
                                    .allMatch(ClientboundLevelParticlesPacket::isOverrideLimiter),
                            "the far ring is forced");
                    helper.assertTrue(
                            dots.stream()
                                    .noneMatch(ClientboundLevelParticlesPacket::isOverrideLimiter),
                            "near ones are as the game's");
                    watcher.leave(helper);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "effects_codec")
    public void aMessageReadsBackAndRefusesTooMuch(GameTestHelper helper) {
        Vec3 origin = new Vec3(100, 64, -100);
        List<EffectsPayload.Drawing> drawings =
                List.of(
                        new EffectsPayload.Drawing(
                                ParticleTypes.FLAME, new Shape.Dot(origin.add(1, 2, 3)), false),
                        new EffectsPayload.Drawing(
                                ParticleTypes.SOUL,
                                new Shape.Line(origin, origin.add(4, 0, 0), 0.5),
                                true),
                        new EffectsPayload.Drawing(
                                ParticleTypes.FLAME,
                                new Shape.Cloud(origin, 7, new Vec3(1, 0.5, 1), 0.25),
                                false),
                        new EffectsPayload.Drawing(
                                ParticleTypes.SOUL,
                                new Shape.Fling(origin, new Vec3(0, 1, 0)),
                                false),
                        new EffectsPayload.Drawing(
                                ParticleTypes.SOUL, new Shape.Arc(origin, 2, 1, 3, 12), false));
        RegistryFriendlyByteBuf buf =
                new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        EffectsPayload.CODEC.encode(buf, new EffectsPayload(origin, drawings));
        EffectsPayload read = EffectsPayload.CODEC.decode(buf);
        helper.assertTrue(read.drawings().equals(drawings), "read " + read.drawings());

        // Endless shapes are cut short, and too many of them are refused.
        Shape endless = new Shape.Line(origin, origin.add(1e9, 0, 0), 1e-6);
        helper.assertTrue(endless.size() == Shape.MOST_PARTICLES, "size " + endless.size());
        List<EffectsPayload.Drawing> flood = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            flood.add(new EffectsPayload.Drawing(ParticleTypes.FLAME, endless, false));
        }
        EffectsPayload.CODEC.encode(buf, new EffectsPayload(origin, flood));
        try {
            EffectsPayload.CODEC.decode(buf);
            helper.fail("took it");
        } catch (DecoderException refused) {
            helper.succeed();
        }
    }
}
