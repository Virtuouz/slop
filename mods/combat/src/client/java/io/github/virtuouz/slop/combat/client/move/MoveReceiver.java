package io.github.virtuouz.slop.combat.client.move;

import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Prediction;
import io.github.virtuouz.slop.combat.impl.move.travel.RunClock;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Hears from the server what everybody nearby does. */
final class MoveReceiver {
    private MoveReceiver() {}

    static void register() {
        // All arrive on the game's main thread.
        ClientPlayNetworking.registerGlobalReceiver(
                RunMessage.TYPE, (message, context) -> run(context.client().level, message));
        ClientPlayNetworking.registerGlobalReceiver(
                EndMessage.TYPE, (message, context) -> end(message));
        ClientPlayNetworking.registerGlobalReceiver(
                ContactMessage.TYPE, (message, context) -> met(message));
    }

    private static void run(ClientLevel level, RunMessage message) {
        if (OwnMove.is(message.entity())) {
            OwnMove.told(message);
            return;
        }
        if (level == null
                || !(level.getEntity(message.entity()) instanceof LivingEntity body)
                || !Prediction.sane(message)) {
            return;
        }
        if (!(body instanceof Player)) {
            if (!ClientRuns.watch(body, message)) {
                ClientRuns.end(message.entity());
            }
            return;
        }
        Seen seen = ClientRuns.of(message.entity());
        Run last = seen == null ? null : seen.run();
        if (last != null && message.action() < last.action()) {
            return;
        }
        double now = ClientRuns.now();
        double start = RunClock.start(last, message, now);
        message.run(id -> MoveData.plan(level.registryAccess(), id), start + message.age())
                .ifPresentOrElse(
                        run -> ClientRuns.set(message.entity(), run, message.at()),
                        () -> ClientRuns.end(message.entity()));
    }

    private static void end(EndMessage message) {
        if (OwnMove.is(message.entity())) {
            OwnMove.told(message);
            return;
        }
        Seen seen = ClientRuns.of(message.entity());
        // A late word about an older move doesn't end the one after it.
        if (seen != null && message.action() >= seen.action()) {
            ClientRuns.end(message.entity());
        }
    }

    private static void met(ContactMessage message) {
        if (OwnMove.is(message.contact().attacker())) {
            OwnMove.met(message);
        }
        ClientRuns.met(message);
    }
}
