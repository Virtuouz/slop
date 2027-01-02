package io.github.virtuouz.slop.combat.impl.weapon.chainsaber;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.*;

public final class ChainSaber implements WeaponRule {
    public interface Display {
        void install();
    }

    static {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().getEnvironmentType()
                == net.fabricmc.api.EnvType.CLIENT)
            ServiceLoader.load(Display.class, Display.class.getClassLoader())
                    .forEach(Display::install);
    }

    private static final LivePass.Part EDGE = new LivePass.Part("edge", 1, .029, 1, 1);

    private static final class Stroke {
        final Run run;
        final Map<Integer, LivePass> passes = new HashMap<>();
        double cursor;
        Stand previous;
        boolean rushed;

        Stroke(Run run) {
            this.run = run;
        }
    }

    private final Map<ServerPlayer, Stroke> strokes = new WeakHashMap<>();

    public String kind() {
        return "slop_combat:chain_saber";
    }

    @Override
    public Choice choose(ServerPlayer p, Run current, Steering keys) {
        if (current != null || keys.code() != 3 || !p.onGround() || p.isShiftKeyDown()) return null;
        var id = ResourceLocation.parse(kind() + (p.isSprinting() ? "/run" : "/walk"));
        return new Choice(new Branch(id, 0, true), null);
    }

    @Override
    public Window window(Run run) {
        return new Window(0, 1, 1);
    }

    @Override
    public void pressed(ServerPlayer p, Run run, PressResult result) {
        Stroke s = strokes.get(p);
        if (run != null && s != null && result == PressResult.DISCARDED) s.rushed = true;
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer p, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        return Resolution.MISS;
    }

    @Override
    public void entered(ServerPlayer p, Run run) {
        finish(p);
        var next = new Stroke(run);
        next.previous = Engine.standing(p).orElse(null);
        strokes.put(p, next);
    }

    @Override
    public void over(ServerPlayer p, Run run) {
        finish(p);
    }

    // Nodes can end between server ticks. Sweep only the unplayed fraction
    // of a completed pass. An interrupted swing never earns its future path.
    private void finish(ServerPlayer p) {
        var s = strokes.remove(p);
        if (s == null
                || s.previous == null
                || !p.isAlive()
                || heldByOther(p)
                || p.getServer().getTickCount() < s.run.end()) return;
        var last = new Stand(p.position(), s.previous.yaw(), s.previous.pitch());
        sweep(p, s, s.run, last, s.run.part().ticks());
    }

    private static Vec3[] edge(Run run, Stand stand, double at) {
        Vec3[] result = new Vec3[9];
        for (int i = 0; i < result.length; ++i)
            result[i] = run.world("cut" + i, Vec3.ZERO, stand, run.time(at));
        return result;
    }

    // The front half of the wheel sweeps between server samples. Intercept
    // the inbound flight segment, including a fast arrow crossing in one tick.
    private static void deflect(ServerPlayer p) {
        Vec3 front = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 center = p.position().add(0, 1, 0);
        for (var arrow :
                p.level().getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(6))) {
            if (arrow.getOwner() == p || arrow instanceof ThrownTrident) continue;
            Vec3 velocity = arrow.getDeltaMovement();
            Vec3 delta = arrow.position().subtract(center);
            if (velocity.dot(front) >= -.01 || delta.dot(front) <= 0) continue;
            double at = Math.clamp(-delta.dot(velocity) / velocity.lengthSqr(), 0, 1);
            Vec3 nearest = delta.add(velocity.scale(at));
            if (nearest.horizontalDistanceSqr() > 2.1 * 2.1 || Math.abs(nearest.y) > 1.25) continue;
            if (!p.hasLineOfSight(arrow)) continue;
            if (delta.horizontalDistanceSqr() > 2.1 * 2.1) {
                double low = 0, high = at;
                for (int i = 0; i < 12; i++) {
                    double u = (low + high) / 2;
                    if (delta.add(velocity.scale(u)).horizontalDistanceSqr() > 2.1 * 2.1) low = u;
                    else high = u;
                }
                arrow.setPos(arrow.position().add(velocity.scale(high)));
            }
            arrow.setOwner(p);
            arrow.setBaseDamage(0);
            arrow.setDeltaMovement(velocity.scale(-.82).add(.24 * front.z, .35, -.24 * front.x));
            arrow.hurtMarked = true;
        }
    }

    @Override
    public void tick(ServerPlayer p, Run run) {
        if (!p.isAlive() || heldByOther(p)) {
            strokes.remove(p);
            return;
        }
        var s = strokes.get(p);
        if (s == null || !s.run.sameVisit(run) || s.run.start() != run.start()) {
            s = new Stroke(run);
            strokes.put(p, s);
        }
        Stand stand = Engine.standing(p).orElse(null);
        if (stand == null) return;
        if (s.previous == null) s.previous = stand;
        double now = Math.min(run.part().ticks(), run.tick(p.getServer().getTickCount()));
        sweep(p, s, run, stand, now);
    }

    private static void sweep(ServerPlayer p, Stroke s, Run run, Stand stand, double now) {
        boolean shroud = run.node().equals("abilities");
        if (shroud) {
            if (now >= 3 && now < 63) deflect(p);
            s.cursor = now;
            s.previous = stand;
            return;
        }
        for (double t = s.cursor; t < now; ) {
            double b = Math.min(t + .25, now);
            double mid = (t + b) / 2;
            Graph.Blow blow =
                    run.part().blows().stream()
                            .filter(x -> mid >= x.at().first() && mid < x.at().end())
                            .findFirst()
                            .orElse(null);
            boolean wind = run.charge() != null && run.before() == 0 && mid >= 3;
            if (wind || blow != null) {
                Vec3[] old =
                        edge(run, s.previous.toward(stand, (t - s.cursor) / (now - s.cursor)), t);
                Vec3[] next =
                        edge(run, s.previous.toward(stand, (b - s.cursor) / (now - s.cursor)), b);
                List<LivePass.Segment> parts = new ArrayList<>();
                for (int i = 1; i <= 8; i++)
                    parts.add(new LivePass.Segment(EDGE, old[i - 1], old[i], next[i - 1], next[i]));
                int pass = wind ? (int) (mid / 7) : run.part().blows().indexOf(blow);
                double speed = old[8].distanceTo(next[8]) * 20 / (run.time(b) - run.time(t));
                // A clean follow-through can spend the momentum of a linked
                // late cut. An early repeat spoils the rest of this pass.
                double scale = Math.min(1.25, speed / 45);
                for (var hit :
                        s.passes.computeIfAbsent(pass, i -> new LivePass()).sweep(p, parts)) {
                    boolean boss = Immovable.is(hit.body());
                    double force =
                            switch (run.node()) {
                                case "main_2", "giant_2" -> boss ? 3.2 : 1.8;
                                case "main_3",
                                        "giant_3",
                                        "main_4",
                                        "giant_4",
                                        "main_5",
                                        "giant_5" ->
                                        boss ? 4.05 : 2.75;
                                default -> boss ? 1.55 : .85;
                            };
                    if (s.rushed) force = Math.min(force, boss ? 1.43 : .82);
                    hit.apply(
                            p,
                            force * scale * (wind ? .35 : blow.damage()),
                            wind ? 4 : blow.stagger());
                }
            }
            t = b;
        }
        s.cursor = now;
        s.previous = stand;
    }

    private boolean heldByOther(ServerPlayer player) {
        return !WeaponRule.held(player).kind().equals(kind());
    }
}
