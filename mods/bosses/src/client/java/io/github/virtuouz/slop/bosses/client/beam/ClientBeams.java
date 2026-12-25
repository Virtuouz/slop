package io.github.virtuouz.slop.bosses.client.beam;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.beam.BeamDefinition;
import io.github.virtuouz.slop.bosses.beam.BeamMessages;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.beam.BeamSource;
import io.github.virtuouz.slop.bosses.client.Shake;
import io.github.virtuouz.slop.bosses.sky.SkyPane;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** The beams this player sees. The server says where they are; here they are shown and heard. */
public final class ClientBeams {
    private static final Map<UUID, ClientBeam> BEAMS = new LinkedHashMap<>();
    // A sound that should have started longer ago than this isn't played.
    private static final int SOUND_LATE = 10;
    // Time the ground's warning may take in a tick.
    private static final long WORK_NANOS = 4_000_000;

    private ClientBeams() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                BeamMessages.Start.TYPE, (message, context) -> start(message));
        ClientPlayNetworking.registerGlobalReceiver(
                BeamMessages.Move.TYPE,
                (message, context) -> {
                    ClientBeam beam = BEAMS.get(message.run());
                    if (beam != null) {
                        // One tick of difference is the message's own way here.
                        if (Math.abs(beam.age - message.age()) > 2) {
                            beam.age = message.age();
                        }
                        beam.shape.moveStart(message.start());
                        if (!message.aims().isEmpty() && message.from() <= beam.shape.known()) {
                            beam.shape.aim(message.from(), message.aims());
                        }
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                BeamMessages.Stop.TYPE, (message, context) -> BEAMS.remove(message.run()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> BEAMS.clear());
        ClientTickEvents.END_CLIENT_TICK.register(ClientBeams::tick);
        WorldRenderEvents.LAST.register(context -> {
            if (!BEAMS.isEmpty()) {
                BeamRenderer.render(context, BEAMS.values());
            }
        });
    }

    /** The beam that falls through this break in the sky, if there is one. */
    public static Optional<SkyLight> through(SkyPane pane, float partialTick) {
        if (pane.center().isPresent() || BEAMS.isEmpty()) {
            return Optional.empty();
        }
        Vec3 toward = BeamSource.sky(pane.yaw(), pane.elevation()).start();
        return BEAMS.values().stream()
                .filter(beam -> beam.shape.sky().filter(s -> s.dot(toward) > 0.999).isPresent())
                .map(beam -> beam.light(partialTick))
                .findFirst();
    }

    private static void start(BeamMessages.Start message) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var definition = BeamDefinition.CODEC.parse(ops, message.definition());
        if (definition.isError()) {
            SlopBosses.LOGGER.error(
                    "Can't show a beam: {}", definition.error().orElseThrow().message());
            return;
        }
        BEAMS.put(message.run(), new ClientBeam(level, definition.getOrThrow(), message));
    }

    private static void tick(Minecraft game) {
        if (BEAMS.isEmpty() || game.isPaused() || game.player == null) {
            return;
        }
        BEAMS.values().removeIf(beam -> beam.level != game.level || beam.age >= beam.clock.end());
        for (ClientBeam beam : BEAMS.values()) {
            // Until its first warning is whole, more: nothing matters as much then.
            long nanos = beam.warned() ? WORK_NANOS : WORK_NANOS * 5 / 2;
            beam.ground(game.player.position(), nanos / BEAMS.size());
            hear(game, beam);
            beam.age++;
        }
    }

    private static void hear(Minecraft game, ClientBeam beam) {
        var names = beam.definition.sounds();
        var clock = beam.clock;
        int age = beam.age;
        // What is heard comes from the nearest point of the line.
        Vec3 ears = game.player.position();
        Vec3 from = beam.shape.start();
        Vec3 way = beam.shape.end(beam.shape.aimAt(age - clock.column())).subtract(from);
        double along = Math.clamp(ears.subtract(from).dot(way) / way.lengthSqr(), 0, 1);
        Vec3 near = from.add(way.scale(along));

        // Out of the sky it has no place: it is heard from over there.
        if (beam.shape.sky().isPresent()) {
            from = game.player.getEyePosition().add(beam.shape.sky().get().scale(24));
        }
        if (age == 0) {
            play(game, names.charge(), from, 8, 0.6F);
        } else if (clock.silence() > 70 && age == clock.silence() - 60) {
            play(game, names.charge(), from, 8, 1);
        } else if (age >= clock.silence()
                && age < clock.silence() + SOUND_LATE
                && !beam.hushed
                && clock.line() > clock.silence()) {
            beam.hushed = true;
            // Everything goes quiet.
            if (ears.distanceTo(near) < 128) {
                game.getSoundManager().stop();
            }
        }
        if (age >= clock.line() && age < clock.line() + SOUND_LATE && !beam.lined) {
            beam.lined = true;
            play(game, names.line(), near, 8, 1.6F);
        }
        if (age >= clock.column() && age < clock.column() + SOUND_LATE && !beam.roared) {
            beam.roared = true;
            play(game, names.column(), near, 10, 0.5F);
            play(
                    game,
                    ResourceLocation.withDefaultNamespace("entity.generic.explode"),
                    near,
                    8,
                    0.5F);
        }
        if (beam.phase(0) == BeamPhase.COLUMN) {
            if ((age - clock.column()) % 30 == 15) {
                play(game, names.column(), near, 8, 0.7F);
            }
            float strength = (float) Math.clamp(1 - ears.distanceTo(near) / 80, 0, 1);
            Shake.start(0.7F * strength, 6);
        }
    }

    private static void play(
            Minecraft game, ResourceLocation sound, Vec3 at, float volume, float pitch) {
        game.getSoundManager()
                .play(
                        new SimpleSoundInstance(
                                SoundEvent.createVariableRangeEvent(sound),
                                SoundSource.HOSTILE,
                                volume,
                                pitch,
                                RandomSource.create(),
                                at.x,
                                at.y,
                                at.z));
    }
}
