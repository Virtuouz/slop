package io.github.virtuouz.slop.graves.client;

import io.github.virtuouz.slop.graves.impl.Aim;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/** The use button on a grave. */
public final class Opening {
    private static boolean pressed;

    private Opening() {}

    static void tick(Minecraft client) {
        pressed &= client.options.keyUse.isDown();
    }

    /**
     * Whether a grave took the click. Only one for each press: if the grave still stands because
     * the inventory is full, holding the button raises the shield as usual.
     */
    public static boolean use(Minecraft client) {
        if (pressed || client.player == null || client.gameMode == null || client.level == null) {
            return false;
        }
        Entity grave = aimedAt(client, client.hitResult);
        if (grave == null) {
            return false;
        }
        pressed = true;
        client.gameMode.interact(client.player, grave, InteractionHand.MAIN_HAND);
        client.player.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    private static @Nullable Entity aimedAt(Minecraft client, @Nullable HitResult hit) {
        Entity nearest = null;
        double distance = Double.MAX_VALUE;
        for (SeenGraves.Seen seen : SeenGraves.standing()) {
            Entity grave = client.level.getEntity(seen.told().entity());
            if (!seen.told().opens() || grave == null || hit == null) {
                continue;
            }
            double away = Aim.at(client.player, grave.position(), hit).orElse(Double.MAX_VALUE);
            if (away < distance) {
                nearest = grave;
                distance = away;
            }
        }
        return nearest;
    }
}
