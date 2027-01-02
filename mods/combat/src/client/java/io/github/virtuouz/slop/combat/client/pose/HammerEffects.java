package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.client.ClientImpacts;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.effect.HeadCues;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.effect.HammerContact;
import io.github.virtuouz.slop.combat.impl.effect.HammerContact.Surface;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.core.api.fx.Fx;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Cosmetic sampling of a confirmed visit, including the part outside damaging windows. */
final class HammerEffects {
    private final Player player;
    private final Seen seen;
    private double sampled, nextSound, released;
    private boolean touching;
    private Vec3 last, dust, cut;
    private boolean heaved, lifted, landed;
    private double nextAir;

    HammerEffects(Player player, Seen seen, double first) {
        this.player = player;
        this.seen = seen;
        sampled = Math.max(first, seen.run().start());
    }

    private record Drum(Vec3 a, Vec3 b) {
        Vec3 center() {
            return a.lerp(b, .5);
        }

        Vec3 sole() {
            return HammerContact.sole(a, b);
        }
    }

    @Nullable
    private Drum drum(Run run, double t) {
        var edge = run.plan().graph().edges().get("head");
        double scale = run.ask().length(Graph.Side.MAIN);
        var stand = seen.stand(t);
        if (stand == null) return null;
        return new Drum(
                run.world("main", edge.getFirst().scale(scale), stand, t),
                run.world("main", edge.getLast().scale(scale), stand, t));
    }

    private boolean visible() {
        return ClientSettings.get().sparks() > 0
                && (player == Minecraft.getInstance().player
                        || ClientSettings.get().otherEffects());
    }

    void hit(double time, Vec3 point, Graph.Blow blow) {
        if (!visible()
                || (!blow.edge().equals("head") && !HeadCues.of(seen.run()).containsKey("air")))
            return;
        Run run = seen.run();
        Drum a = drum(run, time - .25), b = drum(run, time);
        if (a == null || b == null) return;
        Vec3 v = b.center().subtract(a.center()).scale(4);
        play(
                "hit",
                point,
                v,
                null,
                Math.clamp(.16 + v.length() * .58 * Math.sqrt(blow.damage()), .2, 1),
                0,
                0);
    }

    void frame(double now, float partial) {
        Run run = seen.run();
        var air = run.airPhase();
        boolean touchdown = !landed && air != null && run.ballistic() == null && !air.waiting(run);
        if (touchdown) landed = true;
        if (!visible()
                || player.distanceToSqr(
                                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())
                        > 48 * 48) {
            sampled = now;
            return;
        }
        var cues = HeadCues.of(run);
        sampled = Math.max(sampled, now - 2);
        // Confirmation can arrive after a late half turn has already finished locally.
        // Sample its closing interval once from the recorded feet on the corrected clock.
        if (touchdown) {
            double contact = run.time(air.landing());
            if (now - contact <= 4) sampled = Math.min(sampled, contact - 1);
        }
        while (sampled + .125 <= Math.min(now, run.end())) {
            sampled += .125;
            Drum before = drum(run, sampled - .125),
                    head = drum(run, sampled),
                    wind = drum(run, sampled - .5);
            if (before == null || head == null || wind == null) continue;
            Vec3 v = head.center().subtract(wind.center()).scale(2);
            if (v.lengthSqr() > 100) continue;
            Vec3 sole = head.sole(), from = before.sole();
            double tick = run.tick(sampled);
            if (air != null && run.ballistic() == null && (!landed || tick < air.fall())) continue;
            double weight = HammerContact.weight(run, tick);
            var swing = HammerContact.swing(run, tick);
            if (cues.containsKey("air")) {
                if (swing != null && sampled >= nextAir && v.length() > .1) {
                    Vec3 side = new Vec3(v.z, 0, -v.x).normalize();
                    for (int sign = -1; sign <= 1; sign += 2) {
                        var away = side.scale(sign);
                        play(
                                "air",
                                head.center().add(away.scale(.24)),
                                away,
                                null,
                                Math.min(1, v.length()),
                                0,
                                0);
                    }
                    nextAir = sampled + .75;
                }
                continue;
            }
            if (cues.containsKey("furrow") && !cues.containsKey("wake")) {
                if (!lifted && v.horizontalDistance() > .08) {
                    if (cut != null && v.y > .22) lifted = true;
                    else furrow(sole, .10);
                }
                continue;
            }
            if (swing != null && cues.containsKey("wake")) {
                boolean finish = swing.equals(run.part().blows().getLast());
                wake(head.center(), sole, v, finish, run.part().blows().indexOf(swing));
            } else {
                dust = null;
                cut = null;
            }
            // Subdivide the chord so a fast stroke won't hop over a stair or thin snow.
            int steps = Math.clamp((int) Math.ceil(from.distanceTo(sole) / .12), 1, 8);
            for (int i = 1; i <= steps; i++) {
                Vec3 p = from.lerp(sole, (double) i / steps);
                var surface = HammerContact.below(player.level(), p.add(0, .08, 0), .18);
                if (surface == null
                        || p.y - surface.point().y > HammerContact.clearance(cues.keySet())) {
                    if (sampled >= released) {
                        touching = false;
                        last = null;
                    }
                    continue;
                }
                Vec3 velocity = new Vec3(v.x, 2 * (sole.y - wind.sole().y), v.z);
                meet(surface, velocity, weight, partial);
            }
        }
    }

