package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.client.mixin.MultiPlayerGameModeAccessor;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.VanillaAttacks;
import io.github.virtuouz.slop.combat.impl.dual.Dual;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.HitsMessage;
import io.github.virtuouz.slop.combat.impl.net.SwingReply;
import io.github.virtuouz.slop.combat.impl.pose.SwingPose;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The attack key with a weapon: a tap swings a light attack, holding it a heavy one. It plays the
 * swing at once, asks the server for it, and at the hit moment tells the server what was in the
 * way.
 */
final class ClientSwings {
    private final StaminaBar stamina;
    private SwingTimer timer = new SwingTimer();
    private long ticks;
    private int number;
    // The attack to swing as soon as the last one ends, or null.
    @Nullable private Kind wanted;
    // When the press that may still become a heavy attack began, or -1.
    private long heldSince = -1;
    // What the current press of the attack key does: it keeps doing it until released.
    private Press press = Press.NONE;
    @Nullable private Pending pending;
    private int slot = -1;
    // Until when the last swing's hit is still coming, for rolls.
    private long hitDue;
    // The two weapons that the grip was last said to be too weak for.
    @Nullable private List<Item> tooHeavy;

    private enum Kind {
        LIGHT,
        HEAVY
    }

    private enum Press {
        NONE,
        SWING,
        MINE
    }

    /**
     * What the attack key swings.
     *
     * @param pair the two weapons, if it is a pair
     * @param speed the attack speed of its combo
     */
    private record Held(Movesets.Found found, Optional<DualWielding.Pair> pair, double speed) {
        Moveset moveset() {
            return found.moveset();
        }

        Hand hand(int step, boolean heavy) {
            return pair.map(both -> both.hand(step, heavy)).orElse(Hand.MAIN);
        }

        // The pose counts the attacks of one hand, so that each hand's sides alternate.
        int poseStep(int step, boolean heavy) {
            return pair.map(both -> both.handStep(step, heavy)).orElse(step);
        }
    }

    private static final class Pending {
        Held weapon;
        SwingTimer.Swing swing;
        boolean heavy;
        int number;
        int slot;
        long start;
        double length;
    }

    private ClientSwings(StaminaBar stamina) {
        this.stamina = stamina;
    }

    /** Whether the last swing is still running, and so no block can go up. */
    boolean swinging() {
        return !timer.free(ticks, 0);
    }

    static ClientSwings register(StaminaBar stamina) {
        ClientSwings swings = new ClientSwings(stamina);
        ClientPreAttackCallback.EVENT.register(swings::attackKey);
        ClientTickEvents.END_CLIENT_TICK.register(swings::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> swings.reset());
        ClientPlayNetworking.registerGlobalReceiver(
                SwingReply.TYPE, (reply, context) -> swings.answered(reply));
        return swings;
    }

    /** Whether a roll may start now: it waits for a hit that it can't call off any more. */
    boolean mayRoll() {
        return ticks >= hitDue || early();
    }

    /** A roll begins: a swing that is early enough is called off, and nothing is held over. */
    void roll() {
        if (pending != null && early()) {
            pending = null;
            PlayerPoses.cancel(Minecraft.getInstance().player);
            timer.cancel();
            hitDue = 0;
        }
        wanted = null;
        heldSince = -1;
    }

    private boolean early() {
        return pending != null
                && pending.start + pending.swing.attack().hitTick(pending.length) - ticks
                        >= Swings.CANCEL_TICKS;
    }

    private void reset() {
        timer = new SwingTimer();
        wanted = null;
        heldSince = -1;
        press = Press.NONE;
        pending = null;
        slot = -1;
        hitDue = 0;
        tooHeavy = null;
    }

    /** The weapon that the engine swings, or empty where vanilla goes on as ever. */
    private static Optional<Held> weapon(Minecraft client, LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        // A server without the engine can't be sent its messages.
        if (!ClientPlayNetworking.canSend(AttackMessage.TYPE)
                || player.isSpectator()
                || !player.isAlive()
                || player.isHandsBusy()
                || player.isUsingItem()
                || ClientBlocks.isUp()
                || !stack.isItemEnabled(player.level().enabledFeatures())
                || client.hitResult instanceof EntityHitResult hit
                        && VanillaAttacks.atOnce(hit.getEntity())) {
            return Optional.empty();
        }
        Optional<DualWielding.Pair> pair = DualWielding.of(player);
        if (pair.isPresent()) {
            return Optional.of(new Held(pair.get().weapon(), pair, pair.get().speed()));
        }
        double speed = player.getAttributeValue(Attributes.ATTACK_SPEED);
        return Movesets.of(player.level().registryAccess(), stack)
                .map(found -> new Held(found, Optional.empty(), speed));
    }

