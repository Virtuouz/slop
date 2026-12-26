package io.github.virtuouz.slop.downed.api;

import io.github.virtuouz.slop.downed.impl.Downs;
import io.github.virtuouz.slop.downed.impl.Ways;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Bringing players down and up again. All of it on the server thread. Whether somebody is down can
 * be asked without this mod: {@code Downed.is} in the core.
 */
public final class GettingUp {
    private GettingUp() {}

    /**
     * Gets somebody up now. Everything that gets players up ends here.
     *
     * @param cause what did it, for {@link DownedEvents}
     * @param helper who did it, the same player if they did it themselves or nobody did
     * @param health how much of their health they have then, above 0 up to 1
     * @return false if they aren't down, or a listener of {@link DownedEvents#ALLOW_UP} said no
     */
    public static boolean now(
            ServerPlayer down, ResourceLocation cause, ServerPlayer helper, float health) {
        return Downs.rise(down, cause, helper, health);
    }

    /**
     * Adds a way that takes time or costs something. Call it once, while the mod starts. Then call
     * {@link #goOn} from whatever sets it off, such as the use of an item.
     *
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, Way way) {
        Ways.register(id, way);
    }

    /**
     * Somebody goes on with a way. Call it again at least every {@value Downs#PATIENCE} ticks: it
     * is broken off when the calls stop. A way that takes no time is done at once.
     *
     * @param with what they hold for it, or an empty stack
     * @return whether it is possible now
     */
    public static boolean goOn(
            ServerPlayer down, ResourceLocation way, ServerPlayer helper, ItemStack with) {
        return Downs.goOn(down, way, helper, with);
    }

    /** Breaks off what gets this player up now, if anything does. */
    public static void breakOff(ServerPlayer down) {
        Downs.breakOff(down);
    }

    /**
     * How long somebody who is down has left, in seconds, if nothing hits them. 0 if they aren't.
     */
    public static double secondsLeft(ServerPlayer down) {
        return Downs.secondsLeft(down);
    }
}
