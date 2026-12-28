package io.github.virtuouz.slop.bosses.client.move;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A move that a boss does or did a moment ago, as one player's game draws it. */
final class Played {
    /** Where a move began: a place in the world, turned the way its blows go. */
    record Stand(Vec3 at, float yaw) {
        /** From the model's units to the world, as somebody at this place sees it. */
        Matrix4f from(Vec3 eye, float units) {
            return new Matrix4f()
                    .translate(
                            (float) (at.x - eye.x),
                            (float) (at.y - eye.y),
                            (float) (at.z - eye.z))
                    .rotateY((180 - yaw) * Mth.DEG_TO_RAD)
                    .scale(1 / units);
        }
    }

    final ResourceLocation move;
    final int action;
    final MoveScene scene;
    final MoveClip clip;
    Stand stand;
    // Ticks on the boss's own clock, see BossMoves.
    double start;
    // When the next one began or it ended, or never yet.
    double end = Double.MAX_VALUE;
    // How long the body takes to get out of the last move into this one.
    double takes;
    // How many turns the blade had made before.
    float turned;
    // How much of its sounds was heard.
    double heard = -1;
    // Where the feet stood as the body began to pass into this move, and out of it. The right first.
    @Nullable Vec3[] entered;
    @Nullable Vec3[] left;

    Played(ResourceLocation move, int action, MoveScene scene, MoveClip clip, Stand stand) {
        this.move = move;
        this.action = action;
        this.scene = scene;
        this.clip = clip;
        this.stand = stand;
    }

    boolean isOver() {
        return end < Double.MAX_VALUE;
    }

    /** How far she has stepped at a tick, in the model's units. */
    Vector3f stepped(double tick) {
        return new Vector3f(
                MoveScene.at(scene.step(), 1, tick), 0, MoveScene.at(scene.step(), 2, tick));
    }
}