    /** Why the off hand does nothing, said once for each two weapons. */
    private void hint(Minecraft client, LocalPlayer player) {
        if (!ClientPlayNetworking.canSend(AttackMessage.TYPE) || !Dual.of(player).tooHeavy()) {
            return;
        }
        List<Item> held =
                List.of(player.getMainHandItem().getItem(), player.getOffhandItem().getItem());
        if (!held.equals(tooHeavy)) {
            tooHeavy = held;
            client.gui.setOverlayMessage(Component.translatable("message.slop_combat.grip"), false);
        }
    }

    private boolean attackKey(Minecraft client, LocalPlayer player, int clicks) {
        Optional<Held> weapon = weapon(client, player);
        if (weapon.isEmpty()) {
            press = Press.NONE;
            heldSince = -1;
            return false;
        }
        if (clicks > 0 || press == Press.NONE) {
            // Clicked again before the last press was settled: that one was a tap.
            if (heldSince >= 0) {
                wanted = Kind.LIGHT;
                heldSince = -1;
            }
            press = mines(client, player, weapon.get()) ? Press.MINE : Press.SWING;
            // One click during a swing is remembered and follows it.
            if (clicks > 0 && press == Press.SWING) {
                if (weapon.get().moveset().heavy().isPresent()) {
                    heldSince = ticks;
                } else {
                    wanted = Kind.LIGHT;
                }
            }
        } else if (heldSince >= 0 && mines(client, player, weapon.get())) {
            // The crosshair moved on to a block while holding: they want to mine it.
            press = Press.MINE;
            heldSince = -1;
        }
        return press == Press.SWING;
    }

    private static boolean mines(Minecraft client, LocalPlayer player, Held weapon) {
        return client.hitResult != null
                && client.hitResult.getType() == HitResult.Type.BLOCK
                && Targets.mines(player, weapon.moveset().light().getFirst().shape());
    }

