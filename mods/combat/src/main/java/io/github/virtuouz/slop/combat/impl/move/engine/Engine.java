package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.hit.WorldField;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * All moves that run on the server. Each tick, in this order: whether it goes on, the movement,
 * whom the blades met, and what comes next. Only on the server's thread.
 */
public final class Engine {
    private static final Map<UUID, Active> ACTIVE = new LinkedHashMap<>();

    private Engine() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
    }

    private static final class Active implements Course.Striker {
        final Fighter fighter;
        final Course course;
        Stand stand;

        Active(Fighter fighter, Run run) {
            this.fighter = fighter;
            course = new Course(fighter.body().getId(), run);
            stand = Travel.stand(fighter.body());
        }

        @Override
        public boolean able(Run run) {
            return Engine.able(fighter, run);
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact) {
            Entity victim = victim(contact.victim());
            boolean hurt = victim != null && fighter.strike(run, blow, contact, victim);
            Sync.met(fighter, contact, hurt);
            return hurt;
        }

        // Also finds the parts of a dragon, as vanilla's own attacks do.
        @SuppressWarnings("deprecation")
        private Entity victim(int id) {
            return ((net.minecraft.server.level.ServerLevel) fighter.body().level())
                    .getEntityOrPart(id);
        }
    }

    private static boolean able(Fighter fighter, Run run) {
        LivingEntity body = fighter.body();
        return body.isAlive() && !body.isRemoved() && fighter.able(run);
    }

    /**
     * Begins a move from its first node.
     *
     * @param action higher than the fighter's last one
     * @return what runs now, or empty if there is no such move, no way into it, or one runs already
     */
    public static Optional<Run> start(Fighter fighter, int action, Ask ask) {
        LivingEntity body = fighter.body();
        if (body.level().isClientSide() || ACTIVE.containsKey(body.getUUID())) {
            return Optional.empty();
        }
        Optional<Run> run =
                MoveData.plan(body.level().registryAccess(), ask.move())
                        .flatMap(plan -> Run.begin(action, plan, ask, now(body)))
                        .filter(begun -> able(fighter, begun));
        run.ifPresent(begun -> {
            Active active = new Active(fighter, begun);
            ACTIVE.put(body.getUUID(), active);
            Sync.changed(
                    fighter,
                    begun,
                    new Footing(now(body), active.stand, active.stand, body.onGround()));
        });
        return run;
    }

    /** What this body does now. */
    public static Optional<Run> of(LivingEntity body) {
        return Optional.ofNullable(ACTIVE.get(body.getUUID())).map(active -> active.course.run());
    }

    /** Returns whether the press counted. */
    public static boolean press(LivingEntity body, Graph.Input input, Steering held) {
        Active active = ACTIVE.get(body.getUUID());
        return active != null && active.course.press(input, held, now(body));
    }

    /** Returns when a roll asked for now begins, or empty if the move doesn't allow it. */
    public static OptionalDouble roll(LivingEntity body) {
        Active active = ACTIVE.get(body.getUUID());
        return active == null ? OptionalDouble.of(now(body)) : active.course.roll(now(body));
    }

    public static void stop(LivingEntity body) {
        Active active = ACTIVE.get(body.getUUID());
        if (active != null) {
            active.course.stop(End.STOPPED);
            finish(active);
        }
    }

    private static long now(LivingEntity body) {
        return body.level().getServer().getTickCount();
    }

    private static void tick() {
        // A hit may start or stop another's move.
        for (Active active : List.copyOf(ACTIVE.values())) {
            LivingEntity body = active.fighter.body();
            if (ACTIVE.get(body.getUUID()) != active) {
                continue;
            }
            Run before = active.course.run();
            if (!able(active.fighter, before)) {
                active.course.stop(End.STOPPED);
                finish(active);
                continue;
            }
            Footing footing = Travel.move(body, before, active.stand, now(body));
            active.stand = footing.to();
            active.course.tick(footing, new WorldField(active.fighter), active);
            Run after = active.course.run();
            if (active.course.end() != null) {
                finish(active);
            } else if (after.start() != before.start() || after.lock() != before.lock()) {
                Sync.changed(active.fighter, after, footing);
            }
        }
    }

    private static void finish(Active active) {
        // Whoever is told may start the next move at once. A stop in the middle of a hit gets here
        // twice.
        if (ACTIVE.remove(active.fighter.body().getUUID(), active)) {
            Sync.over(active.fighter, active.course.run(), active.course.end());
            active.fighter.over(active.course.run(), active.course.end());
        }
    }
}
