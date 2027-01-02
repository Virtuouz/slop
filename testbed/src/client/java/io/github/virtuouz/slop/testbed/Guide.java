package io.github.virtuouz.slop.testbed;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Walks and looks like a person, for films through the player's eyes. {@code look <tag> [up]} turns
 * to the nearest creature with this tag and follows it with the eyes. {@code look <tag> <up> close}
 * follows even at melee distance. {@code go <tag> <near> [up]} walks there too, and stops when it
 * is so many blocks away. {@code face <yaw> <pitch>} looks into a direction, {@code face there} to
 * where the last one was, and {@code let go} stops all of it. {@code plain <range> [skip]} puts the
 * player on the most even open land within so many blocks of the start, or on the next best. {@code
 * until still <tag>} holds the script until the nearest one with this tag has stopped or is gone.
 */
final class Guide {
    private static final Logger LOGGER = LoggerFactory.getLogger("guide");
    @Nullable private static String tag;
    private static double near = -1;
    private static double up = 1.2;
    private static boolean close;
    private static boolean walks;
    private static boolean climbs;
    @Nullable private static Vec3 target;
    private static float targetYaw;
    private static float yaw;
    private static float seen;
    private static float pitch;
    private static boolean turns;
    private static double last;
    private static int ticks;
    @Nullable private static String stillOf;
    @Nullable private static Vec3 stood;
    private static int still;
    private static int waited;

    private Guide() {}

    /** Whether the step was one of this class's. */
    static boolean run(String line) {
        String[] parts = line.split(" ");
        switch (parts[0]) {
            case "look" -> {
                close = parts.length > 3 && parts[3].equals("close");
                tag = parts[1];
                near = -1;
                up = parts.length > 2 ? Double.parseDouble(parts[2]) : 1.2;
            }
            case "go" -> {
                close = false;
                tag = parts[1];
                near = Double.parseDouble(parts[2]);
                up = parts.length > 3 ? Double.parseDouble(parts[3]) : 1.2;
            }
            case "face" -> {
                close = false;
                tag = null;
                target = null;
                yaw = parts[1].equals("there") ? seen : Float.parseFloat(parts[1]);
                pitch = parts[1].equals("there") ? 2 : Float.parseFloat(parts[2]);
            }
            case "let" -> tag = null;
            case "until" -> {
                stillOf = parts[2];
                still = 0;
                waited = 0;
                return true;
            }
            case "plain" -> {
                int range = Integer.parseInt(parts[1]);
                int skip = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
                var server = Minecraft.getInstance().getSingleplayerServer();
                server.execute(() -> plain(server, range, skip));
                return true;
            }
            default -> {
                return false;
            }
        }
        turns = !parts[0].equals("let");
        return true;
    }

    /** Whether the script has to wait. */
    static boolean busy() {
        return stillOf != null;
    }

    private static void waits(Minecraft game, MinecraftServer server) {
        Entity nearest = null;
        for (var entity : server.overworld().getAllEntities())
            if (entity.getTags().contains(stillOf)
                    && (nearest == null
                            || entity.distanceToSqr(game.player)
                                    < nearest.distanceToSqr(game.player))) nearest = entity;
        boolean moves =
                nearest != null && stood != null && nearest.position().distanceToSqr(stood) > 1e-6;
        stood = nearest == null ? null : nearest.position();
        still = moves ? 0 : still + 1;
        if (still > 6 || ++waited > 8000) {
            LOGGER.info("waited {} ticks for {} at {}", waited, stillOf, stood);
            stillOf = null;
        }
    }

    static void tick(Minecraft game) {
        ticks++;
        var server = game.getSingleplayerServer();
        if (server == null || game.player == null) return;
        if (busy()) waits(game, server);
        Vec3 found = null;
        if (tag != null)
            for (var level : server.getAllLevels())
                if (level.dimension() == game.player.level().dimension())
                    for (var entity : level.getAllEntities())
                        if (entity.getTags().contains(tag)
                                && (found == null
                                        || entity.distanceToSqr(game.player)
                                                < found.distanceToSqr(game.player.position()))) {
                            found = entity.position();
                            targetYaw = entity.getYRot();
                        }
        target = found;
        // While the script waits, nothing is filmed, so whoever fell into a hole may catch up.
        if (busy()
                && found != null
                && near >= 0
                && found.distanceTo(game.player.position()) > near + 5) {
            var to = found;
            server.execute(() ->
                    server.getPlayerList().getPlayers().getFirst().teleportTo(to.x, to.y, to.z));
        }
        boolean walk =
                target != null
                        && near >= 0
                        && target.subtract(game.player.position()).horizontalDistance() > near;
        if (walk || walks) game.options.keyUp.setDown(walk);
        // Up a step, as anybody would.
        boolean climb = walk && game.player.horizontalCollision && game.player.onGround();
        if (climb || climbs) game.options.keyJump.setDown(climb);
        climbs = climb;
        walks = walk;
    }

    /** Between the ticks, or the view would jerk. */
    static void frame(Minecraft game) {
        double now = ticks + game.getTimer().getGameTimeDeltaPartialTick(false);
        double passed = Mth.clamp(now - last, 0, 2);
        last = now;
        if (!turns || game.player == null) return;
        if (target != null) {
            var way = target.add(0, up, 0).subtract(game.player.getEyePosition());
            // Beside it there is no direction any more, so look where it goes.
            yaw =
                    way.horizontalDistance() > (close ? .1 : 1.2)
                            ? (float) Math.toDegrees(Math.atan2(-way.x, way.z))
                            : targetYaw;
            seen = yaw;
            pitch =
                    way.horizontalDistance() > 2
                            ? (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()))
                            : pitch * 0.98F;
        }
        float share = (float) (1 - Math.exp(-passed * (close ? .38 : .16)));
        game.player.setYRot(
                game.player.getYRot() + Mth.wrapDegrees(yaw - game.player.getYRot()) * share);
        game.player.setXRot(game.player.getXRot() + (pitch - game.player.getXRot()) * share);
    }

    private record Spot(int x, int z, double rough) {}

    /** Asks the generator for heights, so that no land has to be made for it. */
    private static void plain(MinecraftServer server, int range, int skip) {
        var level = server.overworld();
        var source = level.getChunkSource();
        var spots = new ArrayList<Spot>();
        for (int x = -range; x <= range; x += 64)
            for (int z = -range; z <= range; z += 64) {
                int low = 999;
                int high = -999;
                for (int dx = -48; dx <= 48 && high - low < 9; dx += 24)
                    for (int dz = -48; dz <= 48; dz += 24) {
                        int y =
                                source.getGenerator()
                                        .getBaseHeight(
                                                x + dx,
                                                z + dz,
                                                Heightmap.Types.OCEAN_FLOOR_WG,
                                                level,
                                                source.randomState());
                        low = Math.min(low, y);
                        high = Math.max(high, y);
                        if (!level.getUncachedNoiseBiome((x + dx) >> 2, y >> 2, (z + dz) >> 2)
                                .is(Biomes.PLAINS)) high = low + 99;
                    }
                if (low > level.getSeaLevel() && high - low < 9)
                    spots.add(new Spot(x, z, high - low));
            }
        spots.sort(Comparator.comparingDouble(Spot::rough));
        LOGGER.info("plain: {}", spots.stream().limit(12).toList());
        if (spots.size() <= skip) return;
        var spot = spots.get(skip);
        level.getChunk(spot.x >> 4, spot.z >> 4);
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, spot.x, spot.z);
        server.getPlayerList().getPlayers().getFirst().teleportTo(spot.x + 0.5, y, spot.z + 0.5);
    }
}
