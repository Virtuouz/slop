package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Swept;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.engine.GuardReply;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.combat.impl.move.travel.Past;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The blows of creatures against players, each judged by that player's line. They see a blade late,
 * and the server hears late how they got away. So it waits that long, then checks the blade against
 * the recorded pose for that stroke or the usual present box for moves without a pose. Nothing they
 * did meanwhile is taken back. Only on the server's thread.
 */
public final class Late {
    /** Players further away than this don't wait for anything. */
    private static final double AROUND = 128;

    /** Whom the blows of one move have met so far. */
    public static final class Met {
        private final Set<String> blows = new HashSet<>();
    }

    private record Waiting(Fighter fighter, Swept swept, Met met, List<ServerPlayer> players) {}

    /** Of one creature, the oldest first. */
    private static final class Pending {
        final LivingEntity body;
        final ServerLevel level;
        final List<Waiting> blows = new ArrayList<>();

        Pending(LivingEntity body, ServerLevel level) {
            this.body = body;
            this.level = level;
        }

        boolean there() {
            return body.isAlive() && !body.isRemoved() && body.level() == level;
        }
    }

    private record Hit(Waiting waiting, Contact contact) {}

    private static final Map<UUID, Pending> PENDING = new LinkedHashMap<>();

    private Late() {}

    /** The blades of a creature went these ways in the tick that ends now. */
    public static void swept(Fighter fighter, List<Swept> ways, Met met, long now) {
        LivingEntity body = fighter.body();
        if (!(body.level() instanceof ServerLevel level)) {
            return;
        }
        List<ServerPlayer> players =
                level.players().stream()
                        .filter(player -> player.isAlive() && player.closerThan(body, AROUND))
                        .toList();
        if (players.isEmpty()) {
            return;
        }
        Pending pending = PENDING.computeIfAbsent(body.getUUID(), id -> new Pending(body, level));
        for (Swept way : ways) {
            pending.blows.add(new Waiting(fighter, way, met, new ArrayList<>(players)));
        }
        judge(pending, now);
    }

    /** Once a tick, before the creatures move on. */
    public static void tick(long now) {
        for (Pending pending : List.copyOf(PENDING.values())) {
            judge(pending, now);
        }
    }

    /** What this creature has struck and nobody has felt yet never happened. */
    public static void drop(LivingEntity body) {
        PENDING.remove(body.getUUID());
        TRIALS.remove(body);
    }

    public static void clear() {
        PENDING.clear();
        TRIALS.clear();
    }

    /** Shared by immediate and delayed attempts in one visit. */
    public static final class Visit {
        private final Set<String> spent = new HashSet<>();
        // A newly placed block can end a delayed stroke even before the player crosses it.
        private final Set<String> stopped = new HashSet<>();
        private final Set<Integer> owners;

        public Visit() {
            this(new HashSet<>());
        }

        private Visit(Set<Integer> owners) {
            this.owners = owners;
        }

        /** Delayed contacts retain their own attempts and share the action limit. */
        public Visit continuation() {
            return new Visit(owners);
        }

        static String key(Run run, Graph.Blow blow) {
            var stroke =
                    run.plan()
                            .profile()
                            .rules()
                            .orElseThrow()
                            .nodes()
                            .get(run.node())
                            .blows()
                            .get(blow.id());
            return stroke.group().map(g -> "group/" + g).orElse("blow/" + blow.id());
        }

        public boolean reserve(Run run, Graph.Blow blow, int owner) {
            if (owners.size() >= 16 && !owners.contains(owner)) return false;
            owners.add(owner);
            return spent.add(key(run, blow) + "/" + owner);
        }
    }

    private record Event(
            double due,
            double original,
            boolean victim,
            int actor,
            double visit,
            int blow,
            int owner,
            int part,
            Runnable apply) {}

    /** One server tick. Resolve a half-open interval before any actor takes the next exit. */
    public static final class Order {
        private final PriorityQueue<Event> events =
                new PriorityQueue<>(
                        Comparator.comparingDouble(Event::due)
                                .thenComparingDouble(Event::original)
                                .thenComparing(Event::victim)
                                .thenComparingInt(Event::actor)
                                .thenComparingDouble(Event::visit)
                                .thenComparingInt(Event::blow)
                                .thenComparingInt(Event::owner)
                                .thenComparingInt(Event::part));

