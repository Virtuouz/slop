package io.github.virtuouz.slop.combat.impl.weapon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Submit all live segments together at each sample. Start a fresh pass on reversal. */
public final class LivePass {
    public record Part(String id, int priority, double radius, double damage, double stagger) {
        public static final Codec<Part> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.STRING.fieldOf("id").forGetter(Part::id),
                                        Codec.INT.fieldOf("priority").forGetter(Part::priority),
                                        Codec.doubleRange(.001, 4)
                                                .fieldOf("radius")
                                                .forGetter(Part::radius),
                                        Codec.doubleRange(0, 100)
                                                .fieldOf("damage")
                                                .forGetter(Part::damage),
                                        Codec.doubleRange(0, 100)
                                                .fieldOf("stagger")
                                                .forGetter(Part::stagger))
                                .apply(i, Part::new));
    }

    public record Segment(Part part, Vec3 oldBase, Vec3 oldTip, Vec3 base, Vec3 tip) {}

    public record Hit(LivingEntity body, Part part, Vec3 point, double fraction) {
        public boolean apply(ServerPlayer owner, double damage, double stagger) {
            if (!Targets.sweptUp(owner, body) || owner.level() != body.level()) return false;
            var source = owner.damageSources().playerAttack(owner);
            if (part.damage * damage > 0 && !body.hurt(source, (float) (part.damage * damage)))
                return false;
            if (body instanceof Mob mob) Stagger.add(mob, owner, stagger * part.stagger);
            if (body instanceof ServerPlayer player)
                Stagger.add(player, source, stagger * part.stagger);
            return true;
        }
    }

    private final Set<UUID> hit = new HashSet<>();

    static Vec3 clip(ServerPlayer owner, Vec3 a, Vec3 b) {
        return owner.level()
                .clip(
                        new ClipContext(
                                a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner))
                .getLocation();
    }

    private final Map<LivingEntity, Hit> best = new LinkedHashMap<>();

    public List<Hit> sweep(ServerPlayer owner, List<Segment> segments) {
        collect(owner, segments);
        return finish();
    }

    /** Defer dispatch when a later blade contact can outrank an earlier chain touch. */
    public void collect(ServerPlayer owner, List<Segment> segments) {
        for (var s : segments) {
            var part = s.part;
            var bounds =
                    new AABB(s.oldBase, s.oldTip)
                            .minmax(new AABB(s.base, s.tip))
                            .inflate(part.radius);
            var bodies =
                    owner.level()
                            .getEntitiesOfClass(
                                    LivingEntity.class,
                                    bounds,
                                    body ->
                                            !hit.contains(body.getUUID())
                                                    && Targets.sweptUp(owner, body));
            if (bodies.isEmpty()) continue;
            double distance = Math.max(s.oldBase.distanceTo(s.base), s.oldTip.distanceTo(s.tip));
            int steps = Math.clamp((int) Math.ceil(distance / part.radius), 1, 4096);
            for (int i = 0; i <= steps; i++) {
                double fraction = (double) i / steps;
                Vec3 a = s.oldBase.lerp(s.base, fraction);
                if (clip(owner, owner.getEyePosition(), a).distanceToSqr(a) > 1e-6) continue;
                Vec3 b = clip(owner, a, s.oldTip.lerp(s.tip, fraction));
                for (var body : bodies) {
                    Hit was = best.get(body);
                    if (was != null && was.part.priority >= part.priority) continue;
                    var box = body.getBoundingBox().inflate(part.radius);
                    Vec3 p = box.contains(a) ? a : box.clip(a, b).orElse(null);
                    if (p != null) best.put(body, new Hit(body, part, p, fraction));
                }
            }
        }
    }

    public List<Hit> finish() {
        best.keySet().forEach(body -> hit.add(body.getUUID()));
        var hits =
                best.values().stream()
                        .sorted(
                                Comparator.comparingDouble(Hit::fraction)
                                        .thenComparingInt(h -> h.body.getId()))
                        .toList();
        best.clear();
        return hits;
    }
}
