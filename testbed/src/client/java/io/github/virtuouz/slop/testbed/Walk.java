package io.github.virtuouz.slop.testbed;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Has a mob walk by itself, on its own legs and at its own speed. One moved with {@code tp} stands
 * still for the game, and no walk is shown. The mob is the one with the tag {@code walker}.
 *
 * <p>{@code walk <x> <y> <z> <speed>} sends it there, with 1 for its usual speed. {@code hunt} has
 * it go for whatever has the tag {@code target}. {@code halt} ends both.
 */
final class Walk {
    // Its other wishes, such as to stroll about, would lead it elsewhere.
    private static final int AGAIN_TICKS = 5;

    @Nullable private static Vec3 goal;
    private static double speed;
    private static int age;
    // For the camera, which only knows what the server tells the client.
    private static volatile int walker = -1;

    private Walk() {}

    static boolean run(MinecraftServer server, String line) {
        String[] parts = line.split(" ");
        switch (parts[0]) {
            case "walk" ->
                    server.execute(() -> {
                        goal =
                                new Vec3(
                                        Double.parseDouble(parts[1]),
                                        Double.parseDouble(parts[2]),
                                        Double.parseDouble(parts[3]));
                        speed = Double.parseDouble(parts[4]);
                        age = 0;
                    });
            case "hunt" ->
                    server.execute(() -> {
                        goal = null;
                        if (tagged(server, "walker") instanceof Mob mob
                                && tagged(server, "target") instanceof LivingEntity target) {
                            mob.setTarget(target);
                        }
                    });
            case "halt" ->
                    server.execute(() -> {
                        goal = null;
                        if (tagged(server, "walker") instanceof Mob mob) {
                            mob.setTarget(null);
                            mob.getNavigation().stop();
                        }
                    });
            default -> {
                return false;
            }
        }
        return true;
    }

    /** On the server's thread, each tick. */
    static void tick(MinecraftServer server) {
        Entity found = tagged(server, "walker");
        walker = found == null ? -1 : found.getId();
        if (goal != null && age++ % AGAIN_TICKS == 0 && found instanceof Mob mob) {
            mob.getNavigation().moveTo(goal.x, goal.y, goal.z, speed);
        }
    }

    /** Where the mob is drawn, or null without one. */
    @Nullable
    static Vec3 at(Minecraft game) {
        Entity mob = game.level == null ? null : game.level.getEntity(walker);
        return mob == null
                ? null
                : mob.getPosition(game.getTimer().getGameTimeDeltaPartialTick(false));
    }

    @Nullable
    private static Entity tagged(MinecraftServer server, String tag) {
        ServerLevel level = server.overworld();
        for (Entity entity : level.getAllEntities()) {
            if (entity.getTags().contains(tag) && entity.isAlive()) {
                return entity;
            }
        }
        return null;
    }
}
