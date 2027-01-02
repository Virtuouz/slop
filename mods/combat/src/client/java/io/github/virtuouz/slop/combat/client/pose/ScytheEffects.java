package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.effect.HeadCues;
import io.github.virtuouz.slop.combat.client.effect.SweptEdge;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.effect.HammerContact.Surface;
import io.github.virtuouz.slop.combat.impl.effect.Meetings;
import io.github.virtuouz.slop.combat.impl.effect.ScytheCut;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Profile;
import io.github.virtuouz.slop.combat.impl.pose.TrailStyles.Style;
import io.github.virtuouz.slop.core.api.fx.Fx;
import io.github.virtuouz.slop.core.api.gear.Gear;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The silver edge leaves narrow strips of its swept surface. No extrapolation beyond the tip. */
final class ScytheEffects {
    private record Sample(
            double time, Vec3 tip, Vec3 inside, Vec3 radial, double light, boolean contact) {}

    private record Slash(double time, Vec3 point, Vec3 direction, boolean pull) {}

    private final ArrayDeque<Sample> trail = new ArrayDeque<>();
    private final List<Slash> cuts = new ArrayList<>();
    private final Style style;
    private final Player player;
    private final Vec3 tint;
    private final double radius;
    private final Seen seen;
    private final List<Vec3> edge;
    private double time, now, nextChip;
    @Nullable private Vec3 last;

    ScytheEffects(Player player, Seen seen, double first) {
        this.player = player;
        style = TrailFiles.styles().player(Gear.identity(player.getMainHandItem()));
        this.seen = seen;
        tint = HeadCues.tint(seen.run());
        var run = seen.run();
        time = Math.max(run.start(), first);
        radius =
                run.part().blows().stream()
                        .filter(b -> b.edge().equals("edge") || b.edge().equals("point"))
                        .mapToDouble(Graph.Blow::radius)
                        .max()
                        .orElse(0);
        edge =
                run.plan().graph().edges().get("edge").stream()
                        .map(p -> p.scale(run.ask().length(Graph.Side.MAIN)))
                        .toList();
    }

    private boolean enabled() {
        return ClientSettings.get().sparks() > 0
                && (player == Minecraft.getInstance().player
                        || ClientSettings.get().otherEffects());
    }

    void frame(double clock) {
        now = clock;
        if (!enabled()
                || player.distanceToSqr(
                                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())
                        > 32 * 32) {
            time = clock;
            last = null;
            trail.clear();
            cuts.clear();
            return;
        }
        var run = seen.run();
        time = Math.max(clock - 2, time);
        while (time + .125 <= Math.min(clock, run.end())) {
            time += .125;
            var stand = seen.stand(time);
            if (stand == null) continue;
            Vec3[] p = new Vec3[edge.size()];
            for (int i = 0; i < p.length; i++) p[i] = run.world("main", edge.get(i), stand, time);
            var tip = p[p.length - 1];
            var previous = trail.peekFirst();
            double speed =
                    previous == null ? 0 : tip.distanceTo(previous.tip) / (time - previous.time);
            if (speed > 8) {
                trail.clear();
                last = null;
                speed = 0;
            }
            var radial = tip.subtract(run.world("main", Vec3.ZERO, stand, time));
            boolean common = style.profile() == Profile.THREAD;
            boolean contact = false;
            double light = ScytheCut.light(speed);
            if (!common) {
                if (!trail.isEmpty() && previous != null && time > previous.time) {
                    double heelSpeed = p[0].distanceTo(previous.inside) / (time - previous.time);
                    if (heelSpeed < 8) light = ScytheCut.light(Math.max(speed, heelSpeed));
                }
                double gain = 0;
                for (var blow : run.part().blows()) {
                    if (!blow.edge().equals("edge") && !blow.edge().equals("point")) continue;
                    double start = run.time(blow.at().first());
                    double end = run.time(blow.at().end());
                    if (time < start - .65 || time > end + .65) continue;
                    double strike =
                            run.time(
                                    blow.contact()
                                            .orElse((blow.at().first() + blow.at().end()) * .5));
                    contact |= Math.abs(time - strike) <= .065;
                    gain = Math.max(gain, blow == run.part().blows().getLast() ? 1 : .84);
                }
                if (gain > 0 && run.part().blows().getLast().id().equals("haul"))
                    light = Math.min(1, light * 1.45);
                light *= gain;
            }
            trail.addFirst(
                    new Sample(time, tip, common ? p[p.length - 2] : p[0], radial, light, contact));
            while (trail.size() > 41) trail.removeLast();
            score(p, speed);
        }
        cuts.removeIf(c -> ClientRuns.now() - c.time > 3);
    }

