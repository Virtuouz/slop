package io.github.virtuouz.slop.combat.impl.weapon.chainblade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.Impacts;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.hit.Strike;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Both spans use the same tension and movement test. */
public final class ChainBlade implements WeaponRule {
    public static final LivePass.Part EDGE = new LivePass.Part("blade", 2, .09, 1, 1);
    public static final LivePass.Part LINKS = new LivePass.Part("chain", 1, .028, .5, 2);

    private record Power(double damage, double immovableDamage, double staggerScale) {}

    private final WeaponSettings<Power> power =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.doubleRange(0, 100)
                                                    .fieldOf("damage")
                                                    .forGetter(Power::damage),
                                            Codec.doubleRange(0, 100)
                                                    .fieldOf("immovable_damage")
                                                    .forGetter(Power::immovableDamage),
                                            Codec.doubleRange(0, 100)
                                                    .fieldOf("stagger_scale")
                                                    .forGetter(Power::staggerScale))
                                    .apply(i, Power::new)));

    @Override
    public String kind() {
        return "slop_combat:chain_blade";
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity body) {
        return Resolution.MISS;
    }

    private record Span(Vec3 start, Vec3 end, double length) {
        Vec3 link(double u) {
            return length <= 0 ? start : WeaponActions.chain(start, end, length, u);
        }

        boolean tight() {
            // A gathered tail or a hanging bight cannot transmit a cut.
            return length > .15 && start.distanceTo(end) >= .94 * length;
        }

        void sweep(Span next, List<LivePass.Segment> parts) {
            if (!tight() || !next.tight()) return;
            int count = (int) Math.ceil(Math.max(length, next.length) * 10);
            Vec3 a = start, b = next.start;
            for (int i = 1; i <= count; i++) {
                var c = link((double) i / count);
                var d = next.link((double) i / count);
                if (Math.max(a.distanceToSqr(b), c.distanceToSqr(d)) > .0001)
                    parts.add(new LivePass.Segment(LINKS, a, c, b, d));
                a = c;
                b = d;
            }
        }
    }

    private record Frame(Vec3 heel, Vec3 point, Span inner, Span outer) {
        static Frame at(Run run, Stand stand, double time) {
            var base = run.world("blade", Vec3.ZERO, stand, time);
            var tip = run.world("tip", Vec3.ZERO, stand, time);
            var hand = run.world("chain_start", Vec3.ZERO, stand, time);
            var guide = run.world("chain_guide", Vec3.ZERO, stand, time);
            var end = run.world("chain_end", Vec3.ZERO, stand, time);
            var lengths = run.pose("chain_length", time).place();
            return new Frame(
                    base.lerp(tip, .30 / 1.43),
                    tip,
                    new Span(hand, guide, lengths.x),
                    new Span(guide, end, lengths.y));
        }

        void sweep(Frame next, List<LivePass.Segment> parts) {
            parts.add(new LivePass.Segment(EDGE, heel, point, next.heel, next.point));
            inner.sweep(next.inner, parts);
            outer.sweep(next.outer, parts);
        }
    }

    private static final class Cut {
        final Run run;
        final Map<UUID, LivePass.Hit> pending = new HashMap<>();
        final Set<UUID> scored = new HashSet<>();
        Stand previous;
        double force = 1;
        int early;
        boolean bent;
        double time;

        Cut(Run run, Stand stand) {
            this.run = run;
            previous = stand;
            time = run.start();
        }
    }

    private final Map<ServerPlayer, Cut> active = new WeakHashMap<>();

    private final Map<ServerPlayer, Integer> rushedUntil = new WeakHashMap<>();

    @Override
    public void pressed(ServerPlayer player, Run current, PressResult result) {
        Cut cut = active.get(player);
        if (result == PressResult.DISCARDED
                && current != null
                && cut != null
                && cut.run.sameVisit(current)
                && ++cut.early >= 2) {
            // Two premature pulls spoil the next wind-up, never a hit already in flight.
            rushedUntil.put(player, player.server.getTickCount() + 30);
        }
    }

    @Override
    public void tick(ServerPlayer player, Run run) {
        if (!player.isAlive() || WeaponRule.held(player) != this) {
            straighten(player, active.remove(player));
            return;
        }
        Stand stand = Engine.standing(player).orElse(null);
        if (stand == null || run.part().blows().isEmpty()) return;
        Cut cut = active.get(player);
        if (cut == null || !cut.run.sameVisit(run) || cut.run.start() != run.start()) {
            if (cut != null) {
                straighten(player, cut);
                if (cut.run.action() == run.action()) settle(player, cut);
            }
            cut = new Cut(run, stand);
            Integer rushed = rushedUntil.remove(player);
            if (rushed != null && rushed >= player.server.getTickCount()) cut.force = .45;
            active.put(player, cut);
        }
        double now = Math.min(player.server.getTickCount(), run.end());
        if (now <= cut.time) return;
        straighten(player, cut);
        var blow = run.part().blows().getFirst();
        double first = Math.max(cut.time, run.time(blow.at().first()));
        double last = Math.min(now, run.time(blow.at().end()));
        if (last > first) {
            var parts = new ArrayList<LivePass.Segment>();
            Frame prior = null;
            int steps = (int) Math.ceil((last - first) * 4);
            for (int i = 0; i <= steps; i++) {
                double t = first + (last - first) * i / steps;
                Frame frame =
                        Frame.at(
                                run,
                                cut.previous.toward(stand, (t - cut.time) / (now - cut.time)),
                                t);
                if (prior != null) prior.sweep(frame, parts);
                prior = frame;
            }
            for (var hit : new LivePass().sweep(player, parts)) {
                var id = hit.body().getUUID();
                if (cut.scored.contains(id)
                        || Knockdown.low(hit.body()) && hit.point().y > hit.body().getY() + .48)
                    continue;
                if (hit.part() == EDGE) {
                    cut.pending.remove(id);
                    cut.scored.add(id);
                    if (apply(player, blow, hit, cut.force)) cue(player, run, hit);
                } else if (cut.pending.putIfAbsent(id, hit) == null) {
                    cue(player, run, hit);
                    if (prior != null && !cut.bent) bend(player, cut, prior, hit);
                }
            }
        }
        cut.previous = stand;
        cut.time = now;
        if (now >= run.time(blow.at().end())) settle(player, cut);
    }

    // Socket ends follow the picture clock. The two corners ride the struck flank for one tick.
    private static void bend(ServerPlayer player, Cut cut, Frame f, LivePass.Hit hit) {
        boolean inner = f.inner.tight() && !f.outer.tight();
        Span span = inner ? f.inner : f.outer;
        if (span.length < .6) return;
        var axis = span.end.subtract(span.start).normalize();
        var side = new Vec3(-axis.z, 0, axis.x).normalize();
        var centre = hit.body().position();
        centre = new Vec3(centre.x, hit.point().y, centre.z);
        if (hit.point().subtract(centre).dot(side) < 0) side = side.scale(-1);
        double r = hit.body().getBbWidth() * .55;
        var flank = centre.add(side.scale(r));
        var a = flank.subtract(axis.scale(r));
        var b = flank.add(axis.scale(r));
        Cables.socket(
                player,
                0,
                inner ? "chain_start" : "chain_guide",
                span.start,
                a,
                (float) span.start.distanceTo(a));
        Cables.span(player, 1, a, b, (float) a.distanceTo(b));
        Cables.socket(
                player,
                2,
                inner ? "chain_guide" : "chain_end",
                span.end,
                b,
                (float) span.end.distanceTo(b));
        Span other = inner ? f.outer : f.inner;
        Cables.span(player, 3, other.start, other.end, (float) other.length);
        cut.bent = true;
    }

    private static void straighten(ServerPlayer player, Cut cut) {
        if (cut == null || !cut.bent) return;
        for (int slot = 0; slot < 4; slot++) Cables.span(player, slot, Vec3.ZERO, Vec3.ZERO, 0);
        cut.bent = false;
    }

    private void settle(ServerPlayer owner, Cut cut) {
        for (var hit : cut.pending.values()) {
            if (cut.scored.add(hit.body().getUUID()))
                apply(owner, cut.run.part().blows().getFirst(), hit, cut.force);
        }
        cut.pending.clear();
    }

    @Override
    public void over(ServerPlayer player, Run run) {
        Cut cut = active.get(player);
        if (cut != null && cut.run.sameVisit(run)) {
            straighten(player, active.remove(player));
            if (player.isAlive() && WeaponRule.held(player) == this) settle(player, cut);
        }
    }

    public boolean apply(ServerPlayer owner, Graph.Blow blow, LivePass.Hit hit) {
        return apply(owner, blow, hit, 1);
    }

    private boolean apply(ServerPlayer owner, Graph.Blow blow, LivePass.Hit hit, double force) {
        var tuning = power.get(owner);
        var body = hit.body();
        if (!body.isAlive()) return false;
        Vec3 velocity = body.getDeltaMovement();
        boolean landed =
                Strike.unprotected(
                        body,
                        () ->
                                hit.apply(
                                        owner,
                                        force
                                                * (Immovable.is(body)
                                                        ? tuning.immovableDamage
                                                        : tuning.damage)
                                                * blow.damage(),
                                        tuning.staggerScale * blow.stagger()));
        if (!Knockdown.active(body)) body.setDeltaMovement(velocity);
        return landed;
    }

    private static void cue(ServerPlayer player, Run run, LivePass.Hit hit) {
        boolean edge = hit.part() == EDGE;
        var p = hit.point();
        var level = player.serverLevel();
        level.playSound(
                null,
                p.x,
                p.y,
                p.z,
                edge ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                SoundSource.PLAYERS,
                .9f,
                edge ? 1.24f : .65f);
        if (!edge
                && hit.body() instanceof Mob mob
                && !WeaponSession.fixed(mob)
                && !Knockdown.active(mob)
                && mob.onGround()) {
            BodyPose.reel(mob, 2);
            var across = p.subtract(player.position()).cross(new Vec3(0, 1, 0)).normalize();
            if (across.dot(mob.position().subtract(p)) < 0) across = across.scale(-1);
            mob.push(across.x * .13, 0, across.z * .13);
        }
        Impacts.send(
                player,
                run.action(),
                0,
                hit.body(),
                edge ? 4 : 10,
                Impacts.Aim.along(p.subtract(player.position()).multiply(1, 0, 1), false));
    }
}
