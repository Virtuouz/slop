package io.github.virtuouz.slop.armor.client;

import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.impl.trim.TargetMessage;
import io.github.virtuouz.slop.armor.impl.trim.Wayfinder;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Where the player's own compass points while a trim guides it. */
public final class TrimCompass {
    private static GlobalPos target;

    private TrimCompass() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                TargetMessage.TYPE, (message, context) -> target = message.target().orElse(null));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> target = null);
    }

    /** Whether the trim guides this one. Sneaking shows the way to spawn as always. */
    public static boolean guides(ItemStack stack, Entity holder) {
        return holder instanceof LocalPlayer player
                && Wayfinder.isCompass(stack)
                && !player.isShiftKeyDown()
                && Trims.rule(player, Wayfinder.class).isPresent();
    }

    /** Null spins the needle. */
    @Nullable
    public static GlobalPos target() {
        return target;
    }
}