    private void score(Vec3[] points, double speed) {
        Surface hit = null;
        // Walk from the point back to the heel in intervals smaller than the clearance.
        for (int i = points.length - 1; i > 0 && hit == null; i--) {
            var a = points[i];
            var b = points[i - 1];
            int steps = Math.clamp((int) Math.ceil(a.distanceTo(b) / .13), 1, 12);
            for (int j = 0; j <= steps && hit == null; j++)
                hit =
                        ScytheCut.floor(
                                player.level(), a.lerp(b, (double) j / steps).add(0, -radius, 0));
        }
        if (hit == null) {
            last = null;
            return;
        }
        var at = hit.point();
        if (last != null) {
            Vec3 path = at.subtract(last);
            double span = path.horizontalDistance();
            if (span < .055) return;
            if (span < .65 && Math.abs(path.y) < .55) {
                play("cut", last, path, hit, span, speed);
                if (time >= nextChip) {
                    var above =
                            player.level().getBlockState(BlockPos.containing(at.add(0, .01, 0)));
                    boolean green =
                            hit.state().is(Blocks.GRASS_BLOCK)
                                    || above.is(BlockTags.CROPS)
                                    || above.is(Blocks.SHORT_GRASS)
                                    || above.is(Blocks.TALL_GRASS);
                    play(
                            green
                                    ? "grass"
                                    : speed < .86 && hit.state().is(BlockTags.MINEABLE_WITH_PICKAXE)
                                            ? "drag"
                                            : "chip",
                            at,
                            path,
                            hit,
                            span,
                            speed);
                    nextChip = time + .85;
                }
            }
        }
        last = at;
    }

    private void play(
            String cue,
            Vec3 at,
            Vec3 direction,
            @Nullable Surface floor,
            double length,
            double speed) {
        var id = HeadCues.of(seen.run()).get(cue);
        if (id == null) return;
        Fx.play(
                player.level(),
                id,
                at,
                (float) Math.toDegrees(Math.atan2(-direction.x, direction.z)),
                true,
                (float) (ClientSettings.get().sparks() * Math.clamp(.55 + speed * .5, .55, 1)),
                floor == null ? null : floor.state(),
                Map.of("distance_cut", (float) length, "speed_cut", (float) speed));
    }

    void hit(double t, Vec3 point, Graph.Blow blow, int victim) {
        if (!enabled() || !(blow.edge().equals("edge") || blow.edge().equals("point"))) return;
        var a = seen.at("main", edge.getLast(), t - .25);
        var b = seen.at("main", edge.getLast(), t);
        if (a == null || b == null || a.distanceToSqr(b) < 1e-8) {
            if (trail.size() < 2) return;
            b = trail.getFirst().tip;
            a = trail.getLast().tip;
        }
        var game = Minecraft.getInstance();
        var entity = player.level().getEntity(victim);
        var eye = game.gameRenderer.getMainCamera().getPosition();
        if (entity != null)
            point = Meetings.surface(entity.getBoundingBox().inflate(.065), eye, point);
        double at = ClientRuns.now() + game.getTimer().getGameTimeDeltaPartialTick(false);
        boolean pull = HeadCues.of(seen.run()).containsKey("pull_" + blow.id());
        Vec3 dir = pull ? player.getEyePosition().subtract(point) : b.subtract(a);
        if (dir.lengthSqr() < 1e-8) return;
        cuts.add(new Slash(at, point, dir.normalize(), pull));
        play(pull ? "pull_" + blow.id() : "hit", point, dir, null, 0, a.distanceTo(b) * 4);
    }

