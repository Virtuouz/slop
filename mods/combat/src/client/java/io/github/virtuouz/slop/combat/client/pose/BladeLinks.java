package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.effect.Chains;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.weapon.Cables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The left hand holds the end. The right guides the links during payout. */
public final class BladeLinks extends DrawnChain {
    public BladeLinks() {
        var previous = MovePoses.guardPose;
        MovePoses.guardPose =
                (player, partial) -> {
                    var other = previous.sample(player, partial);
                    if (other != null || !(of(player) instanceof BladeLinks)) return other;
                    WaitingPose.contact(player);
                    return WaitingPose.sample(player, partial);
                };
    }

    private BladeLinks(boolean sample) {}

    @Override
    protected String item() {
        return "slop_weapons:chain_blade";
    }

    @Override
    protected DrawnChain frame() {
        return new BladeLinks(true);
    }

    @Override
    Clip opening() {
        return Clips.get(ResourceLocation.parse("slop_combat:chain_blade/main"));
    }

    private final PoseStack.Pose pose = new PoseStack().last();
    private VertexConsumer out;
    private Vec3 flank;

    private void span(Vec3 a, Vec3 b, double slack) {
        var axis = b.subtract(a);
        double length = axis.length() + slack;
        if (length < .0001) return;
        var offset = Vec3.ZERO;
        double u = 0;
        if (flank != null && axis.lengthSqr() > .36) {
            u = flank.subtract(a).dot(axis) / axis.lengthSqr();
            if (u > .06 && u < .94 && flank.distanceTo(a.lerp(b, u)) < .85)
                offset = flank.subtract(a.lerp(b, u));
        }
        Chains.span(out, pose, a, b, length, u, offset);
    }

    @Override
    protected void draw(
            Player player, MultiBufferSource buffers, Vec3 palm, Vec3 grip, Vec3 tip, boolean own) {
        out = buffers.getBuffer(RenderType.lines());
        // The metal eye spans y=-4 to -1. Its centre is 3.5 texels above the grip.
        double extent =
                switch (form) {
                    case 3 -> Math.sqrt(677);
                    case 4, 5 -> 27;
                    case 2 -> Math.sqrt(577);
                    default -> 24;
                };
        var ring = grip.lerp(tip, 3.5 / extent);
        var client = Minecraft.getInstance();
        float partial = client.getTimer().getGameTimeDeltaPartialTick(false);
        var seen = ClientRuns.of(player.getId());
        double slack = own ? .09 : .25;
        if (seen != null && seen.run().track("chain_length") != null) {
            double time = seen.now(partial);
            var run = seen.run();
            if (!own) {
                for (var end : Cables.view(player))
                    if (end.slot() == 1 && player.level().getGameTime() - end.tick() <= 1)
                        flank =
                                end.start()
                                        .point()
                                        .lerp(end.point(), .5)
                                        .subtract(
                                                client.gameRenderer.getMainCamera().getPosition());
                for (var blow : run.part().blows()) {
                    if (time < run.time(blow.at().first()) || time > run.time(blow.at().end()))
                        continue;
                    var n = tip.subtract(grip).normalize();
                    for (var p : new Vec3[] {grip.lerp(tip, .24), tip})
                        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                                .setColor(255, 249, 221, 255)
                                .setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
                    break;
                }
            }
            var lengths = run.pose("chain_length", time).place();
            if (run.node().contains("near")) {
                var start = seen.at("chain_start", Vec3.ZERO, time);
                var hand = seen.at("chain_guide", Vec3.ZERO, time);
                if (start != null && hand != null && lengths.x > .01) {
                    var tail = start.subtract(hand);
                    if (own)
                        tail =
                                new Vec3(
                                        client.gameRenderer
                                                .getMainCamera()
                                                .rotation()
                                                .transformInverse(tail.toVector3f()));
                    span(palm, palm.add(tail), Math.max(0, lengths.x - tail.length()));
                }
            } else if (guide != null && MovePoses.isLoose(player, true)) {
                span(palm, guide, Math.clamp(lengths.x - palm.distanceTo(guide), 0, .24));
                span(guide, ring, Math.clamp(lengths.y - guide.distanceTo(ring), 0, .04));
                return;
            } else if (own && MovePoses.isLoose(player, true)) {
                slack = .005;
            }
        }
        span(palm, ring, slack);
    }
}
