package io.github.virtuouz.slop.events;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;

/** One clock per world. All dates are seconds of play, never daylight or wall time. */
final class Director {
    enum Kind {
        BIG,
        SMALL
    }

    record Entry(Kind kind, int weight, int pauseSeconds) {}

    record Choice(String id, Entry entry, UUID anchor) {}

    record Member(UUID id, String dimension, double x, double y, double z) {
        boolean near(Member other, int radius) {
            double dx = x - other.x;
            double dy = y - other.y;
            double dz = z - other.z;
            return dimension.equals(other.dimension)
                    && dx * dx + dy * dy + dz * dz <= radius * radius;
        }
    }

    record Pace(int bigSeconds, int smallSeconds, int spreadPercent, int groupRest) {
        static final Pace DEFAULTS = new Pace(9600, 1800, 50, 1200);

        int gap(Kind kind, Random random, int pressure) {
            int mean = kind == Kind.BIG ? bigSeconds : smallSeconds;
            double spread = spreadPercent * (2 * random.nextDouble() - 1);
            return Math.max(1, (int) Math.round(mean * (100 + spread) / (100 + pressure)));
        }
    }

    long seed;
    long now;
    final Map<Kind, Long> dates = new EnumMap<>(Kind.class);
    final Map<Kind, String> last = new EnumMap<>(Kind.class);
    final Map<String, Long> pauses = new HashMap<>();
    final Map<UUID, Long> resting = new HashMap<>();
    final Map<UUID, Long> protectedUntil = new HashMap<>();

    Director(long seed) {
        this.seed = seed;
    }

    private Random draw() {
        var random = new Random(seed);
        seed = random.nextLong();
        return random;
    }

    private int ticks;

    boolean second(boolean online) {
        if (!online || ++ticks < 20) return false;
        ticks = 0;
        return true;
    }

    boolean advance() {
        now++;
        pauses.values().removeIf(end -> end <= now);
        resting.values().removeIf(end -> end <= now);
        protectedUntil.values().removeIf(end -> end <= now);
        return dates.isEmpty() || dates.get(Kind.BIG) <= now || dates.get(Kind.SMALL) <= now;
    }

    // Spend both dates before looking for candidates. A collision goes to the big event.
    Kind schedule(Pace pace, int pressure) {
        Kind due = null;
        for (var kind : Kind.values()) {
            var date = dates.get(kind);
            if (date != null && date > now) continue;
            if (date != null && due == null) due = kind;
            dates.put(kind, now + pace.gap(kind, draw(), pressure));
        }
        return due;
    }

    static List<List<UUID>> groups(List<Member> players, int radius) {
        var left = new ArrayList<>(players);
        var groups = new ArrayList<List<UUID>>();
        while (!left.isEmpty()) {
            var connected = new ArrayList<Member>();
            connected.add(left.removeLast());
            for (int i = 0; i < connected.size(); i++) {
                var current = connected.get(i);
                for (int j = left.size() - 1; j >= 0; j--)
                    if (current.near(left.get(j), radius)) connected.add(left.remove(j));
            }
            var ids = new ArrayList<UUID>();
            for (var member : connected) ids.add(member.id());
            groups.add(ids);
        }
        return groups;
    }

    long rest(List<UUID> group) {
        long until = now;
        for (var id : group) until = Math.max(until, resting.getOrDefault(id, now));
        return until - now;
    }

    // One ticket per group, then one weight per event, independent of party size.
    Choice choose(
            Kind kind, List<List<UUID>> groups, Function<List<UUID>, List<Choice>> candidates) {
        var random = draw();
        Collections.shuffle(groups, random);
        for (var group : groups) {
            if (kind == Kind.SMALL && rest(group) > 0) continue;
            Collections.shuffle(group, random);
            var options = candidates.apply(group);
            if (options.isEmpty()) continue;
            boolean avoidRepeat = options.size() > 1 && random.nextInt(20) != 0;
            long total = 0;
            Choice pick = null;
            for (var option : options) {
                if (avoidRepeat && option.id().equals(last.get(kind))) continue;
                total += option.entry().weight();
                if (random.nextLong(total) < option.entry().weight()) pick = option;
            }
            return pick;
        }
        return null;
    }

    void started(Choice pick, List<List<UUID>> groups, Pace pace) {
        var entry = pick.entry();
        last.put(entry.kind(), pick.id());
        if (entry.pauseSeconds() > 0) pauses.put(pick.id(), now + entry.pauseSeconds());
        if (entry.kind() == Kind.SMALL && pace.groupRest() > 0)
            for (var group : groups)
                if (group.contains(pick.anchor()))
                    for (var id : group) resting.put(id, now + pace.groupRest());
    }
}
