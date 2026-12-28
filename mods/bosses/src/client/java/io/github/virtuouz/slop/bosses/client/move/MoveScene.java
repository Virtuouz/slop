package io.github.virtuouz.slop.bosses.client.move;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * What is seen and heard of a move besides the body: {@code assets/<pack>/move/<move>.json},
 * written by {@code art/scripts/aveline_fight/bake.mjs}. Ticks from the start of the move, and the
 * model's own units, 16 to a block before it is drawn larger, from where the move began, x to the
 * right and z backwards.
 *
 * @param rows four a tick: when, how long the light is that the blade leaves (in turns), how
 *     bright, how hard it bites the floor, how many turns it has made, and where its lowest point
 *     is (x, z)
 * @param step when, and how far the body has stepped: x, z
 * @param starts when the blade starts from a standstill
 * @param breaks where the floor breaks
 * @param furrows where it tears open: lines of x, z, when, half the width
 * @param stones what flies off it: x, z, when, speed right, up and back, size
 * @param sounds what is heard when
 */
public record MoveScene(
        float[][] rows,
        float[][] step,
        float[] starts,
        Break[] breaks,
        float[][][] furrows,
        float[][] stones,
        Sound[] sounds) {
    /**
     * @param until when the last sparks fly from it
     * @param force 1 for the longest cracks
     * @param foot x, z
     */
    public record Break(float at, float until, float force, float[] foot) {}

    public record Sound(float at, String sound) {}

    private static final Map<ResourceLocation, MoveScene> READ = new HashMap<>();
    private static final MoveScene NONE =
            new MoveScene(
                    new float[][] {new float[7]},
                    new float[][] {new float[3]},
                    new float[0],
                    new Break[0],
                    new float[0][][],
                    new float[0][],
                    new Sound[0]);

    /** After a reload of the resources they are read anew. */
    static void forget() {
        READ.clear();
    }

    static MoveScene of(ResourceLocation move) {
        return READ.computeIfAbsent(move, MoveScene::read);
    }

    private static MoveScene read(ResourceLocation move) {
        ResourceLocation file = move.withPath(path -> "move/" + path + ".json");
        try (var in =
                Minecraft.getInstance()
                        .getResourceManager()
                        .getResourceOrThrow(file)
                        .openAsReader()) {
            return read(in);
        } catch (IOException | JsonParseException e) {
            SlopBosses.LOGGER.warn("{} can't be read: {}", file, e.getMessage());
            return NONE;
        }
    }

    static MoveScene read(Reader in) {
        MoveScene scene = new Gson().fromJson(in, MoveScene.class);
            return scene == null || scene.rows == null || scene.step == null
                    ? NONE
                    : new MoveScene(
                            scene.rows,
                            scene.step,
                            or(scene.starts, NONE.starts),
                            or(scene.breaks, NONE.breaks),
                            or(scene.furrows, NONE.furrows),
                            or(scene.stones, NONE.stones),
                            or(scene.sounds, NONE.sounds));
    }

    private static <T> T or(@Nullable T given, T none) {
        return given == null ? none : given;
    }

    /** Column {@code i} at a tick, between the rows around it. */
    static float at(float[][] rows, int i, double tick) {
        int low = 0;
        int high = rows.length - 1;
        if (tick <= rows[0][0]) {
            return rows[0][i];
        }
        if (tick >= rows[high][0]) {
            return rows[high][i];
        }
        while (high - low > 1) {
            int middle = (low + high) >>> 1;
            if (rows[middle][0] <= tick) {
                low = middle;
            } else {
                high = middle;
            }
        }
        double part = (tick - rows[low][0]) / (rows[high][0] - rows[low][0]);
        return (float) (rows[low][i] + (rows[high][i] - rows[low][i]) * part);
    }

    float tail(double tick) {
        return at(rows, 1, tick);
    }

    float heat(double tick) {
        return at(rows, 2, tick);
    }

    float bite(double tick) {
        return at(rows, 3, tick);
    }

    float turned(double tick) {
        return at(rows, 4, tick);
    }

    /** How long ago the blade started from a standstill, or 0 if it hasn't yet. */
    float since(double tick) {
        float since = 0;
        for (float start : starts) {
            if (tick > start) {
                since = (float) tick - start;
            }
        }
        return since;
    }
}