    /** Resample in blocks, so the veil stays connected even on the fastest turn. */
    private void wake(Vec3 center, Vec3 sole, Vec3 velocity, boolean finish, int lap) {
        double speed = velocity.horizontalDistance();
        if (speed < .12) return;
        if (dust == null || dust.distanceToSqr(center) > 4) dust = center;
        Vec3 delta = center.subtract(dust);
        double length = delta.horizontalDistance();
        double spacing = finish ? .29 : .35;
        for (double step = spacing; step <= length; step += spacing) {
            dust = dust.add(delta.scale(spacing / length));
            var floor = HammerContact.below(player.level(), dust, 3);
            if (floor != null && !floor.water())
                play(
                        "wake",
                        floor.point().lerp(dust, .43 + .07 * Math.sin(sampled * 4.3)),
                        velocity,
                        floor,
                        finish ? 1 : Math.clamp(speed * .41 + .09 * lap, .21, .52 + .14 * lap),
                        0,
                        0);
        }
        if (finish) furrow(sole, .68);
    }

    private void furrow(Vec3 sole, double clearance) {
        var floor = HammerContact.below(player.level(), sole.add(0, .28, 0), .28 + clearance);
        if (floor == null || floor.water()) {
            cut = null;
            return;
        }
        Vec3 point = floor.point();
        if (cut != null) {
            Vec3 path = point.subtract(cut);
            double span = path.horizontalDistance();
            if (span < .29) return;
            if (span < 1) {
                play("furrow", cut, path, floor, 1, 3, span);
                if (!heaved && HeadCues.of(seen.run()).containsKey("banks")) {
                    play("banks", point, path, floor, 1, 3, span);
                    heaved = true;
                }
            }
        }
        cut = point;
    }

    private void meet(Surface floor, Vec3 velocity, double weight, float partial) {
        Vec3 at = floor.point();
        var cues = HeadCues.of(seen.run());
        int grade =
                touching
                        ? 0
                        : HammerContact.impact(
                                seen.run(),
                                seen.run().tick(sampled),
                                velocity,
                                weight,
                                cues.keySet());
        released = sampled + .375;
        if (touching && last != null && last.distanceToSqr(at) < .0225) return;
        if (!touching && velocity.y > .05) return;
        boolean drag = touching && last != null && last.distanceToSqr(at) < 1;
        touching = true;
        var state = floor.state();
        if (floor.water()) {
            play("water", at, velocity, floor, .3 + .23 * grade, grade, 0);
        } else if (grade >= 2) {
            String cue = "blow";
            if (cues.containsKey("stake")) cue = "stake";
            else if (grade == 3)
                cue =
                        cues.containsKey("quake")
                                ? "quake"
                                : cues.containsKey("heave") ? "heave" : "slam";
            play(cue, at, velocity, floor, 1, grade, 0);
            if (grade == 3 && player == Minecraft.getInstance().player) {
                ClientImpacts.slam(partial);
                var pose = MovePoses.state(player);
                if (pose != null)
                    pose.halt.hold(
                            ClientRuns.now() - 1 + partial, .8 * ClientSettings.get().stop());
            }
        } else {
            Vec3 path = drag ? at.subtract(last) : velocity;
            double length = drag ? path.horizontalDistance() : .06;
            play(
                    state.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "stone" : "scratch",
                    drag ? last : at,
                    path,
                    floor,
                    grade == 1 ? .83 : .55,
                    grade,
                    length);
        }
        if (sampled >= nextSound || grade >= 2) {
            var sound = state.getSoundType();
            player.level()
                    .playLocalSound(
                            at.x,
                            at.y,
                            at.z,
                            floor.water()
                                    ? SoundEvents.PLAYER_SPLASH
                                    : grade >= 2 ? sound.getBreakSound() : sound.getHitSound(),
                            SoundSource.PLAYERS,
                            (float) ((.16 + .25 * grade) * ClientSettings.get().sparks()),
                            1.15F - .13F * grade,
                            false);
            nextSound = sampled + 3;
        }
        last = at;
    }

    private void play(
            String cue,
            Vec3 at,
            Vec3 direction,
            @Nullable Surface surface,
            double amount,
            int grade,
            double length) {
        var run = seen.run();
        var id = HeadCues.of(run).get(cue);
        if (id == null) return;
        float yaw =
                direction.horizontalDistanceSqr() < .0001
                        ? (float) seen.stand().yaw()
                        : (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        Fx.play(
                player.level(),
                id,
                at,
                yaw,
                true,
                (float) (amount * ClientSettings.get().sparks()),
                surface == null ? null : surface.state(),
                Map.of(
                        "pitch",
                        (float)
                                Math.toDegrees(
                                        Math.atan2(-direction.y, direction.horizontalDistance())),
                        "impact",
                        (float) grade,
                        "weapon",
                        (float) run.ask().length(Graph.Side.MAIN),
                        "spread",
                        HeadCues.of(run).containsKey("quake") ? 3F : 2.85F,
                        "heave",
                        HeadCues.of(run).containsKey("heave") ? 1.3F : 1F,
                        "distance_cut",
                        (float) length));
    }
}
