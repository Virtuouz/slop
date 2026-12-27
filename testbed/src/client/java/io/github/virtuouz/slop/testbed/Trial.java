package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.pose.MovePoses;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Shows a move that no weapon has yet: {@code trial <move> [heavy move]}, until {@code trial none}.
 * The attack key then belongs to it. The player's game and the server each run the move by the same
 * press, as they will once the moves have their messages. Until then, this is where they meet.
 * Every other player that {@code other} shows does the same.
 */
final class Trial {
    private static final float DAMAGE = 5;
    private static final double SPEED = 1.6;
    // A press that is held for so long is a heavy one.
    private static final int HEAVY = 4;
    // From the player's middle to that of an enemy, in blocks.
    private static final double ROOM = 1.3;

    @Nullable private static volatile ResourceLocation light;
    @Nullable private static ResourceLocation heavy;
    @Nullable private static Run run;
    private static int action;
    private static boolean pressed;
    private static int held;
    // Where the player's own game had them as the server's tick began.
    @Nullable private static Vec3 stood;

    private Trial() {}

    static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(game -> {
            if (light != null && game.player != null && !game.isPaused()) {
                tick(game, game.player, game.getSingleplayerServer());
            }
        });
        // The engine carries bodies on the server, but this player's own game carries them already.
        // Both at once would push them twice as far, until the game puts them back with a jerk.
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            ServerPlayer player = first(server);
            stood = player == null ? null : player.position();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ServerPlayer player = first(server);
            if (player != null && stood != null && light != null) {
                player.setPos(stood);
            }
        });
    }

    @Nullable
    private static ServerPlayer first(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        return players.isEmpty() ? null : players.getFirst();
    }

    /** Whether the step was one of this class's. */
    static boolean run(Minecraft game, String line) {
        if (line.startsWith("press key.attack ") && light != null) {
            pressed = true;
            held = Integer.parseInt(line.split(" ")[2]);
            return true;
        }
        if (!line.startsWith("trial ")) {
            return false;
        }
        String[] parts = line.split(" ");
        light = parts[1].equals("none") ? null : ResourceLocation.parse(parts[1]);
        heavy = parts.length < 3 ? null : ResourceLocation.parse(parts[2]);
        run = null;
        if (game.player != null) {
            ClientRuns.end(game.player.getId());
            MovePoses.release(game.player);
        }
        return true;
    }

    private static void tick(Minecraft game, LocalPlayer player, MinecraftServer server) {
        // The tick that begins now ends at this one.
        long next = ClientRuns.now() + 1;
        if (run != null && run.end() < next - 1 + 1.0E-6 && !pressed) {
            // It may still be linked to for a while.
            ClientRuns.end(player.getId());
            others(player).forEach(other -> ClientRuns.end(other.getId()));
        }
        if (pressed && heavy != null && held > HEAVY) {
            held--;
            begin(player, heavy, 0)
                    .ifPresent(first -> {
                        MovePoses.hold(player, first);
                        others(player)
                                .forEach(other -> MovePoses.hold(other, theirs(first, other)));
                    });
        } else if (pressed) {
            boolean strong = heavy != null && held == HEAVY;
            if (strong && !waits(next - 1)) {
                press(player, server, heavy, null, next - 1);
            } else if (!strong) {
                press(player, server, light, Graph.Input.LIGHT, next - 1);
            }
        }
        carry(player, next);
    }

    /** Those that {@link BossShots} shows do the same, each with their own main hand. */
    private static List<? extends Player> others(LocalPlayer player) {
        return player.clientLevel.players().stream().filter(one -> one != player).toList();
    }

    private static Run theirs(Run run, Player other) {
        Ask ask = ask(other, run.plan().id());
        return Run.at(
                run.action(),
                run.plan(),
                ask,
                run.node(),
                run.way(),
                StepWay.NONE,
                run.start(),
                0,
                0,
                false);
    }

    private static boolean waits(double now) {
        return run != null && run.end() > now;
    }

    private static Optional<Run> begin(LocalPlayer player, ResourceLocation move, double at) {
        return MoveData.plan(player.level().registryAccess(), move)
                .flatMap(plan -> Run.begin(action + 1, plan, ask(player, move), at, leap -> true));
    }

    private static Ask ask(LivingEntity body, ResourceLocation move) {
        boolean left = body.getMainArm() == HumanoidArm.LEFT;
        return new Ask(move, SPEED, 1, 1, left, Set.of(Graph.From.GROUND), Steering.NONE);
    }

    /** A press that comes too early waits in {@link #pressed} until the move takes it. */
    private static void press(
            LocalPlayer player,
            MinecraftServer server,
            ResourceLocation move,
            @Nullable Graph.Input input,
            double now) {
        Run linked =
                run == null || input == null
                        ? null
                        : Rules.link(run, input, Steering.NONE, now).orElse(null);
        if (linked != null) {
            if (linked.start() > now) {
                // The node before it runs to its end.
                return;
            }
        } else if (waits(now)) {
            return;
        }
        Run before = run;
        run = linked != null ? linked : begin(player, move, now).orElse(null);
        pressed = false;
        if (run == null) {
            return;
        }
        action = run.action();
        MovePoses.release(player);
        ClientRuns.set(player.getId(), run, Travel.stand(player));
        for (Player other : others(player)) {
            MovePoses.release(other);
            ClientRuns.set(other.getId(), theirs(run, other), Travel.stand(other));
        }
        String node = linked != null && before != null ? run.node() : null;
        server.execute(() -> strike(server.getPlayerList().getPlayers().getFirst(), move, node));
    }

    /** On the server's thread. */
    private static void strike(ServerPlayer player, ResourceLocation move, @Nullable String node) {
        Engine.stop(player);
        Plan plan = MoveData.plan(player.registryAccess(), move).orElse(null);
        if (plan == null) {
            return;
        }
        int number = player.tickCount;
        Ask ask = ask(player, move);
        if (node == null) {
            Engine.start(new Striker(player), number, ask);
        } else {
            Engine.start(
                    new Striker(player),
                    Run.at(
                            number,
                            plan,
                            ask,
                            node,
                            -1,
                            StepWay.NONE,
                            player.server.getTickCount(),
                            0,
                            0,
                            false));
        }
    }

    /** The step, which is the player's own game's to do. */
    private static void carry(LocalPlayer player, long tick) {
        if (run == null || run.end() < tick - 1 || ClientRuns.of(player.getId()) == null) {
            return;
        }
        if (run.step().isEmpty()) {
            return;
        }
        // Also as the step is over: what is left of its speed would carry the feet further.
        Vec3 step = Travel.wanted(run, ClientRuns.of(player.getId()).stand(), tick);
        step = room(player, Steps.stopBeforeOthers(player, step));
        player.setDeltaMovement(step.x, player.getDeltaMovement().y, step.z);
    }

    /** A step ends where the blade still has room before whoever stands ahead. */
    private static Vec3 room(LocalPlayer player, Vec3 step) {
        double left = Double.POSITIVE_INFINITY;
        for (LivingEntity other :
                player.level()
                        .getEntitiesOfClass(
                                LivingEntity.class,
                                player.getBoundingBox().inflate(3),
                                one -> one != player && !(one instanceof Player))) {
            Vec3 to = other.position().subtract(player.position());
            if (to.dot(step) > 0.8 * to.length() * step.length()) {
                left = Math.min(left, Math.max(0, to.horizontalDistance() - ROOM));
            }
        }
        double length = step.horizontalDistance();
        return length <= left ? step : step.scale(left / length);
    }

    /** A hit stops the weapon in the picture, as the message about it will. */
    private static void bite() {
        Minecraft game = Minecraft.getInstance();
        if (game.player != null) {
            float partial = game.getTimer().getGameTimeDeltaPartialTick(false);
            PlayerPoses.bite(game.player, partial, ClientSettings.get().stop());
        }
    }

    private record Striker(ServerPlayer body) implements Fighter {
        @Override
        public boolean able(Run run) {
            return body.isAlive();
        }

        @Override
        public boolean aims(Entity target) {
            return target instanceof LivingEntity && target != body;
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            victim.invulnerableTime = 0;
            boolean hurt =
                    victim.hurt(
                            body.damageSources().playerAttack(body),
                            DAMAGE * (float) blow.damage());
            if (hurt) {
                Minecraft.getInstance().execute(Trial::bite);
            }
            return hurt;
        }
    }
}