    void draw(WorldRenderContext context) {
        if (!enabled() || context.consumers() == null || context.matrixStack() == null) return;
        var eye = context.camera().getPosition();

        var pose = context.matrixStack().last();
        boolean common = style.profile() == Profile.THREAD;
        var out =
                context.consumers()
                        .getBuffer(common ? RenderType.lightning() : RenderType.debugQuads());
        boolean own = context.camera().getEntity() == player && !context.camera().isDetached();
        var sweep =
                common
                        ? null
                        : new SweptEdge(
                                out,
                                pose,
                                eye,
                                style,
                                ClientSettings.get().trail() * (own ? .22 : 1));
        double angle = 0;
        Sample prior = null;
        for (var sample : trail) {
            if (prior != null) {
                angle += ScytheCut.turn(prior.radial, sample.radial);
                if (!common) {
                    if (angle > Math.toRadians(200) || now - sample.time > style.sweepTicks())
                        break;
                    if (prior.light > 0 || sample.light > 0) {
                        sweep.section(
                                prior.tip,
                                prior.inside,
                                prior.time,
                                (now - prior.time) / style.sweepTicks(),
                                prior.light,
                                false,
                                prior.contact);
                        sweep.section(
                                sample.tip,
                                sample.inside,
                                sample.time,
                                (now - sample.time) / style.sweepTicks(),
                                sample.light,
                                true,
                                sample.contact);
                    }
                } else {
                    if (!ScytheCut.visible(now - sample.time, angle)) break;
                    for (int i = 0; i < 4; i++) {
                        strand(out, pose, eye, prior, i, false);
                        strand(out, pose, eye, sample, i, true);
                    }
                }
            }
            prior = sample;
        }
        if (cuts.isEmpty()) return;
        out = context.consumers().getBuffer(RenderType.lightning());
        for (var cut : cuts) {
            double age =
                    Math.clamp(
                            (ClientRuns.now()
                                            + context.tickCounter()
                                                    .getGameTimeDeltaPartialTick(false)
                                            - cut.time)
                                    / 2,
                            0,
                            1);
            if (age >= 1) continue;
            var axis = cut.direction;
            var middle = cut.point.subtract(eye);
            var side = middle.cross(axis).normalize();
            for (int i = 0; i < (cut.pull ? 3 : 1); i++) {
                Vec3 p =
                        middle.add(side.scale(.09 * (i - 1) * (cut.pull ? 1 : 0)))
                                .add(axis.scale(cut.pull ? .65 + age * .6 : 0));
                Vec3 w = side.scale((cut.pull ? .027 : .066) * (1 - age));
                vertex(out, pose, p.subtract(axis.scale(1.02)), 0);
                vertex(out, pose, p.add(w), 1 - age);
                vertex(out, pose, p.add(axis.scale(1.02)), 0);
                vertex(out, pose, p.subtract(w), 1 - age);
            }
        }
    }

    private void strand(
            VertexConsumer out, PoseStack.Pose pose, Vec3 eye, Sample s, int i, boolean reverse) {
        double fade = Math.clamp(1 - (now - s.time) / 4, 0, 1);
        double tear = .5 + .5 * Math.sin(5 * s.time + 2 * i) * Math.cos(2.3 * s.time - i);
        double width = fade * (.2 + .8 * s.light);
        double outer = i == 0 ? 0 : width * (i * .22 + .07 * tear);
        double inner = outer + width * (i == 0 ? .21 : .15 * tear);
        double alpha = ClientSettings.get().trail() * s.light * fade * (i == 0 ? 1 : .74 * tear);
        var a = s.tip.lerp(s.inside, outer).subtract(eye);
        var b = s.tip.lerp(s.inside, inner).subtract(eye);
        vertex(out, pose, reverse ? b : a, alpha * (reverse ? .32 : 1));
        vertex(out, pose, reverse ? a : b, alpha * (reverse ? 1 : .32));
    }

    private void vertex(VertexConsumer out, PoseStack.Pose pose, Vec3 at, double alpha) {
        out.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor((float) tint.x, (float) tint.y, (float) tint.z, (float) alpha);
    }
}
