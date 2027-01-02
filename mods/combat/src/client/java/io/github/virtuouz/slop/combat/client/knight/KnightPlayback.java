package io.github.virtuouz.slop.combat.client.knight;

import io.github.virtuouz.slop.combat.client.ShieldFrames;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.KnightClock;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.net.KnightCue;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;

final class KnightPlayback {
    int support() {
        return stride.support();
    }

    double steps() {
        return stride.cycles * 2;
    }

    KnightBody.Preview phase(double now) {
        return new KnightBody.Preview(clip.isEmpty() ? stance : clip, sampleTime(now));
    }

    private final Footwork stride = new Footwork();
    private Run visit;
    private int planned = -1;
    private String clip = "", stance = "idle";
    private double ramDistance;
    private double speed = 1, start, until, overlap;
    private boolean guarding, planted;
    private KnightMotion.Pose from, previous;

    private void play(String name, double offset, double now) {
        from = previous;
        overlap = 0;
        ramDistance = 0;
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
        // A catch during the carry still blocks damage. Keep the low rush pose
        // until travel ends instead of playing a stationary catch over the glide.
        if (cue.offset() < 0 && now < until && (clip.equals("Ram") || clip.equals("Bash"))) return;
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
        // Consecutive links are overlapping excerpts from a single drawing.
        // Preserve its velocity when a press lands on the authored splice.
        double splice =
                switch (clip + "/" + name) {
                    case "Falling-Cut/Backhand", "Backhand/High-Thrust" -> 10;
                    case "High-Thrust/Step-Bash" -> 8.75;
                    default -> Double.NaN;
                };
        double outgoing = (now - start) * speed - splice;
        speed = KnightClock.rate(run.ask().tempo());
        play(
                name,
                KnightClock.at(name, 0)
                        + (time - run.time(run.part().blows().getFirst().at().first())) * speed,
                now);
        double drift = outgoing - (now - start) * speed;
        if (Math.abs(drift) <= .25001) {
            from = null;
            overlap = drift;
        }
    }

    private double sampleTime(double now) {
        double tick = (now - start) * speed;
        // Integer server boundaries can differ by a quarter tick. Meet the next
        // contact on its own clock, absorbing that difference over the lead-in.
        if (!clip.isEmpty() && overlap != 0)
            tick += overlap * (1 - ease(tick / KnightClock.at(clip, 0)));
        return tick;
    }

    KnightMotion.Pose sample(AbstractClientPlayer p, float partial, float yaw) {
        double now = p.tickCount + (double) partial;
        boolean guard = p.isUsingItem() && p.getUseItem() == p.getOffhandItem();
        if (guard && !guarding && now >= until) play("Raise", 0, now);
        guarding = guard;
        sword(p, partial, now);
        if (clip.equals("Ram")) until = ShieldFrames.slideEnd(p, until);
        if (now >= until) clip = "";
        double tick = sampleTime(now);
        var root =
                new net.minecraft.world.phys.Vec3(p.xOld, p.yOld, p.zOld)
                        .lerp(p.position(), partial);
        if (planned != p.tickCount) {
            planned = p.tickCount;
            stride.tick(
                    Guard.KNIGHT,
                    p.position(),
                    yaw,
                    p instanceof LocalPlayer local
                            && local.input.forwardImpulse == 0
                            && local.input.leftImpulse == 0,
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
        if (clip.equals("Ram")) {
            ramDistance = Math.max(ramDistance, ShieldFrames.rushDistance(p, partial));
            goal = rush(goal, ramDistance);
        }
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

    // The rush can wait for contact. Drive the legs with displayed travel while
    // the shoulders and shield stay on the attack clock.
    static KnightMotion.Pose rush(KnightMotion.Pose drawn, double distance) {
        var frames = KnightMotion.clips.get("Ram");
        distance = Math.clamp(distance, 0, frames[frames.length - 1].points()[18].z);
        int frame = 0;
        while (frame + 1 < frames.length && frames[frame + 1].points()[18].z < distance) frame++;
        var legs = frames[frame];
        if (frame + 1 < frames.length) {
            double start = legs.points()[18].z;
            double span = frames[frame + 1].points()[18].z - start;
            if (span > 0) legs = KnightMotion.at("Ram", (frame + (distance - start) / span) / 4);
        }
        var a = drawn.points().clone();
        var q = drawn.rotations().clone();
        var shift = legs.points()[0].subtract(a[0]);
        for (int i = 0; i < 18; i++)
            a[i] = i >= 7 && i <= 9 || i >= 14 && i <= 16 ? legs.points()[i] : a[i].add(shift);
        q[4] = legs.rotations()[4];
        q[5] = legs.rotations()[5];
        return new KnightMotion.Pose(a, q);
    }

    static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * t * (10 + t * (6 * t - 15));
    }
}
