package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.LoggerFactory;

/** The shots stand drives its fake player and the drawing from one script clock. */
final class Flight {
    @Nullable private static Flight active;
    private final FlightTrack track;
    private final Vec3 mark;
    private final FlightDrawing drawing;
    private int tick;

    // Only touched in the ordered server tasks.
    private final Set<Integer> hit = new HashSet<>();
    private boolean invisible;
    private boolean floating;
    private double last;

    private Flight(FlightTrack track, Vec3 mark) {
        this.track = track;
        this.mark = mark;
        drawing = new FlightDrawing(track);
    }

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (active != null) active.drawing.draw(context, active.mark, active.frame());
        });
    }

    static boolean run(MinecraftServer server, Map<String, ServerPlayer> friends, String line) {
        if (!line.startsWith("flight ")) return false;
        String[] parts = line.split(" ");
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(
                        "slop_testbed", "flight/" + parts[2] + ".json");
        try (var reader =
                Minecraft.getInstance()
                        .getResourceManager()
                        .getResourceOrThrow(id)
                        .openAsReader()) {
            var flight =
                    new Flight(
                            new Gson().fromJson(reader, FlightTrack.class),
                            new Vec3(
                                    Double.parseDouble(parts[3]),
                                    Double.parseDouble(parts[4]),
                                    Double.parseDouble(parts[5])));
            active = flight;
            server.execute(() -> flight.begin(friends.get(parts[1])));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return true;
    }

    private ServerPlayer player;

    private void begin(ServerPlayer actor) {
        player = actor;
        invisible = player.isInvisible();
        floating = player.isNoGravity();
        player.setNoGravity(true);
        player.setInvisible(true);
        move(0);
    }

    static void tick(MinecraftServer server) {
        Flight flight = active;
        if (flight == null) return;
        double f = ++flight.tick * flight.track.fps() / 20;
        if (f > flight.track.end()) active = null;
        server.execute(() -> flight.move(f));
    }

    private void move(double f) {
        var actor = track.actor(Math.min(f, track.end()));
        Vec3 feet = mark.add(actor.feet());
        player.setPos(feet.x, feet.y, feet.z);
        player.setYRot((float) -actor.yaw());
        player.setYBodyRot(player.getYRot());
        player.setYHeadRot(player.getYRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        if (f > track.end()) {
            player.setInvisible(invisible);
            player.setNoGravity(floating);
        }
        // Subdivide fast rotations. Only the luminous hook cuts, once per victim per throw.
        for (double at = last; at < f; at += .05) {
            if (!track.released(at)) continue;
            var weapon = track.weapon(at);
            Vec3 center = weapon.grip().add(mark);
            for (var target :
                    player.level().getEntities(player, new AABB(center, center).inflate(2.4))) {
                if (target instanceof LivingEntity living
                        && !hit.contains(living.getId())
                        && weapon.cuts(living.getBoundingBox().move(mark.scale(-1)))) {
                    hit.add(living.getId());
                    boolean hurt = living.hurt(player.damageSources().playerAttack(player), 4);
                    LoggerFactory.getLogger("flight")
                            .info("Hook contact at frame {}, damage {}", at, hurt);
                }
            }
        }
        last = f;
    }

    private double frame() {
        return Math.min(
                track.end(),
                (tick + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))
                        * track.fps()
                        / 20);
    }

    @Nullable
    static Film.View view() {
        Flight flight = active;
        if (flight == null || flight.track.lens().length == 0) return null;
        double f = flight.frame();
        double[] c = FlightTrack.sample(flight.track.lens(), f);
        Vec3 center = flight.track.position(f);
        Vec3 at =
                flight.mark.add(
                        center.x + c[4], c[1] + Math.tan(Math.toRadians(c[2])) * c[0], center.z);
        Vec3 eye =
                flight.mark
                        .add(center.x + c[4], c[1], center.z)
                        .add(new Vec3(0, 0, c[0]).yRot(FlightTrack.rad(c[3])));
        return new Film.View(eye, at);
    }
}
