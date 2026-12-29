package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.client.fx.FxBones;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

/** Two pivots on the same path for the fire and plume comparison in film/fire.shots. */
final class FireShots {
    private static String path = "";
    private static int tick;

    private FireShots() {}

    static boolean run(String line) {
        if (!line.startsWith("fire_path ")) return false;
        path = line.substring(10);
        tick = 0;
        return true;
    }

    static void tick(Player player) {
        if (path.isEmpty()) return;
        int t = tick++;
        float x = 0, y = 0, z = 0;
        switch (path) {
            case "pass" -> {
                x = (t - 17) * .82F;
                z = (t - 17) * .19F;
            }
            case "arc" -> {
                x = (t - 19) * .36F;
                y = 1.1F - .009F * (t - 19) * (t - 19);
            }
            case "torch" -> y = -.6F;
            case "circle" -> {
                x = 2.3F * (float) Math.cos(t * .25);
                y = 1.2F * (float) Math.sin(t * .25);
                z = 1.3F * (float) Math.sin(t * .25);
            }
            case "stop" -> x = 3 + Math.min(0, t - 19) * .58F;
            case "turn" -> {
                x = 3 - Math.abs(t - 19) * .48F;
                y = Math.clamp((t - 19) * .14F, -1, 1);
            }
            default -> throw new IllegalArgumentException(path);
        }
        for (int i = 0; i < 2; i++) {
            FxBones.put(
                    player,
                    i == 0 ? "fire" : "plume",
                    new Matrix4f()
                            .translation(
                                    x - (float) player.getX(),
                                    -54 - (float) player.getY() + y + (i == 0 ? 2 : -2),
                                    z - (float) player.getZ()));
        }
    }
}
