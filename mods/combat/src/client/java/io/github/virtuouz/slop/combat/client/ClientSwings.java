package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.mixin.MultiPlayerGameModeAccessor;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.move.ClientTrace;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.VanillaAttacks;
import io.github.virtuouz.slop.combat.impl.clip.Readying;
import io.github.virtuouz.slop.combat.impl.dual.Dual;
import io.github.virtuouz.slop.combat.impl.dual.Grip;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.net.AttackMessage;
import io.github.virtuouz.slop.combat.impl.net.HitsMessage;
import io.github.virtuouz.slop.combat.impl.net.HoldMessage;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage;
import io.github.virtuouz.slop.combat.impl.net.SwingReply;
import java.util.ArrayList;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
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
    private int confirmed;
    private AttackKey key = new AttackKey();
    // The swing whose hit is still to come, or null.
    @Nullable private Pending pending;
    // The last swing, also after its hit.
    @Nullable private Pending last;
    @Nullable private Grip grip;
    // Until when the last swing's hit is still coming, for rolls.
    private long hitDue;
    private final MoveKeys moves = new MoveKeys();
    // Until when a move still runs out whose weapon was put away.
    private double lockedUntil;
    // For how many ticks the key has been down for an attack to come.
    private int holding;
    // Whether the server was told of a heavy attack being held.
    private boolean told;
    // The two weapons that the grip was last said to be too weak for.
    @Nullable private List<Item> tooHeavy;

    /**
     * What the attack key swings.
     *
     * @param pair the two weapons, if it is a pair
     * @param speed the attack speed of its combo
     */
    private record Held(
            Movesets.Found found,
            Optional<DualWielding.Pair> pair,
            double speed,
            Optional<Moves> moves) {
        /** Whether holding the key comes to anything. */
        boolean heavy() {
            return moves.map(all -> all.heavy().isPresent())
                    .orElseGet(() -> moveset().heavy().isPresent());
        }

        Moveset moveset() {
            return found.moveset();
        }

        Hand hand(int step, boolean heavy) {
            return pair.map(both -> both.hand(step, heavy)).orElse(Hand.MAIN);
        }

        PlayerPoses.Swing swing(Player player, int step, boolean heavy, Steering keys) {
            return swing(player, step, heavy, attack(step, heavy).choose(keys));
        }

        PlayerPoses.Swing swing(Player player, int step, boolean heavy, StepWay way) {
            double whole = 20 / Math.max(speed, 0.01);
            return PlayerPoses.swing(player, moveset(), pair, step, heavy, way, whole);
        }

        /** What follows an attack if the player goes on. A heavy one ends the combo. */
        @Nullable
        PlayerPoses.Swing after(Player player, int step, boolean heavy, Steering keys) {
            return heavy ? null : swing(player, step + 1, false, keys);
        }

        /** The attack as it is written, with all its choices. */
        Attack attack(int step, boolean heavy) {
            return heavy
                    ? moveset().heavy().orElseThrow()
                    : moveset().light().get(step % moveset().light().size());
        }

        /** An attack in each way it can go, with the usual one first. */
        List<PlayerPoses.Swing> variants(Player player, int step) {
            Attack attack = attack(step, false);
            StepWay usual = attack.choose(Steering.NONE);
            List<PlayerPoses.Swing> all = new ArrayList<>();
            all.add(swing(player, step, false, usual));
            attack.choices()
                    .ifPresent(choices ->
                            choices.ways().keySet().stream()
                                    .filter(way -> way != usual)
                                    .forEach(way -> all.add(swing(player, step, false, way))));
            return all;
        }
    }

    private static final class Pending {
        Held weapon;
        SwingTimer.Swing swing;
        // The movement keys that direct it.
        Steering keys;
        boolean heavy;
        int number;
        int slot;
        long start;
        double length;

        double afterHit() {
            return length - swing.attack().hitTick(length);
        }
    }

    private ClientSwings(StaminaBar stamina) {
        this.stamina = stamina;
    }

    private double guardUntil;

    void guard(LocalPlayer player) {
        if (Live.on()) ClientTrace.guard(player, ClientRolls.rolling());
        guardUntil = Math.max(guardUntil, Math.max(timer.freeAt(), ticks + MoveKeys.left(player)));
        guardUntil = Math.max(guardUntil, ticks + ClientRolls.guard());
        pending = null;
        last = null;
        hitDue = 0;
        holding = 0;
        told = false;
        key.guard(Minecraft.getInstance().options.keyAttack.isDown());
        moves.leave();
        timer.resetCombo();
        ClientSteps.stop();
        PlayerPoses.cancel(player);
        PlayerPoses.stopRoll(player);
        PlayerPoses.release(player);
        MovePoses.release(player);
        OwnMove.guard(guardUntil - ticks);
    }

    static ClientSwings register(StaminaBar stamina) {
        ClientSwings swings = new ClientSwings(stamina);
        ClientPreAttackCallback.EVENT.register(swings::attackKey);
        ClientTickEvents.END_CLIENT_TICK.register(swings::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> swings.reset());
        ClientPlayNetworking.registerGlobalReceiver(
                SwingReply.TYPE, (reply, context) -> swings.answered(reply));
        ClientPlayNetworking.registerGlobalReceiver(
                HoldMessage.TYPE, (message, context) -> swings.seen(context.client(), message));
        ClientImpacts.register();
        ClientPlayNetworking.registerGlobalReceiver(
                ImpactMessage.TYPE,
                (hit, context) ->
                        ClientImpacts.receive(
                                context.client(),
                                hit,
                                () -> {
                                    boolean first =
                                            context.player().getId() == hit.attacker()
                                                    && swings.last != null
                                                    && swings.last.number == hit.number()
                                                    && swings.confirmed != hit.number();
                                    if (first) swings.confirmed = hit.number();
                                    return first;
                                }));
        return swings;
    }

    /** Whether a roll may start now: it waits for a hit that it can't call off any more. */
    boolean mayRoll() {
        LocalPlayer player = Minecraft.getInstance().player;
        return (ticks >= hitDue || early()) && (player == null || MoveKeys.mayRoll(player));
    }

    /**
     * A roll begins: a swing that is early enough is called off, and nothing is held over.
     *
     * @param length how long the roll takes, in ticks
     */
    void roll(int length) {
        if (pending != null && early()) {
            pending = null;
            timer.cancel();
            hitDue = 0;
        }
        ClientSteps.stop();
        key.forget();
        moves.leave();
        key.busy(ticks + length, length);
    }

    private static Steering keys(LocalPlayer player) {
        return Steering.of(player.input.forwardImpulse, player.input.leftImpulse);
    }

    private boolean early() {
        return pending != null
                && pending.start + pending.swing.attack().hitTick(pending.length) - ticks
                        >= Swings.CANCEL_TICKS;
    }

    private void reset() {
        guardUntil = 0;
        timer = new SwingTimer();
        key = new AttackKey();
        pending = null;
        last = null;
        grip = null;
        hitDue = 0;
        tooHeavy = null;
        lockedUntil = 0;
        moves.leave();
        holding = 0;
        told = false;
    }

    /** The weapon that the engine swings, or empty where vanilla goes on as ever. */
    private static Optional<Held> weapon(Minecraft client, LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        // A server without the engine can't be sent its messages.
        if (!ClientPlayNetworking.canSend(AttackMessage.TYPE)
                || player.isSpectator()
                || Knockdown.active(player)
                || !player.isAlive()
                || player.isHandsBusy()
                || player.isUsingItem()
                || ClientBlocks.isUp()
                || !stack.isItemEnabled(player.level().enabledFeatures())
                || client.hitResult instanceof EntityHitResult hit
                        && VanillaAttacks.atOnce(hit.getEntity())) {
            return Optional.empty();
        }
        return held(player);
    }

    private static Optional<Held> held(Player player) {
        Optional<DualWielding.Pair> pair = DualWielding.of(player);
        Optional<Moves> moves = Weapon.of(player).map(Weapon::moves);
        if (pair.isPresent()) {
            return Optional.of(new Held(pair.get().weapon(), pair, pair.get().speed(), moves));
        }
        double speed = player.getAttributeValue(Attributes.ATTACK_SPEED);
        return Movesets.of(player.level().registryAccess(), player.getMainHandItem())
                .map(found -> new Held(found, Optional.empty(), speed, moves));
    }

    /** Why the off hand does nothing, said once for each two weapons. */
    private void hint(Minecraft client, LocalPlayer player, Dual.Result result) {
        if (!ClientPlayNetworking.canSend(AttackMessage.TYPE) || !result.tooHeavy()) {
            tooHeavy = null;
            return;
        }
        List<Item> held =
                List.of(player.getMainHandItem().getItem(), player.getOffhandItem().getItem());
        if (!held.equals(tooHeavy)) {
            tooHeavy = held;
            client.gui.setOverlayMessage(Component.translatable("message.slop_combat.grip"), false);
        }
    }

    // A slot change and a fresh click can arrive together. Forget only the old press.
    private void equip(LocalPlayer player, boolean paired) {
        if (grip == null || !grip.matches(player, paired)) {
            grip = Grip.of(player, paired);
            pending = null;
            last = null;
            hitDue = 0;
            PlayerPoses.cancel(player);
            lockedUntil = Math.max(lockedUntil, ticks + MoveKeys.left(player));
            OwnMove.changed(Math.max(lockedUntil, timer.freeAt()) - ticks);
            moves.leave();
            timer.resetCombo();
            ClientSteps.stop();
            key.leave();
            key.forget();
            // The old weapon's swing is gone from sight, though its time still has to pass.
            if (!ClientRolls.rolling()) {
                key.open();
            }
        }
    }

    private boolean tracedDown;

    private boolean attackKey(Minecraft client, LocalPlayer player, int clicks) {
        if (Live.on() && clicks > 0) {
            tracedDown = true;
            ClientTrace.input(
                    player,
                    Kind.KEY,
                    "press",
                    -1,
                    keys(player).code(),
                    0,
                    key.suppressed() || ticks + 1 < guardUntil ? "recovery" : "");
        }
        if (key.suppressed() || ticks + 1 < guardUntil) return true;
        equip(player, DualWielding.of(player).isPresent());
        Optional<Held> weapon = weapon(client, player);
        if (weapon.isEmpty()) {
            key.leave();
            return false;
        }
        Held holding = weapon.get();
        moves.before(player, key, ticks);
        boolean taken =
                key.press(ticks + 1, clicks, () -> mines(client, player, holding), holding.heavy());
        if (key.discarded()
                && ClientPlayNetworking.canSend(
                        io.github.virtuouz.slop.combat.impl.move.net.MoveMessages.MissedPress.TYPE))
            ClientPlayNetworking.send(
                    new io.github.virtuouz.slop.combat.impl.move.net.MoveMessages.MissedPress());
        if (Live.on() && taken && clicks > 0 && !key.coming())
            ClientTrace.input(
                    player, Kind.SKIP, "press", -1, keys(player).code(), 0, "outside_window");
        return taken;
    }

    private static boolean mines(Minecraft client, LocalPlayer player, Held weapon) {
        return client.hitResult != null
                && client.hitResult.getType() == HitResult.Type.BLOCK
                && Targets.mines(player, weapon.moveset().light().getFirst().usual().shape());
    }

    private void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.isPaused()) {
            return;
        }
        ticks++;
        ClientSteps.tick(player);
        Dual.Result result = Dual.of(player);
        hint(client, player, result);
        equip(player, result.pair().isPresent());
        if (tracedDown && !client.options.keyAttack.isDown()) {
            tracedDown = false;
            if (Live.on())
                ClientTrace.input(player, Kind.KEY, "release", -1, keys(player).code(), 0, "");
        }
        key.tick(
                ticks,
                client.options.keyAttack.isDown(),
                client.screen != null,
                stamina.holdTicks());
        Steering steering = key.steering(keys(player));
        if (pending != null) {
            hit(client, player, pending);
        }
        Optional<Held> fights =
                key.coming()
                        ? weapon(client, player).filter(w -> w.moves().isPresent())
                        : Optional.empty();
        if (moves.charging()) {
            moves.release(client.options.keyAttack.isDown(), client.screen != null, steering);
            key.forget();
        } else if (fights.isEmpty() || client.screen != null) {
            moves.leave();
        } else if (!moves.tick(
                player, key, steering, fights.get().heavy(), stamina.enough(player))) {
            stamina.refused(client);
        }
        AttackKey.Kind wanted = key.wanted();
        if (wanted != null) {
            Optional<Held> weapon = weapon(client, player);
            if (weapon.isEmpty() || client.screen != null) {
                key.forget();
            } else if (!ClientRolls.rolling() && timer.free(ticks, 0) && ticks >= lockedUntil) {
                key.forget();
                swing(client, player, weapon.get(), wanted == AttackKey.Kind.HEAVY, steering);
            }
        }
        hold(client, player, steering);
        held(player).ifPresent(weapon -> prepare(player, weapon));
    }

    private void prepare(LocalPlayer player, Held weapon) {
        Moveset moveset = weapon.moveset();
        List<List<PlayerPoses.Swing>> combo = new ArrayList<>();
        for (int step = 0; step < moveset.light().size(); step++) {
            combo.add(weapon.variants(player, step));
        }
        PlayerPoses.Swing heavy =
                moveset.heavy().isPresent() ? weapon.swing(player, 0, true, keys(player)) : null;
        PlayerPoses.prepare(player, combo, heavy, stamina.holdTicks());
    }

    /**
     * Shows the weapon going back from the tick the key goes down: for the light attack that a tap
     * would swing, and further into the heavy attack while the key stays down.
     */
    private void hold(Minecraft client, LocalPlayer player, Steering keys) {
        Optional<Held> weapon = key.coming() ? weapon(client, player) : Optional.empty();
        holding = weapon.isEmpty() ? 0 : holding + 1;
        // A tap that waits for its turn stays a tap.
        boolean heavy =
                weapon.isPresent()
                        && key.wanted() != AttackKey.Kind.LIGHT
                        && weapon.get().heavy()
                        && stamina.enough(player);
        tellOthers(heavy && holding > HoldMessage.AFTER);
        Readying shown =
                Readying.of(weapon.isPresent(), Weapon.of(player).isPresent(), heavy, holding);
        // Sooner than the others are told, or little would be seen of it before it begins.
        if (shown == Readying.MOVE || OwnMove.waiting(player)) {
            MovePoses.hold(player, keys);
        } else {
            MovePoses.release(player);
        }
        if (shown != Readying.SWING) {
            PlayerPoses.release(player);
            return;
        }
        Held held = weapon.get();
        int step = timer.nextStep(ticks, held.found().id(), held.moveset());
        show(player, 0, held, step, heavy, keys);
    }

    private void tellOthers(boolean heavy) {
        if (heavy != told && ClientPlayNetworking.canSend(HoldMessage.TYPE)) {
            told = heavy;
            ClientPlayNetworking.send(new HoldMessage(0, heavy));
        }
    }

    private void show(Player player, int ago, Held held, int step, boolean heavy, Steering keys) {
        PlayerPoses.hold(
                player,
                ago,
                held.swing(player, step, false, keys),
                heavy && held.moveset().heavy().isPresent()
                        ? held.swing(player, 0, true, keys)
                        : null,
                stamina.holdTicks(),
                held.moveset().twoHanded());
    }

    /** Another player draws back for a heavy attack, or stops it. */
    private void seen(Minecraft client, HoldMessage message) {
        if (client.level == null
                || !(client.level.getEntity(message.entity()) instanceof Player player)
                || player == client.player) {
            return;
        }
        Optional<Held> weapon = message.down() ? held(player) : Optional.empty();
        if (weapon.isPresent() && Weapon.of(player).isPresent()) {
            MovePoses.hold(player, Steering.NONE);
        } else if (weapon.isPresent()) {
            show(player, HoldMessage.AFTER, weapon.get(), 0, true, Steering.NONE);
        } else {
            PlayerPoses.release(player);
            MovePoses.release(player);
        }
    }

    private void swing(
            Minecraft client, LocalPlayer player, Held weapon, boolean heavy, Steering keys) {
        // The server decides. This only spares a swing that it is sure to refuse.
        if (heavy && !stamina.enough(player)) {
            stamina.refused(client);
            return;
        }
        double speed = weapon.speed();
        Optional<SwingTimer.Swing> started =
                heavy
                        ? timer.startHeavy(ticks, 0, weapon.moveset(), speed, keys)
                        : timer.start(ticks, 0, weapon.found().id(), weapon.moveset(), speed, keys);
        if (started.isEmpty()) {
            return;
        }
        Pending next = new Pending();
        next.weapon = weapon;
        next.swing = started.get();
        next.keys = keys;
        next.heavy = heavy;
        next.number = ++number;
        next.slot = player.getInventory().selected;
        next.start = ticks;
        next.length = started.get().length();
        pending = next;
        last = next;
        key.swing(timer.freeAt(), next.afterHit(), weapon.moveset().buffer());
        Hand hand = weapon.hand(next.swing.step(), heavy);
        PlayerPoses.swing(
                player,
                weapon.swing(player, next.swing.step(), heavy, next.swing.way()),
                weapon.after(player, next.swing.step(), heavy, keys),
                weapon.moveset().twoHanded(),
                ticks - (timer.freeAt() - next.length));
        ClientSteps.begin(player, next.swing.attack(), next.length);
        hitDue = ticks + next.swing.attack().hitTick(next.length);
        // The server has to know which item is held before it hears of the swing.
        ((MultiPlayerGameModeAccessor) client.gameMode).slop_combat$sendCarriedItem();
        ClientPlayNetworking.send(
                new AttackMessage(
                        next.number,
                        heavy ? AttackMessage.HEAVY : AttackMessage.LIGHT,
                        keys.code()));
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
        Hand hand = swing.weapon.hand(swing.swing.step(), swing.heavy);
        Attack attack = swing.swing.attack();
        if (hand != Hand.OFF) collect(player, attack, player.entityInteractionRange(), ids);
        if (hand != Hand.MAIN) {
            Attack off =
                    swing.weapon
                            .pair()
                            .orElseThrow()
                            .offAttack(swing.swing.step(), swing.heavy, swing.keys, attack);
            collect(
                    player,
                    off,
                    HandSwap.swappedValue(player, Attributes.ENTITY_INTERACTION_RANGE),
                    ids);
        }
        // Sent for a whiff too: the server holds a roll back until it has heard of the hit.
        ClientPlayNetworking.send(new HitsMessage(swing.number, ids.stream().toList()));
    }

    private static List<AABB> parts(Entity target) {
        if (target instanceof Player) {
            var seen = ClientRuns.of(target.getId());
            if (seen != null) {
                var boxes =
                        Recovery.boxes(
                                seen.run(), seen.stand().at(target.position()), ClientRuns.now());
                if (!boxes.isEmpty()) return boxes;
            }
        }
        return List.of(target.getBoundingBox());
    }

    private static void collect(Player player, Attack attack, double reach, Set<Integer> ids) {
        for (Entity target :
                Targets.in(player, Targets.reaching(reach, attack.shape()), ClientSwings::parts)) {
            if (ids.size() >= HitsMessage.MOST) break;
            ids.add(target.getId());
        }
    }

    private void answered(SwingReply reply) {
        if (reply.tired()) {
            stamina.refused(Minecraft.getInstance());
        }
        if (last == null || last.number != reply.number()) {
            return;
        }
        if (!reply.carries()) {
            ClientSteps.stop();
        }
        if (pending == null) {
            // Too late for this swing's looks. The combo still goes on from where the server is.
            if (reply.accepted() && ticks < hitDue + last.afterHit()) {
                timer.correct(reply.step(), reply.length() - last.length);
                last.length = reply.length();
            }
            return;
        }
        if (!reply.accepted()) {
            // The server isn't swinging, so there is no long heavy swing to wait out.
            if (pending.heavy) {
                timer = new SwingTimer();
            }
            pending = null;
            PlayerPoses.cancel(Minecraft.getInstance().player);
            key.open();
            hitDue = 0;
            return;
        }
        // The server's combo and speed count, for instance right after switching weapons.
        timer.correct(reply.step(), reply.length() - pending.length);
        pending.length = reply.length();
        LocalPlayer player = Minecraft.getInstance().player;
        if (!pending.heavy && reply.step() != pending.swing.step()) {
            // The same keys, but another attack of the combo may make something else of them.
            Attack attack = pending.weapon.attack(reply.step(), false);
            StepWay way = attack.choose(pending.keys);
            pending.swing =
                    new SwingTimer.Swing(reply.step(), way, attack.toward(way), reply.length());
            if (reply.carries()) {
                int ago = (int) (ticks - pending.start);
                ClientSteps.correct(player, pending.swing.attack(), pending.length, ago);
            }
        }
        hitDue = pending.start + pending.swing.attack().hitTick(pending.length);
        key.swing(timer.freeAt(), pending.afterHit(), pending.weapon.moveset().buffer());
        PlayerPoses.Swing shown =
                pending.weapon.swing(player, reply.step(), pending.heavy, pending.swing.way());
        PlayerPoses.correct(
                player,
                shown.lasting(reply.length()),
                pending.weapon.after(player, reply.step(), pending.heavy, pending.keys),
                pending.weapon.moveset().twoHanded());
    }
}
