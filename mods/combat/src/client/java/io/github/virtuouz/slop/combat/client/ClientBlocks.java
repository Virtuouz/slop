package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.client.move.ClientTrace;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.net.BlockMessage;
import io.github.virtuouz.slop.combat.impl.net.GuardMessage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The guard key acts first. Ordinary use still lets vanilla open doors, trade, strip logs or use
 * the off hand before trying a weapon block.
 */
public final class ClientBlocks {
    @Nullable private static StaminaBar bar;
    @Nullable private static ClientSwings swings;
    private static final KeyMapping GUARD =
            new KeyMapping("key.slop_combat.guard", -1, "key.categories.slop_combat");
    private static boolean up;
    private static int number;
    private static int slot;
    private static ItemStack weapon = ItemStack.EMPTY;
    // How long the guard stays broken.
    private static int broken;

    private ClientBlocks() {}

    static void register(StaminaBar stamina) {
        bar = stamina;
        KeyBindingHelper.registerKeyBinding(GUARD);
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

    /** The dedicated key never opens the door under the crosshair. */
    public static void beforeUse(Minecraft client) {
        LocalPlayer player = client.player;
        if (!GUARD.consumeClick()
                || player == null
                || player.isUsingItem()
                || player.isSpectator()
                || Knockdown.active(player)
                || player.isHandsBusy()
                || !ClientPlayNetworking.canSend(BlockMessage.TYPE)) return;
        for (InteractionHand hand : InteractionHand.values()) {
            if (Blocks.isShield(player.getItemInHand(hand))) {
                client.gameMode.useItem(player, hand);
                return;
            }
        }
        raise(client);
    }

    public static boolean holdingShield(LocalPlayer player) {
        return GUARD.isDown() && Blocks.isShield(player.getUseItem());
    }

    public static void shield(LocalPlayer player) {
        if (Blocks.isShield(player.getUseItem())
                && ClientPlayNetworking.canSend(BlockMessage.TYPE)) {
            lower();
            swings.guard(player);
        }
    }

    /** A click of the use key that nothing else took. */
    public static void raise(Minecraft client) {
        LocalPlayer player = client.player;
        if (up
                || broken > 0
                || player == null
                || !(client.options.keyUse.isDown() || GUARD.isDown())
                || client.gameMode.isDestroying()
                || !ClientPlayNetworking.canSend(BlockMessage.TYPE)
                || player.isSpectator()
                || Knockdown.active(player)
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
        if (Live.on()) ClientTrace.input(player, Kind.KEY, "guard_up", number + 1, 0, 0, "");
        swings.guard(player);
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
        if (!(client.options.keyUse.isDown() || GUARD.isDown())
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
            if (Live.on() && Minecraft.getInstance().player != null)
                ClientTrace.input(
                        Minecraft.getInstance().player, Kind.SEND, "guard_down", number, 0, 0, "");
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
