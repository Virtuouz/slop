package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.move.travel.Prediction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Turns this player's view with a move that turns to an enemy it passed ({@code face} in a node).
 * It adds what the move turned in the last tick to the look, a part with every picture, so nothing
 * jumps between two of them. The mouse is never read or held back: what it turns comes on top. Only
 * the view goes by {@code turn_look}. What the move itself does is the same with it off.
 */
public final class LookTurn {
    // What the tick that just ended turned, and how much of it the look has got so far.
    private static double turned;
    private static double given;
    private static boolean turning;
    @Nullable private static LocalPlayer body;

    private LookTurn() {}

    /**
     * Whether a move turns this player's look now. Whatever else turns it, such as a camera that
     * locks on to an enemy, waits meanwhile.
     */
    public static boolean turns() {
        return turning;
    }

    /** A tick of the game is over. */
    static void tick(@Nullable LocalPlayer player, @Nullable Prediction own) {
        if (player != body) {
            body = player;
            turned = 0;
            given = 0;
            turning = false;
        }
        if (player == null || own == null) {
            return;
        }
        give(player, turned - given);
        turned = ClientSettings.get().turnLook() ? own.faced() : 0;
        given = 0;
        turning = ClientSettings.get().turnLook() && (turned != 0 || own.faces());
    }

    /**
     * Before a picture is drawn.
     *
     * @param partial how much of the running tick is over
     */
    public static void frame(float partial) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player == body && turned != given) {
            double by = turned * Math.clamp(partial, 0, 1);
            give(player, by - given);
            given = by;
        }
    }

    private static void give(LocalPlayer player, double degrees) {
        if (degrees != 0) {
            // Both, as the mouse does it: the game draws between the two.
            player.setYRot(player.getYRot() + (float) degrees);
            player.yRotO += (float) degrees;
        }
    }
}
