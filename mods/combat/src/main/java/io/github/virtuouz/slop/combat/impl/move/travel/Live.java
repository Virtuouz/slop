package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.GroundContact;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Actor;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Choice;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Detail;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Id;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Input;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Result;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Sample;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.State;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Sweep;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.View;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.core.api.combat.CombatEvents;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** One source clock. Construct only inside the subscriber check. */
public record Live(View view, UUID observer, MoveHeader header, double tick) {
    private static final UUID SERVER = new UUID(0, 0);
    private static final ThreadLocal<Rows> ROWS = ThreadLocal.withInitial(Rows::new);

    private static final class Rows {
        UUID take;
        // Distinct cancellations and interceptions can share one visit.
        final LinkedHashMap<Id, Long> occurrences = new LinkedHashMap<>();

        long occurrence(Id key) {
            long n = occurrences.merge(key, 1L, Long::sum);
            if (occurrences.size() > 4096) occurrences.pollFirstEntry();
            return n;
        }

        final EnumMap<View, Long> rows = new EnumMap<>(View.class);

        long next(UUID id, View view) {
            if (!id.equals(take)) {
                take = id;
                rows.clear();
                occurrences.clear();
            }
            return rows.merge(view, 1L, Long::sum);
        }
    }

    public static boolean on() {
        return CombatEvents.observing();
    }

    public static Live server(LivingEntity body) {
        return server(body, Sync.life(body).header());
    }

    static Live server(LivingEntity body, MoveHeader header) {
        return new Live(View.SERVER, SERVER, header, body.level().getServer().getTickCount());
    }

