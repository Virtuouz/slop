package io.github.virtuouz.slop.combat.impl.pose;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.Carry;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Local pose names within one solo or paired animation. No attack clock or events. */
public record Locomotion(List<Carry.Row> rows, Map<String, Map<Role, Loop>> poses) {
    public enum Role {
        FREE,
        SUPPORT,
        SHIELD,
        OCCUPIED,
        PAIR
    }

    record Key(double phase, double[] pose) {}

    public record Loop(
            List<Key> keys,
            @Nullable double[] fight,
            double[] block,
            double[] perfect,
            double period) {
        /** Smoothstep stops at each extreme, including across the seam. */
        public double[] at(double time, double stride, double moving, double fighting) {
            var first = keys.getFirst().pose;
            double[] result = first.clone();
            if (keys.size() > 1) {
                double phase = period > 0 ? time / period : stride;
                phase -= Math.floor(phase);
                int i = 0;
                while (i + 1 < keys.size() && keys.get(i + 1).phase <= phase) i++;
                var a = keys.get(i);
                var b = keys.get((i + 1) % keys.size());
                double t = (phase - a.phase) / ((b.phase == 0 ? 1 : b.phase) - a.phase);
                result = blend(a.pose, b.pose, t * t * (3 - 2 * t));
                if (period == 0 && moving < 1) result = blend(first, result, moving);
            }
            return fight == null || fighting == 0 ? result : blend(result, fight, fighting);
        }
    }

    static double[] blend(double[] a, double[] b, double t) {
        if (t <= 0) return a.clone();
        if (t >= 1) return b.clone();
        double[] result = a.clone();
        for (int i = 0; i < a.length; i++) result[i] += (b[i] - a[i]) * t;
        for (var weapon : Weapon.ALL) {
            var from = Leftover.frame(weapon.blade(a), weapon.edge(a));
            var to = Leftover.frame(weapon.blade(b), weapon.edge(b));
            var turn = from.slerp(to, (float) t);
            weapon.write(
                    result,
                    turn.transformUnitPositiveY(new Vector3f()),
                    turn.transformUnitPositiveX(new Vector3f()));
        }
        return result;
    }

    public Loop loop(String name, Role role) {
        return poses.get(name).get(role);
    }

    public boolean covers(List<Carry.Row> table) {
        return table.stream().allMatch(row -> poses.containsKey(row.pose()));
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new JsonParseException("locomotion: " + reason);
    }

    private static JsonObject object(JsonObject parent, String key) {
        check(parent.has(key) && parent.get(key).isJsonObject(), key + " must be an object");
        return parent.getAsJsonObject(key);
    }

    static Locomotion read(
            JsonObject json,
            boolean pair,
            double[] ready,
            double[] fight,
            double[] block,
            double[] perfect) {
        var data = object(json, "locomotion");
        check(Set.of("rows", "poses").containsAll(data.keySet()), "unknown field");
        var poses = object(data, "poses");
        check(poses.size() > 0 && poses.size() <= 64, "expected 1–64 poses");
        var all = new HashMap<String, Map<Role, Loop>>();
        for (String name : poses.keySet()) {
            check(name.matches("[a-z][a-z0-9_]{0,31}"), "bad name " + name);
            var source = object(poses, name).deepCopy();
            var variants = source.has("variants") ? object(source, "variants") : new JsonObject();
            source.remove("variants");
            var roles = new EnumMap<Role, Loop>(Role.class);
            var common = parse(source, ready, fight, block, perfect);
            for (var role : Role.values()) {
                if (pair == (role == Role.PAIR)) roles.put(role, common);
            }
            for (String key : variants.keySet()) {
                var role =
                        roles.keySet().stream()
                                .filter(r -> r.name().toLowerCase(Locale.ROOT).equals(key))
                                .findFirst()
                                .orElseThrow(() ->
                                        new JsonParseException(
                                                name + " incompatible variant " + key));
                roles.put(role, parse(object(variants, key), ready, fight, block, perfect));
            }
            if (pair) {
                var loop = roles.get(Role.PAIR);
                for (var key : loop.keys) paired(key.pose);
                if (loop.fight != null) paired(loop.fight);
                paired(loop.block);
                paired(loop.perfect);
            }
            all.put(name, Map.copyOf(roles));
        }
        List<Carry.Row> rows =
                data.has("rows")
                        ? Carry.ROWS
                                .parse(JsonOps.INSTANCE, data.get("rows"))
                                .getOrThrow(JsonParseException::new)
                        : List.of();
        var result = new Locomotion(rows, Map.copyOf(all));
        check(result.covers(rows), "missing pose");
        return result;
    }

    private static void paired(double[] pose) {
        check(
                pose[Channel.HOLD.at() + 2] == 0 && pose[Channel.EMPTY_ARM.at() + 3] == 0,
                "pair needs two independent grips");
    }

    private static Loop parse(
            JsonObject source, double[] ready, double[] fight, double[] block, double[] perfect) {
        check(
                Set.of("base", "pose", "cycle", "period", "fight", "block", "perfect")
                        .containsAll(source.keySet()),
                "unknown pose field");
        check(source.has("pose") != source.has("cycle"), "expected pose or cycle");
        double[] base = ready;
        if (source.has("base")) {
            check(
                    source.get("base").isJsonPrimitive()
                            && Set.of("ready", "fight").contains(source.get("base").getAsString()),
                    "bad base");
            if (source.get("base").getAsString().equals("fight")) base = fight;
        }
        List<Key> keys = new ArrayList<>();
        double period = 0;
        if (source.has("pose")) {
            check(!source.has("period"), "period needs cycle");
            keys.add(new Key(0, AnimationSet.pose(source, "pose", base)));
        } else {
            check(source.get("cycle").isJsonArray(), "cycle must be an array");
            var cycle = source.getAsJsonArray("cycle");
            check(cycle.size() >= 2 && cycle.size() <= 16, "expected 2–16 keys");
            for (var entry : cycle) {
                check(entry.isJsonObject(), "bad key");
                var key = entry.getAsJsonObject();
                check(key.keySet().equals(Set.of("phase", "pose")), "expected phase and pose");
                double phase = AnimationSet.number(key.get("phase"), "phase");
                check(
                        phase < 1 && (keys.isEmpty() ? phase == 0 : phase > keys.getLast().phase),
                        "invalid phase " + phase);
                keys.add(new Key(phase, AnimationSet.pose(key, "pose", base)));
            }
            if (source.has("period")) {
                period = AnimationSet.number(source.get("period"), "period");
                check(period >= 1 && period <= 1200, "period must be 1–1200 ticks");
            }
        }
        return new Loop(
                List.copyOf(keys),
                source.has("fight") ? AnimationSet.pose(source, "fight", fight) : null,
                AnimationSet.pose(source, "block", block),
                AnimationSet.pose(source, "perfect", perfect),
                period);
    }
}
