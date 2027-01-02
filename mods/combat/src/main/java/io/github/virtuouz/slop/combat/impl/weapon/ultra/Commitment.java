package io.github.virtuouz.slop.combat.impl.weapon.ultra;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSettings;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** A link belongs to this swing, even on a miss. Only one deliberate press queues it. */
public final class Commitment implements WeaponRule {
    public static boolean braced(Run run) {
        return WeaponRule.of(run) instanceof Commitment
                && run.part().blows().stream().anyMatch(blow -> blow.impact().committed());
    }

    private final WeaponSettings<Integer> limit =
            new WeaponSettings<>(kind(), Codec.intRange(1, 10));

    private record Beat(int action, double start, int early, boolean linked, boolean struck) {
        boolean matches(Run run) {
            return action == run.action() && start == run.start();
        }
    }

    private final Map<ServerPlayer, Beat> beats = new WeakHashMap<>();

    @Override
    public String kind() {
        return "slop_combat:ultra_greatsword";
    }

    @Override
    public Choice choose(ServerPlayer player, Run current, Steering keys) {
        if (current == null
                && keys.along() == StepWay.FORWARD
                && keys.across() == StepWay.NONE
                && player.onGround()
                && !player.isCrouching()
                && !player.isSprinting()) {
            return new Choice(
                    new Branch(ResourceLocation.parse(kind() + "/forward"), 0, true), null);
        }
        return null;
    }

    @Override
    public void pressed(ServerPlayer player, Run current, PressResult result) {
        if (current == null || current.part().links().isEmpty() || WeaponRule.of(current) != this)
            return;
        Beat prior = beats.get(player);
        boolean same = prior != null && prior.matches(current);
        int early = same ? prior.early() : 0;
        boolean valid = result != PressResult.DISCARDED;
        beats.put(
                player,
                new Beat(
                        current.action(),
                        current.start(),
                        early + (valid ? 0 : 1),
                        valid,
                        same && prior.struck()));
    }

    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        Beat beat = beats.get(player);
        boolean same = beat != null && beat.matches(run);
        // A hurried opening spends its force early. Every body still feels the edge.
        double first = same && beat.early() >= limit.get(player) ? .58 : .72;
        return same && beat.struck() ? first * .18 : first;
    }

    @Override
    public void hit(ServerPlayer player, Run run, Graph.Blow blow, Entity victim) {
        Beat beat = beats.get(player);
        boolean same = beat != null && beat.matches(run);
        beats.put(
                player,
                new Beat(
                        run.action(),
                        run.start(),
                        same ? beat.early() : 0,
                        same && beat.linked(),
                        true));
    }

    @Override
    public String redirect(ServerPlayer player, Run run) {
        if (run.part().links().isEmpty() || player.server.getTickCount() < run.end() - 1)
            return null;
        Beat beat = beats.get(player);
        if (beat != null && beat.matches(run) && beat.linked() && beat.early() < limit.get(player))
            return null;
        return "brake_" + run.node();
    }

    @Override
    public void over(ServerPlayer player, Run run) {
        beats.computeIfPresent(player, (p, beat) -> beat.matches(run) ? null : beat);
    }
}
