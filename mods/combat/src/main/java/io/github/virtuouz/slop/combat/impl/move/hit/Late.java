package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Swept;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.travel.Past;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The blows of creatures against players, each judged by that player's line. They see a blade late,
 * and the server hears late how they got away. So it waits that long, and then looks whether the
 * blade meets them where they are now. Nothing they did meanwhile is taken back. Only on the
 * server's thread.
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
        Pending pending =
                PENDING.computeIfAbsent(body.getUUID(), id -> new Pending(body, level));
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
    }

    public static void clear() {
        PENDING.clear();
    }

    private static void judge(Pending pending, long now) {
        UUID id = pending.body.getUUID();
        List<Hit> hits = new ArrayList<>();
        for (Waiting waiting : pending.blows) {
            // Whoever left, died or went to another dimension. A new life is another body.
            waiting.players.removeIf(
                    player ->
                            !player.isAlive()
                                    || player.isRemoved()
                                    || player.level() != pending.level);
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
                        new Those(new WorldField(fighter), fighter, due),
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
            boolean hurt = fighter.strike(way.run(), way.blow(), contact, victim);
            Sync.met(fighter, way.run(), contact, hurt);
        }
    }

    /** Only these players, where they are now. */
    private record Those(Field world, Fighter fighter, List<ServerPlayer> players)
            implements Field {
        @Override
        public List<Target> near(AABB box) {
            return players.stream()
                    .filter(fighter::aims)
                    .map(player -> Past.target(fighter.body(), player))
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
