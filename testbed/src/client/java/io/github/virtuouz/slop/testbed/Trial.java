package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.net.HoldMessage;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Gives an item a moveset that no weapon has yet: {@code trial <item> <moveset>}, until {@code
 * trial none}. Keys, messages and hits are the engine's own from there on. Every other player that
 * {@code other} shows does the same.
 */
final class Trial {
    private static boolean on;
    @Nullable private static Run shown;
    private static int down;

    private Trial() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (on && game.player != null && !game.isPaused()) {
                mirror(game, game.player);
            }
        });
        // A hit stops the weapon in the picture. Until the impacts of moves do that.
        ClientRuns.onContact(message -> {
            Minecraft game = Minecraft.getInstance();
            if (on
                    && game.level != null
                    && game.level.getEntity(message.contact().attacker())
                            instanceof Player player) {
                MovePoses.contact(player, message.contact().time(), ClientSettings.get().stop());
            }
        });
    }

    /** Whether the step was this class's. */
    static boolean run(Minecraft game, String line) {
        if (!line.startsWith("trial ")) {
            return false;
        }
        String[] parts = line.split(" ");
        on = parts.length == 3;
        // The game and its server read the same settings here.
        Overrides.synced(
                on
                        ? "{\"items\":{\"" + parts[1] + "\":{\"moveset\":\"" + parts[2] + "\"}}}"
                        : Overrides.written(CombatConfig.get().dual()));
        return true;
    }

    /** The others do what the player does, each with their own main hand. */
    private static void mirror(Minecraft game, LocalPlayer player) {
        List<? extends Player> others =
                player.clientLevel.players().stream().filter(one -> one != player).toList();
        Seen seen = ClientRuns.of(player.getId());
        Run run = seen == null ? null : seen.run();
        down = run == null && game.options.keyAttack.isDown() ? down + 1 : 0;
        for (Player other : others) {
            if (down > HoldMessage.AFTER) {
                MovePoses.hold(other, Steering.NONE);
            } else {
                MovePoses.release(other);
            }
            if (run == null) {
                ClientRuns.end(other.getId());
            } else if (run != shown) {
                ClientRuns.set(other.getId(), theirs(run, other), Travel.stand(other));
            }
        }
        shown = run;
    }

    private static Run theirs(Run run, Player other) {
        Ask ask = run.ask();
        Ask own =
                new Ask(
                        ask.move(),
                        ask.speed(),
                        ask.mainLength(),
                        ask.offLength(),
                        other.getMainArm() == HumanoidArm.LEFT,
                        ask.from(),
                        ask.held());
        return Run.at(
                run.action(),
                run.plan(),
                own,
                run.node(),
                run.way(),
                StepWay.NONE,
                run.start(),
                0,
                0,
                false);
    }
}
