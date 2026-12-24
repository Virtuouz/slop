package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.client.mixin.MultiPlayerGameModeAccessor;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.VanillaAttacks;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.HitsMessage;
import io.github.virtuouz.slop.combat.impl.net.SwingReply;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The attack key with a weapon: plays the swing at once, asks the server for it, and at the hit
 * moment tells the server what was in the way.
 */
final class ClientSwings {
    private SwingTimer timer = new SwingTimer();
    private long ticks;
    private int number;
    private boolean wanted;
    // What the current press of the attack key does: it keeps doing it until released.
    private Press press = Press.NONE;
    @Nullable private Pending pending;
    private int slot = -1;

    private enum Press {
        NONE,
        SWING,
        MINE
    }

    private static final class Pending {
        Movesets.Found weapon;
        SwingTimer.Swing swing;
        int number;
        int slot;
        long start;
        double length;
    }

    static void register() {
        ClientSwings swings = new ClientSwings();
        ClientPreAttackCallback.EVENT.register(swings::attackKey);
        ClientTickEvents.END_CLIENT_TICK.register(swings::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> swings.reset());
        ClientPlayNetworking.registerGlobalReceiver(
                SwingReply.TYPE, (reply, context) -> swings.answered(reply));
    }

    private void reset() {
        timer = new SwingTimer();
        wanted = false;
        press = Press.NONE;
        pending = null;
        slot = -1;
    }

    /** The weapon that the engine swings, or empty where vanilla goes on as ever. */
    private static Optional<Movesets.Found> weapon(Minecraft client, LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        // A server without the engine can't be sent its messages.
        if (!ClientPlayNetworking.canSend(AttackMessage.TYPE)
                || player.isSpectator()
                || !player.isAlive()
                || player.isHandsBusy()
                || player.isUsingItem()
                || !stack.isItemEnabled(player.level().enabledFeatures())
                || client.hitResult instanceof EntityHitResult hit
                        && VanillaAttacks.atOnce(hit.getEntity())) {
            return Optional.empty();
        }
        return Movesets.of(player.level().registryAccess(), stack);
    }

    private boolean attackKey(Minecraft client, LocalPlayer player, int clicks) {
        Optional<Movesets.Found> weapon = weapon(client, player);
        if (weapon.isEmpty()) {
            press = Press.NONE;
            return false;
        }
        if (clicks > 0 || press == Press.NONE) {
            boolean block =
                    client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK;
            press =
                    block
                                    && Targets.mines(
                                            player,
                                            weapon.get().moveset().light().getFirst().shape())
                            ? Press.MINE
                            : Press.SWING;
            // One click during a swing is remembered and follows it.
            wanted |= clicks > 0 && press == Press.SWING;
        }
        return press == Press.SWING;
    }

    private void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.isPaused()) {
            return;
        }
        ticks++;
        if (!client.options.keyAttack.isDown()) {
            press = Press.NONE;
        }
        if (slot != player.getInventory().selected) {
            slot = player.getInventory().selected;
            timer.resetCombo();
            wanted = false;
        }
        if (pending != null) {
            hit(client, player, pending);
        }
        if (wanted) {
            Optional<Movesets.Found> weapon = weapon(client, player);
            if (weapon.isEmpty() || client.screen != null) {
                wanted = false;
            } else if (timer.free(ticks, 0)) {
                wanted = false;
                swing(client, player, weapon.get());
            }
        }
    }

    private void swing(Minecraft client, LocalPlayer player, Movesets.Found weapon) {
        Optional<SwingTimer.Swing> started =
                timer.start(
                        ticks,
                        0,
                        weapon.id(),
                        weapon.moveset(),
                        player.getAttributeValue(Attributes.ATTACK_SPEED));
        if (started.isEmpty()) {
            return;
        }
        Pending next = new Pending();
        next.weapon = weapon;
        next.swing = started.get();
        next.number = ++number;
        next.slot = player.getInventory().selected;
        next.start = ticks;
        next.length = started.get().length();
        pending = next;
        // The server has to know which item is held before it hears of the swing.
        ((MultiPlayerGameModeAccessor) client.gameMode).slop_combat$sendCarriedItem();
        ClientPlayNetworking.send(new AttackMessage(next.number, AttackMessage.LIGHT));
        player.swing(InteractionHand.MAIN_HAND);
        // Lowers the weapon and runs the crosshair's indicator, as after a vanilla attack.
        player.resetAttackStrengthTicker();
    }

    private void hit(Minecraft client, LocalPlayer player, Pending swing) {
        if (swing.slot != player.getInventory().selected || !player.isAlive()) {
            pending = null;
            return;
        }
        if (ticks - swing.start < Math.floor(swing.swing.attack().hitAt() * swing.length)) {
            return;
        }
        pending = null;
        Set<Integer> ids = new LinkedHashSet<>();
        if (client.hitResult instanceof EntityHitResult aimed) {
            ids.add(aimed.getEntity().getId());
        }
        for (Entity target :
                Targets.in(player, Targets.reaching(player, swing.swing.attack().shape()))) {
            if (ids.size() >= HitsMessage.MOST) {
                break;
            }
            ids.add(target.getId());
        }
        if (!ids.isEmpty()) {
            ClientPlayNetworking.send(new HitsMessage(swing.number, ids.stream().toList()));
        }
    }

    private void answered(SwingReply reply) {
        if (pending == null || pending.number != reply.number()) {
            return;
        }
        if (!reply.accepted()) {
            pending = null;
            return;
        }
        // The server's combo and speed count, for instance right after switching weapons.
        timer.correct(reply.step(), reply.length() - pending.length);
        pending.length = reply.length();
        var light = pending.weapon.moveset().light();
        pending.swing =
                new SwingTimer.Swing(
                        reply.step(), light.get(reply.step() % light.size()), reply.length());
    }
}