    private void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.isPaused()) {
            return;
        }
        ticks++;
        hint(client, player);
        if (!client.options.keyAttack.isDown()) {
            press = Press.NONE;
        }
        if (slot != player.getInventory().selected) {
            slot = player.getInventory().selected;
            timer.resetCombo();
            wanted = null;
            heldSince = -1;
        }
        if (heldSince >= 0) {
            if (client.screen != null) {
                // Opening a screen lets go of every key, which is no tap.
                heldSince = -1;
            } else if (!client.options.keyAttack.isDown()) {
                wanted = Kind.LIGHT;
                heldSince = -1;
            } else if (ticks - heldSince >= stamina.holdTicks()) {
                wanted = Kind.HEAVY;
                heldSince = -1;
            }
        }
        if (pending != null) {
            hit(client, player, pending);
        }
        if (wanted != null) {
            Optional<Held> weapon = weapon(client, player);
            if (weapon.isEmpty() || client.screen != null) {
                wanted = null;
            } else if (!ClientRolls.rolling() && timer.free(ticks, 0)) {
                Kind kind = wanted;
                wanted = null;
                swing(client, player, weapon.get(), kind == Kind.HEAVY);
            }
        }
        hold(client, player);
    }

    /**
     * Shows the weapon going back from the tick the key goes down: for the light attack that a tap
     * would swing, and further into the heavy attack while the key stays down.
     */
    private void hold(Minecraft client, LocalPlayer player) {
        Optional<Held> weapon =
                heldSince >= 0 || wanted == Kind.HEAVY ? weapon(client, player) : Optional.empty();
        if (weapon.isEmpty()) {
            PlayerPoses.release(player);
            return;
        }
        Held held = weapon.get();
        Moveset moveset = held.moveset();
        double speed = held.speed();
        int step = timer.nextStep(ticks, held.found().id(), moveset);
        Attack light = moveset.light().get(step);
        Attack heavy = stamina.enough(player) ? moveset.heavy().orElse(null) : null;
        PlayerPoses.hold(
                player,
                held.hand(step, false),
                SwingPose.of(
                                light,
                                held.poseStep(step, false),
                                false,
                                SwingTimer.length(light, speed),
                                moveset.twoHanded())
                        .orElse(null),
                held.pair().isPresent() ? Hand.BOTH : Hand.MAIN,
                heavy == null
                        ? null
                        : SwingPose.of(
                                        heavy,
                                        0,
                                        true,
                                        SwingTimer.length(heavy, speed),
                                        moveset.twoHanded())
                                .orElse(null),
                stamina.holdTicks(),
                moveset.twoHanded());
    }

    private void swing(Minecraft client, LocalPlayer player, Held weapon, boolean heavy) {
        // The server decides. This only spares a swing that it is sure to refuse.
        if (heavy && !stamina.enough(player)) {
            stamina.refused(client);
            return;
        }
        double speed = weapon.speed();
        Optional<SwingTimer.Swing> started =
                heavy
                        ? timer.startHeavy(ticks, 0, weapon.moveset(), speed)
                        : timer.start(ticks, 0, weapon.found().id(), weapon.moveset(), speed);
        if (started.isEmpty()) {
            return;
        }
        Pending next = new Pending();
        next.weapon = weapon;
        next.swing = started.get();
        next.heavy = heavy;
        next.number = ++number;
        next.slot = player.getInventory().selected;
        next.start = ticks;
        next.length = started.get().length();
        pending = next;
        Hand hand = weapon.hand(next.swing.step(), heavy);
        PlayerPoses.swing(
                player,
                hand,
                next.swing.attack(),
                weapon.poseStep(next.swing.step(), heavy),
                heavy,
                next.length,
                weapon.moveset().twoHanded());
        hitDue = ticks + next.swing.attack().hitTick(next.length);
        // The server has to know which item is held before it hears of the swing.
        ((MultiPlayerGameModeAccessor) client.gameMode).slop_combat$sendCarriedItem();
        ClientPlayNetworking.send(
                new AttackMessage(next.number, heavy ? AttackMessage.HEAVY : AttackMessage.LIGHT));
        // A heavy attack winds up: the weapon dips now and the arm swings at the hit.
        if (!heavy) {
            player.swing(arm(hand));
        }
        // Lowers the weapon and runs the crosshair's indicator, as after a vanilla attack.
        player.resetAttackStrengthTicker();
    }

    private static InteractionHand arm(Hand hand) {
        return hand == Hand.OFF ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private void hit(Minecraft client, LocalPlayer player, Pending swing) {
        if (swing.slot != player.getInventory().selected || !player.isAlive()) {
            pending = null;
            return;
        }
        if (ticks - swing.start < swing.swing.attack().hitTick(swing.length)) {
            return;
        }
        pending = null;
        if (swing.heavy) {
            player.swing(InteractionHand.MAIN_HAND);
        }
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
        // Sent for a whiff too: the server holds a roll back until it has heard of the hit.
        ClientPlayNetworking.send(new HitsMessage(swing.number, ids.stream().toList()));
    }

    private void answered(SwingReply reply) {
        if (reply.tired()) {
            stamina.refused(Minecraft.getInstance());
        }
        if (pending == null || pending.number != reply.number()) {
            return;
        }
        if (!reply.accepted()) {
            // The server isn't swinging, so there is no long heavy swing to wait out.
            if (pending.heavy) {
                timer = new SwingTimer();
            }
            pending = null;
            PlayerPoses.cancel(Minecraft.getInstance().player);
            hitDue = 0;
            return;
        }
        // The server's combo and speed count, for instance right after switching weapons.
        timer.correct(reply.step(), reply.length() - pending.length);
        pending.length = reply.length();
        hitDue = pending.start + pending.swing.attack().hitTick(pending.length);
        var light = pending.weapon.moveset().light();
        pending.swing =
                new SwingTimer.Swing(
                        reply.step(),
                        pending.heavy
                                ? pending.swing.attack()
                                : light.get(reply.step() % light.size()),
                        reply.length());
        PlayerPoses.correct(
                Minecraft.getInstance().player,
                pending.weapon.hand(reply.step(), pending.heavy),
                pending.swing.attack(),
                pending.weapon.poseStep(reply.step(), pending.heavy),
                pending.heavy,
                reply.length(),
                pending.weapon.moveset().twoHanded());
    }
}
