package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Measurements at the two sides of one physical attempt. */
record StrikeTrace(
        ServerPlayer player,
        Run run,
        Contact contact,
        Entity part,
        LivingEntity owner,
        float health,
        float absorption,
        double stagger,
        Vec3 velocity,
        double speed) {
    static StrikeTrace begin(
            ServerPlayer player,
            Run run,
            Graph.Blow blow,
            Contact contact,
            Entity part,
            LivingEntity owner,
            double speed) {
        Sync.credit(
                player,
                run,
                contact,
                owner,
                part,
                Kind.CONTACT,
                1,
                "",
                () -> {
                    var node = run.plan().profile().rules().orElseThrow().nodes().get(run.node());
                    return new TraceEvent.Sweep(
                            contact.side(),
                            node.blows().get(blow.id()).surface(),
                            List.of(),
                            blow.radius(),
                            Optional.of(Recovery.target(part)),
                            OptionalDouble.empty(),
                            OptionalDouble.empty(),
                            OptionalDouble.empty(),
                            OptionalDouble.of(contact.time()),
                            Optional.of(contact.place()),
                            contact.normal().equals(Vec3.ZERO)
                                    ? Optional.empty()
                                    : Optional.of(contact.normal()));
                });
        return new StrikeTrace(
                player,
                run,
                contact,
                part,
                owner,
                owner.getHealth(),
                owner.getAbsorptionAmount(),
                points(owner),
                owner.getDeltaMovement(),
                speed);
    }

    private static double points(LivingEntity owner) {
        return StaggerBars.points(owner);
    }

    void end(Strike strike, boolean interrupted, Graph.Blow blow) {
        String reason = strike.harmed() ? "" : "denied";
        result(reason, strike.harmed() ? "hit" : "", interrupted, blow);
        if (strike.harmed()) {
            paid(1, "proc", strike.proc());
            paid(2, "resource", strike.resource());
            paid(3, "wear", strike.wear());
        }
    }

    void result(String reason, String reaction, boolean interrupted, Graph.Blow blow) {
        Sync.credit(
                player,
                run,
                contact,
                owner,
                part,
                Kind.RESULT,
                1,
                reason,
                () ->
                        new TraceEvent.Result(
                                reason,
                                health,
                                owner.getHealth(),
                                absorption,
                                owner.getAbsorptionAmount(),
                                stagger,
                                points(owner),
                                interrupted,
                                owner.getDeltaMovement().subtract(velocity),
                                speed,
                                reaction,
                                blow.cue()));
    }

    private void paid(int index, String resource, double amount) {
        Sync.credit(
                player,
                run,
                contact,
                owner,
                part,
                Kind.COST,
                index,
                "",
                () -> new TraceEvent.Payment(resource, amount, Optional.of(contact.side())));
    }
}
