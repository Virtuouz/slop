package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.net.HoldMessage;
import io.github.virtuouz.slop.combat.impl.net.StacksMessage;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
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
    }

    /** Whether the step was this class's. */
    static boolean run(Minecraft game, String line) {
        if (line.equals("trial wide")) return DartTrial.WIDE;
        if (line.equals("trial dart")) return DartTrial.ENABLED;
        if (RopeTrial.run(game, line)) return true;
        if (line.startsWith("ability ")) {
            OwnMove.ability(Integer.parseInt(line.substring(8)), Steering.NONE);
            return true;
        }
        if (line.equals("abilitytrial")) {
            var chop = ResourceLocation.parse("slop_testbed:chop");
            Abilities.base((registries, stack) ->
                    stack.is(Items.IRON_AXE) ? Optional.of(chop) : Optional.empty());
            Abilities.own(
                    Abilities.NAMED,
                    (registries, stack) ->
                            stack.is(Items.IRON_SWORD)
                                    ? List.of(ResourceLocation.parse("slop_testbed:cleave"), chop)
                                    : List.of());
            var server = game.getSingleplayerServer();
            server.execute(() ->
                    ServerPlayNetworking.send(
                            server.getPlayerList().getPlayers().getFirst(),
                            new StacksMessage(
                                    ResourceLocation.parse("slop_testbed:abilities"), 2, 5, 600)));
            game.options.attackIndicator().set(AttackIndicatorStatus.HOTBAR);
            return run(game, "trial minecraft:iron_sword slop_testbed:abilities");
        }
        if (line.startsWith("mainhand ")) {
            game.options
                    .mainHand()
                    .set(line.endsWith("left") ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
            return true;
        }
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
            if (Stage.directed(other)) continue;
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