        public void add(
                Swept way,
                int actor,
                double time,
                long delay,
                int owner,
                int part,
                boolean victim,
                Runnable apply) {
            // Visits of one actor cannot overlap. Start orders them even across actions.
            Run run = way.run();
            events.add(
                    new Event(
                            time + delay,
                            time,
                            victim,
                            actor,
                            run.start(),
                            run.part().blows().indexOf(way.blow()),
                            owner,
                            part,
                            apply));
        }

        public void before(double until) {
            while (!events.isEmpty() && events.peek().due < until) {
                double due = events.peek().due;
                do {
                    events.remove().apply.run();
                } while (!events.isEmpty() && events.peek().due == due);
                GuardReply.flush();
            }
        }
    }

    private record Saved(
            WorldField world,
            Swept way,
            Visit visit,
            List<ServerPlayer> players,
            List<AABB> blocks,
            double eyes,
            ServerLevel level,
            BoxSweep.Wave wave) {}

    private static final Map<LivingEntity, List<Saved>> TRIALS = new LinkedHashMap<>();

    /** The path already ends at the original solid. Keep original eye clearance too. */
    public static void save(
            WorldField world, Swept way, Visit visit, Sweep.Result result, Order order) {
        AABB bounds = result.bounds();
        LivingEntity body = world.fighter().body();
        if (!(body.level() instanceof ServerLevel level)) return;
        var players =
                new ArrayList<>(
                        level.players().stream()
                                .filter(player ->
                                        player.isAlive() && player.closerThan(body, AROUND))
                                .toList());
        if (players.isEmpty()) return;
        var feet = way.footing();
        var eyes =
                new AABB(feet.at(way.from()).feet(), feet.at(way.until()).feet())
                        .move(0, world.eyes(), 0);
        var saved =
                new Saved(
                        world,
                        way,
                        visit,
                        players,
                        world.blocks(bounds.minmax(eyes)),
                        world.eyes(),
                        level,
                        result.wave());
        var list = TRIALS.computeIfAbsent(body, key -> new ArrayList<>());
        list.add(saved);
        judge(saved, list, feet.tick(), order);
    }

    public static boolean waiting() {
        return !TRIALS.isEmpty();
    }

    public static void collect(long now, Order order) {
        TRIALS.forEach((body, list) -> {
            for (Saved saved : list) judge(saved, list, now, order);
        });
    }

    public static void resolved() {
        TRIALS.values()
                .removeIf(list -> {
                    list.removeIf(saved -> saved.players.isEmpty());
                    return list.isEmpty();
                });
    }

    private static void judge(Saved saved, List<Saved> list, long now, Order order) {
        Fighter fighter = saved.world.fighter();
        LivingEntity body = fighter.body();
        if (!body.isAlive() || body.isRemoved() || body.level() != saved.level) {
            saved.players.clear();
            return;
        }
        Swept way = saved.way;
        long age = now - way.footing().tick();
        saved.players.removeIf(
                player -> !player.isAlive() || player.isRemoved() || player.level() != saved.level);
        String stroke = way.blow().id() + "/";
        saved.players.removeIf(player -> saved.visit.stopped.contains(stroke + player.getId()));
        var due = saved.players.stream().filter(player -> Past.delay(player) <= age).toList();
        if (due.isEmpty()) return;
        saved.players.removeAll(due);
        var scene = new Those(saved.world, fighter, due, way.footing().tick());
        var result =
                Sweep.trace(
                        body.getId(),
                        way.run(),
                        way.blow(),
                        way.footing(),
                        way.from(),
                        way.until(),
                        scene,
                        id -> true);
        if (result.stop() < way.until()) {
            for (ServerPlayer player : due) {
                saved.visit.stopped.add(stroke + player.getId());
                if (Live.on())
                    Sync.source(body, way.run())
                            .sweep(
                                    Kind.SOLID,
                                    way.run(),
                                    way.blow(),
                                    Live.Victim.of(way.run(), player),
                                    null,
                                    result.stop());
            }
        }
        List<Contact> contacts = result.contacts();
        // Replay only the original impact. A new obstruction can cancel it.
        if (saved.wave != null && result.stop() == way.until()) {
            contacts = new ArrayList<>(contacts);
            var sweep =
                    new BoxSweep(
                            body.getId(), way.run(), way.blow(), way.footing(), scene, id -> true);
            for (var target : scene.near(saved.wave.bounds()))
                sweep.splash(saved.wave, target, contacts);
        }
        for (Contact contact : contacts) {
            if (contact.time() >= result.stop()) {
                if (saved.wave == null || contact.time() != way.until()) continue;
                Vec3 origin = saved.wave.hit().place().add(0, 1e-6, 0);
                if (saved.blocks.stream()
                        .anyMatch(box ->
                                box.contains(origin)
                                        || box.clip(origin, contact.place()).isPresent())) continue;
            }
            Vec3 eyes = way.footing().at(contact.time()).feet().add(0, saved.eyes, 0);
            if (!way.run().plan().flies(way.run().part(), way.blow().track())
                    && saved.blocks.stream()
                            .anyMatch(box ->
                                    box.contains(eyes)
                                            || box.clip(eyes, contact.place()).isPresent()))
                continue;
            order.add(
                    way,
                    body.getId(),
                    contact.time(),
                    age,
                    contact.victim(),
                    contact.victim(),
                    true,
                    () -> {
                        if (TRIALS.get(body) != list
                                || !body.isAlive()
                                || body.isRemoved()
                                || body.level() != saved.level
                                || !fighter.able(way.run())) return;
                        if (saved.level.getEntity(contact.victim()) instanceof ServerPlayer victim
                                && victim.isAlive()
                                && due.contains(victim)
                                && fighter.aims(victim)
                                && saved.visit.reserve(way.run(), way.blow(), victim.getId())) {
                            Sync.strike(fighter, way.run(), way.blow(), contact, victim);
                        }
                    });
        }
    }

