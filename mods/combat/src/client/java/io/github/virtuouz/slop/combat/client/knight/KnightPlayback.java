package io.github.virtuouz.slop.combat.client.knight;

import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.KnightClock;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.net.KnightCue;
import net.minecraft.client.player.AbstractClientPlayer;

final class KnightPlayback {
    int support() {
        return stride.support();
    }

    double steps() {
        return stride.cycles * 2;
    }

    KnightBody.Preview phase(double now) {
        return new KnightBody.Preview(clip.isEmpty() ? stance : clip, (now - start) * speed);
    }

    private final Footwork stride = new Footwork();
    private Run visit;
    private int planned = -1;
    private String clip = "", stance = "idle";
    private double speed = 1, start, until;
    private boolean guarding, planted;
    private KnightMotion.Pose from, previous;

    private void play(String name, double offset, double now) {
        from = previous;
        clip = name;
        start = now - offset / speed;
        planted = name.equals("Stand-Behind-Me") && offset == 0;
        until =
                planted
                        ? now + 80
                        : start + (KnightMotion.clips.get(name).length - 1) / (4 * speed);
        transition = now;
    }

    private double transition, caught = Double.NEGATIVE_INFINITY;
    private float force;

    void cue(KnightCue cue, double now) {
        if (cue.clip().isEmpty()) {
            if (planted && cue.damage() > 0) {
                caught = now;
                force = Math.min(1, .45f + cue.damage() * .11f);
            }
            return;
        }
        speed = KnightClock.rate(cue.tempo());
        play(cue.clip(), cue.offset() < 0 ? KnightClock.at(cue.clip(), 0) : cue.offset(), now);
    }

    private void sword(AbstractClientPlayer p, float partial, double now) {
        var seen = ClientRuns.of(p.getId());
        if (seen == null) return;
        var run = seen.run();
        if (visit != null && visit.sameVisit(run) || run.part().blows().isEmpty()) return;
        double time = seen.now(partial);
        if (time < run.start() || time >= run.end()) return;
        visit = run;
        var name =
                switch (run.node()) {
                    case "rim" -> "Backhand";
                    case "thrust" -> "High-Thrust";
                    case "bash" -> "Step-Bash";
                    default -> "Falling-Cut";
                };
        speed = KnightClock.rate(run.ask().tempo());
        play(
                name,
                KnightClock.at(name, 0)
                        + (time - run.time(run.part().blows().getFirst().at().first())) * speed,
                now);
    }

    KnightMotion.Pose sample(AbstractClientPlayer p, float partial, float yaw) {
        double now = p.tickCount + (double) partial;
        boolean guard = p.isUsingItem() && p.getUseItem() == p.getOffhandItem();
        if (guard && !guarding && now >= until) play("Raise", 0, now);
        guarding = guard;
        sword(p, partial, now);
        if (now >= until) clip = "";
        double tick = (now - start) * speed;
        var root =
                new net.minecraft.world.phys.Vec3(p.xOld, p.yOld, p.zOld)
                        .lerp(p.position(), partial);
        if (planned != p.tickCount) {
            planned = p.tickCount;
            stride.tick(
                    Guard.KNIGHT,
                    p.position(),
                    yaw,
                    p.isShiftKeyDown(),
                    at -> {
                        if (!p.onGround()) return p.getY();
                        var pos =
                                net.minecraft.core.BlockPos.containing(at.x, p.getY() - .01, at.z);
                        var shape = p.level().getBlockState(pos).getCollisionShape(p.level(), pos);
                        return shape.isEmpty()
                                ? p.getY()
                                : pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                    });
        }
        stance = guard ? "guard" : "idle";
        if (clip.isEmpty()) {
            var base =
                    stride.draw(
                            root,
                            yaw,
                            (float) Math.toRadians(p.getViewXRot(partial)),
                            partial,
                            p.isShiftKeyDown(),
                            now,
                            null,
                            0);
            if (previous != null && until > 0 && now - until < 4) {
                if (transition < until) {
                    from = previous;
                    transition = until;
                }
                base = from.mix(base, ease((now - until) / 4));
            }
            return previous = base;
        }
        var goal =
                planted ? stand(tick, (now - caught) * speed, force) : KnightMotion.at(clip, tick);
        if (clip.equals("Ram")) goal = glide(goal);
        if (!planted
                && !clip.equals("Ram")
                && !clip.equals("Charge")
                && !clip.equals("Shield-Drop")
                && !clip.equals("Advance"))
            goal = stride.draw(root, yaw, 0, partial, false, now, goal, 1);
        if (from != null && now - transition < 3)
            goal = from.mix(goal, ease((now - transition) / 3));
        return previous = goal;
    }

    // Hold still between actual impacts. Replay the first authored compression per blow.
    static KnightMotion.Pose stand(double tick, double age, float force) {
        double contact = KnightClock.at("Stand-Behind-Me", 1);
        var hold = KnightMotion.at("Stand-Behind-Me", Math.min(tick, contact));
        if (age < 0 || age >= 16) return hold;
        return hold.mix(
                KnightMotion.at("Stand-Behind-Me", contact + age),
                force * ease(age / 1.5) * ease((16 - age) / 6));
    }

    // A single low brace for the entire slide. No switching supports on the rush.
    private static KnightMotion.Pose glide(KnightMotion.Pose drawn) {
        var brace = KnightMotion.at("Ram", 0);
        var a = drawn.points().clone();
        var q = drawn.rotations().clone();
        var shift = brace.points()[0].subtract(a[0]);
        for (int i = 0; i < 18; i++)
            a[i] = i >= 7 && i <= 9 || i >= 14 && i <= 16 ? brace.points()[i] : a[i].add(shift);
        q[4] = brace.rotations()[4];
        q[5] = brace.rotations()[5];
        return new KnightMotion.Pose(a, q);
    }

    static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * t * (10 + t * (6 * t - 15));
    }
}