    public static String name(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    public static List<String> names(Collection<? extends Enum<?>> values) {
        return values.stream().map(Live::name).sorted().toList();
    }

    public static List<String> context(Player player) {
        List<String> facts = new ArrayList<>();
        if (player.onGround()) facts.add("ground");
        if (player.isSprinting()) facts.add("sprint");
        if (player.isCrouching()) facts.add("crouch");
        if (player.isPassenger()) facts.add("mounted");
        if (player.isInWater()) facts.add("water");
        return facts;
    }

    public void row(Kind kind, String reason, Detail detail) {
        event(kind, "", null, reason, detail, -1, -1, -1, view == View.SERVER ? 1 : 0);
    }

    public void input(Kind kind, long sequence, Input input, String reason) {
        event(
                kind,
                "",
                null,
                reason,
                input,
                sequence,
                -1,
                -1,
                view == View.SERVER || kind == Kind.ACK ? sequence : 0);
    }

    public void reply(CommandReply r) {
        input(
                view == View.SERVER ? Kind.DISPOSITION : Kind.ACK,
                r.sequence(),
                new Input(
                        name(r.command()),
                        r.steering(),
                        r.slot(),
                        r.received(),
                        -1,
                        r.dispatched(),
                        r.header().acknowledged(),
                        false,
                        false,
                        r.number(),
                        name(r.result()),
                        List.of()),
                r.reason());
    }

    public void event(
            Kind kind,
            String blow,
            Victim victim,
            String reason,
            Detail detail,
            long sequence,
            double phase,
            double clip,
            long occurrence) {
        CombatTrace.emit(() -> {
            var take = CombatEvents.take();
            var sample =
                    new Sample(
                            take,
                            view,
                            observer,
                            ROWS.get().next(take, view),
                            -1,
                            sequence,
                            header.equipment(),
                            header.revision(),
                            tick,
                            System.nanoTime(),
                            phase,
                            clip);
            Entity owner = victim == null ? null : victim.owner();
            Entity part = victim == null ? null : victim.part();
            var id =
                    new Id(
                            header.visit(),
                            blow,
                            actor(owner),
                            owner == part ? Optional.empty() : actor(part),
                            kind,
                            occurrence);
            if (view == View.SERVER && occurrence == 1 && blow.isEmpty() && sequence < 0) {
                long n = ROWS.get().occurrence(id);
                if (n > 1)
                    return new TraceEvent(
                            new Id(id.visit(), id.blow(), id.victim(), id.part(), id.kind(), n),
                            sample,
                            reason,
                            detail);
            }
            return new TraceEvent(id, sample, reason, detail);
        });
    }

    /** Remember the credited body before a lethal strike can remove the part. */
    public record Victim(Entity owner, Entity part) {
        public static Victim of(Run run, Entity part) {
            if (part == null) return new Victim(null, null);
            Entity body =
                    run.plan().profile().rules().isPresent()
                            ? EnemyHitboxes.owner(part)
                            : part instanceof EnderDragonPart dragon ? dragon.parentMob : part;
            return new Victim(body, part);
        }
    }

    private static Optional<Actor> actor(Entity entity) {
        return entity == null ? Optional.empty() : Optional.of(new Actor(entity.getUUID(), 0));
    }

    public static State state(Run run, String entry) {
        Ask ask = run.ask();
        return new State(
                ask.move(),
                run.node(),
                entry,
                run.way(),
                ask.held().code(),
                run.start(),
                ask.speed(),
                ask.mirrored(),
                ask.mainLength(),
                ask.offLength(),
                run.passed() == null ? List.of() : run.passed().way(),
                "",
                run.part().flight().isPresent() ? "flight" : run.held() ? "kept" : "",
                Optional.ofNullable(run.lock()).map(Stand::feet));
    }

    public void node(Kind kind, Run run, String entry, String reason, double at) {
        double phase = Double.isNaN(at) ? -1 : run.tick(at);
        event(
                kind,
                "",
                null,
                reason,
                state(run, entry),
                -1,
                phase,
                phase < 0 ? -1 : run.part().from() + phase,
                1);
    }

    public void enter(Run run, String entry) {
        node(Kind.ENTRY, run, entry, "", run.start());
        if (view == View.SERVER) {
            // Entry inside a marked pass skips its strike beat but still sweeps the remainder.
            double first = run.tick(run.start());
            for (var blow : run.part().blows()) {
                if (blow.contact().isPresent()
                        && blow.at().first() < first
                        && first < blow.at().end())
                    sweep(Kind.ACTIVE, run, blow, null, null, run.start());
            }
            row(
                    Kind.CHOICE,
                    "",
                    new Choice(
                            "entry",
                            run.ask().held().code(),
                            names(run.ask().from()),
                            run.plan().id().toString(),
                            run.node(),
                            entry));
        }
        run.plan()
                .profile()
                .rules()
                .flatMap(r -> r.nodes().get(run.node()).milestone())
                .ifPresent(mark -> node(Kind.MILESTONE, run, entry, mark, run.start()));
    }

    public void ground(GroundContact hit) {
        var detail =
                new Sweep(
                        hit.side(),
                        hit.state().toString(),
                        List.of(),
                        0,
                        Optional.empty(),
                        OptionalDouble.empty(),
                        OptionalDouble.empty(),
                        OptionalDouble.of(hit.time()),
                        OptionalDouble.of(hit.time()),
                        Optional.of(hit.place()),
                        Optional.of(Vec3.atLowerCornerOf(hit.normal().getNormal())));
        event(
                Kind.GROUND,
                hit.blow(),
                null,
                "impact=" + hit.impact() + " speed=" + hit.speed() + " strength=" + hit.strength(),
                detail,
                -1,
                hit.phase(),
                hit.clip(),
                1);
    }

    public void sweep(Kind kind, Run run, Graph.Blow blow, Victim victim, Contact hit, double at) {
        var stroke =
                run.plan()
                        .profile()
                        .rules()
                        .map(r -> r.nodes().get(run.node()).blows().get(blow.id()));
        String surface = stroke.map(Profile.Stroke::surface).orElse(blow.edge());
        double phase = run.tick(at);
        var detail =
                new Sweep(
                        hit == null ? run.plan().side(run.part(), blow) : hit.side(),
                        surface,
                        List.of(),
                        blow.radius(),
                        victim == null
                                ? Optional.empty()
                                : Optional.ofNullable(victim.part()).map(Entity::getBoundingBox),
                        OptionalDouble.empty(),
                        OptionalDouble.empty(),
                        kind == Kind.SOLID ? OptionalDouble.of(at) : OptionalDouble.empty(),
                        hit == null ? OptionalDouble.empty() : OptionalDouble.of(at),
                        Optional.ofNullable(hit).map(Contact::place),
                        Optional.ofNullable(hit)
                                .map(Contact::normal)
                                .filter(n -> !n.equals(Vec3.ZERO)));
        event(kind, blow.id(), victim, "", detail, -1, phase, run.part().from() + phase, 1);
    }

    public void result(
            Kind kind,
            Run run,
            Graph.Blow blow,
            Victim victim,
            double at,
            boolean hurt,
            double health,
            double absorption) {
        Entity target = victim.owner();
        boolean measured = kind == Kind.RESULT && target instanceof LivingEntity;
        var detail =
                new Result(
                        "",
                        health,
                        measured ? ((LivingEntity) target).getHealth() : -1,
                        absorption,
                        measured ? ((LivingEntity) target).getAbsorptionAmount() : -1,
                        -1,
                        -1,
                        false,
                        Vec3.ZERO,
                        0,
                        "",
                        blow.cue());
        double phase = run.tick(at);
        event(
                kind,
                blow.id(),
                victim,
                hurt ? "" : "no_damage",
                detail,
                -1,
                phase,
                run.part().from() + phase,
                1);
    }
}
