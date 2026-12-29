package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * How a journey looks, to others and to the traveler. Register one in {@link JourneyPictures} under
 * the name its {@code Trip} gives.
 */
public interface JourneyPicture {
    /** Whether the player isn't seen at this moment, such as before they have come out. */
    default boolean hides(Showing now) {
        return false;
    }

    /** Whether they hold what is in their hands. */
    default boolean holds(Showing now) {
        return true;
    }

    /** Moves the body, after everything else has. */
    default void pose(Showing now, PlayerModel<?> model) {}

    /** Draws over the body, which is posed. */
    default void over(
            Showing now,
            AbstractClientPlayer player,
            PlayerModel<?> model,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {}

    /** Draws the traveler's own arms. Returns false to leave them to the game. */
    default boolean arms(
            Showing now,
            AbstractClientPlayer player,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        return false;
    }

    /** What lies over the traveler's own view, below hearts and hotbar. */
    default void veil(Showing now, GuiGraphics graphics) {}

    /** How wide the traveler sees, where 1 is as always. */
    default float view(Showing now) {
        return 1;
    }

    /**
     * Draws what flies around in the world.
     *
     * @param stack where the eye is the middle
     * @param own whether it is the player's own journey, seen with their own eyes
     */
    default void around(
            Showing now,
            PoseStack stack,
            VertexConsumer out,
            Vector3f right,
            Vector3f up,
            boolean own,
            int light) {}

    /** How far below its place the body is drawn, in blocks. */
    default float sinks(Showing now, Vec3 at) {
        return 0;
    }

    /** How far the traveler's own eyes sink, in blocks. */
    default float lowers(Showing now, float eyeHeight) {
        return 0;
    }

    /**
     * Draws what lies on the ground, with pictures of its own.
     *
     * @param stack where the traveler stands is the middle
     */
    default void surface(Showing now, PoseStack stack, MultiBufferSource buffers, Vec3 eye) {}

    /** How much stronger the fire burns that it is about. */
    default float flare(Showing now) {
        return 0;
    }

    /** How long it goes on after the end, in ticks. */
    default int lasts(Showing now) {
        return 0;
    }

    /** It is over, however it ended. */
    default void close(Showing now) {}
}
