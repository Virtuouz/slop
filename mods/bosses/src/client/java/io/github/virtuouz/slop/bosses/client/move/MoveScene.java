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
 *     is (x, z). Where the light gathers at the blade, as after a blow that sticks, also how much
 * @param step when, and how far the body has stepped: x, z
 * @param starts when the blade starts from a standstill
 * @param breaks where the floor breaks
 * @param furrows where it tears open: lines of x, z, when, half the width
 * @param stones what flies off it: x, z, when, speed right, up and back, size
 * @param sounds what is heard when
 * @param loose what there is to see of a weapon that no hand is on: when, and then the columns that
 *     {@link Loose} names
 */
public record MoveScene(
        float[][] rows,
        float[][] step,
        float[] starts,
        Break[] breaks,
        float[][][] furrows,
        float[][] stones,
        Sound[] sounds,
        Limb[] limbs,
        float[][] loose) {
    /** Of {@link #loose}, in the order of its columns. */
    enum Loose {
        /** How hard the claw pulls at the strands between it and the weapon, from 0 to 1. */
        PULL,
        /** How far the circle of light has come apart, from 0 to 1. */
        UNWINDS,
        /** No strand of light is longer than this, in turns, or 0 for less than one circle. */
        OPEN,
        /** How far the light flies apart, from 0 to 1. */
        FRAYS,
        /** How clearly the floor shows where it will come down, from 0 to 1. */
        MARK,
        /** Which way it is dragged over the floor, if it is: x, z. */
        WAY_X,
        WAY_Z,
        /** Light is gone after so many ticks, or 0 for the usual time. */
        LIFE
    }

    /**
     * @param until when the last sparks fly from it
     * @param force 1 for the longest cracks
     * @param foot x, z
     */
    public record Break(float at, float until, float force, float[] foot) {}

    public record Sound(float at, String sound) {}

    /**
     * What else of the body leaves light, such as the points of a claw.
     *
     * @param edge how wide it is
     * @param point what of the bone leaves it, in the model's units, or null for its pivot
     * @param rows four a tick: when, how long the light is (in turns), how bright, and how many
     *     turns it has made
     */
    public record Limb(
            String bone,
            ScytheLight.Edge edge,
            float @Nullable [] point,
            float[] starts,
            float[][] rows) {
        float since(double tick) {
            return MoveScene.since(starts, tick);
        }
    }

    private static final Map<ResourceLocation, MoveScene> READ = new HashMap<>();
    private static final MoveScene NONE =
            new MoveScene(
                    new float[][] {new float[7]},
                    new float[][] {new float[3]},
                    new float[0],
                    new Break[0],
                    new float[0][][],
                    new float[0][],
                    new Sound[0],
                    new Limb[0],
                    new float[0][]);

    /** After a reload of the resources they are read anew. */
    static void forget() {
        READ.clear();
    }

    public static MoveScene of(ResourceLocation move) {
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
                        or(scene.sounds, NONE.sounds),
                        or(scene.limbs, NONE.limbs),
                        or(scene.loose, NONE.loose));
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

    float loose(Loose what, double tick) {
        return loose.length == 0 ? 0 : at(loose, what.ordinal() + 1, tick);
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

    /** From 0 to 1: how much of the light has run into where the blade struck. */
    float gathered(double tick) {
        int row = 0;
        while (row < rows.length - 1 && rows[row][0] < tick) {
            row++;
        }
        return rows[row].length > 7 ? rows[row][7] : 0.02F;
    }

    /** How long ago the blade started from a standstill, or 0 if it hasn't yet. */
    float since(double tick) {
        return since(starts, tick);
    }

    private static float since(float[] starts, double tick) {
        float since = 0;
        for (float start : starts) {
            if (tick > start) {
                since = (float) tick - start;
            }
        }
        return since;
    }
}
