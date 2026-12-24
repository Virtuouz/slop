package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.net.BlockMessage;
import io.github.virtuouz.slop.combat.impl.net.GuardMessage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The use key with a weapon. The block goes up only where the click would do nothing else: vanilla
 * first gets to open the door, trade, strip the log, or use what the off hand holds.
 */
public final class ClientBlocks {
    @Nullable private static StaminaBar bar;
    @Nullable private static ClientSwings swings;
    private static boolean up;
    private static int number;
    private static int slot;
    private static ItemStack weapon = ItemStack.EMPTY;
    // How long the guard stays broken.
    private static int broken;

    private ClientBlocks() {}

    static void register(StaminaBar stamina) {
        bar = stamina;
        // No swinging and no mining from behind a raised weapon.
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> up);
        ClientTickEvents.END_CLIENT_TICK.register(ClientBlocks::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            up = false;
            broken = 0;
        });
        ClientPlayNetworking.registerGlobalReceiver(
                GuardMessage.TYPE, (message, context) -> down(message));
    }

    static void follow(ClientSwings following) {
        swings = following;
    }

    public static boolean isUp() {
        return up;
    }

    /** Whether this is a shield that has to wait for a roll to end. */
    public static boolean shieldWaits(ItemStack stack) {
        return ClientRolls.rolling() && Blocks.isShield(stack);
    }

    /** A click of the use key that nothing else took. */
    public static void raise(Minecraft client) {
        LocalPlayer player = client.player;
        if (up
                || broken > 0
                || player == null
                || swings.swinging()
                || ClientRolls.rolling()
                || !client.options.keyUse.isDown()
                || client.gameMode.isDestroying()
                || !ClientPlayNetworking.canSend(BlockMessage.TYPE)
                || player.isSpectator()
                || player.isHandsBusy()
                || player.isUsingItem()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        var moveset =
                DualWielding.of(player)
                        .map(DualWielding.Pair::weapon)
                        .or(() -> Movesets.of(player.level().registryAccess(), stack))
                        .map(Movesets.Found::moveset)
                        .filter(found -> found.block().isPresent());
        if (moveset.isEmpty()) {
            return;
        }
        boolean twoHanded = moveset.get().twoHanded();
        up = true;
        slot = player.getInventory().selected;
        weapon = stack;
        PlayerPoses.guard(player, PlayerPoses.Guarding.UP, twoHanded);
        ClientPlayNetworking.send(new BlockMessage(++number, true));
    }

    private static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.isPaused()) {
            return;
        }
        if (broken > 0) {
            broken--;
        }
        if (!up) {
            return;
        }
        if (!client.options.keyUse.isDown()
                || client.screen != null
                || !player.isAlive()
                || player.isUsingItem()
                || player.getInventory().selected != slot
                || player.getMainHandItem().getItem() != weapon.getItem()) {
            lower();
            return;
        }
        player.setSprinting(false);
    }

    /** Puts a weapon's block down, if one is up. */
    static void lower() {
        if (up) {
            down();
            ClientPlayNetworking.send(new BlockMessage(number, false));
        }
    }

    private static void down(GuardMessage message) {
        if (message.brokenTicks() > 0) {
            broken = message.brokenTicks();
            bar.refused(Minecraft.getInstance());
        }
        if (message.number() == number) {
            down();
        }
    }

    private static void down() {
        up = false;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            PlayerPoses.guard(player, PlayerPoses.Guarding.DOWN, false);
        }
    }
}