    private static void judge(Pending pending, long now) {
        UUID id = pending.body.getUUID();
        List<Hit> hits = new ArrayList<>();
        for (Waiting waiting : pending.blows) {
            // Whoever left, died or went to another dimension. A new life is another body.
            waiting.players.removeIf(player ->
                    !player.isAlive() || player.isRemoved() || player.level() != pending.level);
            long age = now - waiting.swept.footing().tick();
            List<ServerPlayer> due =
                    waiting.players.stream().filter(player -> Past.delay(player) <= age).toList();
            waiting.players.removeAll(due);
            if (!due.isEmpty() && pending.there()) {
                hits.addAll(meets(waiting, due));
            }
        }
        pending.blows.removeIf(waiting -> waiting.players.isEmpty());
        hits.sort(
                Comparator.comparingDouble((Hit hit) -> hit.contact.time())
                        .thenComparingInt(hit -> hit.contact.victim()));
        for (Hit hit : hits) {
            // A hit may have killed or stopped the creature, or done the same to the next victim.
            if (PENDING.get(id) != pending
                    || !pending.there()
                    || !hit.waiting.fighter.able(hit.waiting.swept.run())) {
                PENDING.remove(id, pending);
                return;
            }
            strike(pending, hit);
        }
        if (pending.blows.isEmpty() || !pending.there()) {
            PENDING.remove(id, pending);
        }
    }

    private static List<Hit> meets(Waiting waiting, List<ServerPlayer> due) {
        Swept way = waiting.swept;
        Fighter fighter = waiting.fighter;
        return Sweep.find(
                        fighter.body().getId(),
                        way.run(),
                        way.blow(),
                        way.footing(),
                        way.from(),
                        way.until(),
                        new Those(new WorldField(fighter), fighter, due, way.footing().tick()),
                        id -> !waiting.met.blows.contains(way.blow().id() + "/" + id))
                .stream()
                .map(contact -> new Hit(waiting, contact))
                .toList();
    }

    private static void strike(Pending pending, Hit hit) {
        Contact contact = hit.contact;
        Swept way = hit.waiting.swept;
        if (pending.level.getEntity(contact.victim()) instanceof ServerPlayer victim
                && victim.isAlive()
                && hit.waiting.met.blows.add(contact.blow() + "/" + contact.victim())) {
            Fighter fighter = hit.waiting.fighter;
            Sync.strike(fighter, way.run(), way.blow(), contact, victim);
        }
    }

    /** Only these players, with any recorded pose from the stroke. */
    private record Those(WorldField world, Fighter fighter, List<ServerPlayer> players, long tick)
            implements Sweep.Collision {
        @Override
        public List<Vec3> solid(Run run, Graph.Blow blow) {
            return world.solid(run, blow);
        }

        @Override
        public List<AABB> blocks(AABB bounds) {
            return world.blocks(bounds);
        }

        @Override
        public List<Target> near(AABB box) {
            return players.stream()
                    .filter(fighter::aims)
                    .flatMap(player -> Past.parts(fighter.body(), player, tick).stream())
                    .filter(target -> target.from().minmax(target.to()).intersects(box))
                    .toList();
        }

        @Override
        public boolean clear(Vec3 from, Vec3 to) {
            return world.clear(from, to);
        }

        @Override
        public double eyes() {
            return world.eyes();
        }
    }
}
