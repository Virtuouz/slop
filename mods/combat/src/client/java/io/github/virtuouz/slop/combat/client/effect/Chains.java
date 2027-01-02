package io.github.virtuouz.slop.combat.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A pair of measured sockets and a slack length, sampled on the attack clock. */
public final class Chains {
    private record Touch(net.minecraft.world.entity.Entity victim, Vec3 local, long tick) {}

    private static final java.util.Map<net.minecraft.world.entity.Entity, Touch> touches =
            new java.util.WeakHashMap<>();

    public static void struck(
            net.minecraft.world.level.Level level,
            io.github.virtuouz.slop.combat.impl.move.Contact contact) {
        var attacker = level.getEntity(contact.attacker());
        var victim = level.getEntity(contact.victim());
        if (attacker == null || victim == null) return;
        touches.put(
                attacker,
                new Touch(
                        victim, contact.place().subtract(victim.position()), level.getGameTime()));
    }

    private static void contactSpan(
            WorldRenderContext context,
            Vec3 a,
            Vec3 b,
            double length,
            Vec3 point,
            double strength) {
        Vec3 line = b.subtract(a);
        double u =
                point == null ? 0 : point.subtract(a).dot(line) / Math.max(1e-6, line.lengthSqr());
        var offset = Vec3.ZERO;
        if (u > .03 && u < .97) {
            Vec3 at = WeaponActions.chain(a, b, length, u);
            if (at.distanceTo(point) < 1.1) {
                offset = point.subtract(at);
                // A taut chain may already run exactly through the contact.
                // Let it ride up two links over the body in that case.
                var tangent = line.normalize();
                var up = Math.abs(tangent.y) < .95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
                var normal = up.subtract(tangent.scale(up.dot(tangent))).normalize();
                double lift = offset.dot(normal);
                if (Math.abs(lift) < .18 && offset.lengthSqr() < .18 * .18)
                    offset = offset.add(normal.scale(.18 - lift));
                offset = offset.scale(strength);
            }
        }
        span(context, a, b, length, u, offset);
    }

    /** Optional geometry for a chain with a separate moving item at each end. */
    public interface Ends {
        boolean matches(net.minecraft.world.entity.player.Player player);

        void draw(WorldRenderContext context, net.minecraft.world.entity.player.Player player);

        default Vec3 loose(net.minecraft.world.entity.player.Player player, Vec3 grip) {
            return grip;
        }

        default void own(
                net.minecraft.world.entity.player.Player player,
                boolean main,
                org.joml.Vector3f hand,
                PoseStack stack,
                net.minecraft.client.renderer.MultiBufferSource out) {}
    }

    private static final java.util.List<Ends> ENDS =
            java.util.ServiceLoader.load(Ends.class, Ends.class.getClassLoader()).stream()
                    .map(java.util.ServiceLoader.Provider::get)
                    .toList();

    public static Ends ends(net.minecraft.world.entity.player.Player player) {
        for (var ends : ENDS) if (ends.matches(player)) return ends;
        return null;
    }

    private Chains() {}

    private static final Set<ResourceLocation> held = new HashSet<>();

    /** The hand renderer supplies both endpoints and all links for these items. */
    public static void heldLinks(ResourceLocation item) {
        held.add(item);
    }

    static boolean drawsWorldLinks(ResourceLocation item) {
        return !held.contains(item);
    }

    static void draw(WorldRenderContext context) {
        if (context.consumers() == null || context.matrixStack() == null) return;
        HarpoonLine.start();
        var camera = context.camera().getPosition();
        for (var player : context.world().players()) {
            if (!drawsWorldLinks(BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem())))
                continue;
            if (io.github.virtuouz.slop.combat.client.pose.DrawnChain.of(player) != null) continue;
            var custom = ends(player);
            if (custom != null) {
                custom.draw(context, player);
                continue;
            }
            var seen = ClientRuns.of(player.getId());
            float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
            if (DartLine.draw(context, player, partial)) continue;
            var touch = touches.get(player);
            double ageTicks =
                    touch == null ? 5 : context.world().getGameTime() - touch.tick + partial;
            if (ageTicks >= 5) touches.remove(player);
            var point =
                    ageTicks >= 5
                            ? null
                            : touch.victim.getPosition(partial).add(touch.local).subtract(camera);
            double strength = Math.clamp((5 - ageTicks) / 4, 0, 1);
            boolean live = false;
            for (var end : io.github.virtuouz.slop.combat.impl.weapon.Cables.view(player)) {
                long age = context.world().getGameTime() - end.tick();
                if (age > 4) continue;
                var start = end.start();
                Vec3 from =
                        start.socket().equals("hand")
                                ? player.getRopeHoldPosition(partial)
                                : seen == null || start.socket().isEmpty()
                                        ? null
                                        : seen.at(start.socket(), Vec3.ZERO, seen.now(partial));
                if (from == null) from = start.before().lerp(start.point(), age > 1 ? 1 : partial);
                var to = end.before().lerp(end.point(), age > 1 ? 1 : partial);
                if (HarpoonLine.render(context, player, end, partial, from, to)) {
                    live = true;
                    continue;
                }
                contactSpan(
                        context,
                        from.subtract(camera),
                        to.subtract(camera),
                        end.length(),
                        point,
                        strength);
                live = true;
            }
            if (live) continue;
            if (seen == null
                    || seen.run().track("chain_start") == null
                    || seen.run().track("chain_guide") == null
                    || seen.run().track("chain_end") == null
                    || seen.run().track("chain_length") == null) continue;
            double time = seen.now(context.tickCounter().getGameTimeDeltaPartialTick(false));
            var hand = seen.at("chain_start", Vec3.ZERO, time);
            var head = seen.at("chain_end", Vec3.ZERO, time);
            var guide = seen.at("chain_guide", Vec3.ZERO, time);
            if (hand == null || head == null || guide == null) continue;
            hand = hand.subtract(camera);
            guide = guide.subtract(camera);
            head = head.subtract(camera);
            var length = seen.run().pose("chain_length", time).place();
            contactSpan(context, hand, guide, length.x, point, strength);
            contactSpan(context, guide, head, length.y, point, strength);
        }
        HarpoonLine.finish();
        DartLine.finish();
    }

    static void span(
            WorldRenderContext context,
            Vec3 hand,
            Vec3 head,
            double length,
            double contact,
            Vec3 offset) {
        if (length <= 0) return;
        span(
                context.consumers().getBuffer(RenderType.lines()),
                context.matrixStack().last(),
                hand,
                head,
                length,
                contact,
                offset);
    }

    /** Draw between two sockets already transformed by the item and arm renderers. */
    public static void span(
            VertexConsumer out,
            PoseStack.Pose pose,
            Vec3 hand,
            Vec3 head,
            double length,
            double contact,
            Vec3 offset) {
        int count = Math.clamp((int) Math.ceil(length * 10), 1, 160);
        var previous = hand;
        // Transport one transverse axis along the curve so adjacent rings interlock.
        Vec3 axis = new Vec3(1, 0, 0);
        for (int i = 1; i <= count; i++) {
            double u = (double) i / count;
            var point = WeaponActions.chain(hand, head, length, u);
            if (offset != Vec3.ZERO) {
                // Keep both sockets fixed, including when the strike is near one end.
                // Preserve ring count, order and transported axis through the bend.
                double taper = u <= contact ? u / contact : (1 - u) / (1 - contact);
                point = point.add(offset.scale(taper * taper));
            }
            var delta = point.subtract(previous);
            if (delta.lengthSqr() < 1e-10) continue;
            var tangent = delta.normalize();
            if (Math.abs(tangent.dot(axis)) > .99)
                axis = Math.abs(tangent.y) < .9 ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1);
            var across = tangent.cross(axis).normalize();
            axis = across.cross(tangent);
            var width = (i % 2 == 0 ? axis : across).scale(.026);
            var a = previous.lerp(point, .13);
            var b = previous.lerp(point, .87);
            var near = previous.subtract(tangent.scale(.009));
            var far = point.add(tangent.scale(.009));
            line(out, pose, near, a.add(width), 0xff928879);
            line(out, pose, a.add(width), b.add(width), 0xffcec3a5);
            line(out, pose, b.add(width), far, 0xff928879);
            line(out, pose, far, b.subtract(width), 0xff514944);
            line(out, pose, b.subtract(width), a.subtract(width), 0xff393335);
            line(out, pose, a.subtract(width), near, 0xff514944);
            previous = point;
        }
    }

    static void line(VertexConsumer out, PoseStack.Pose pose, Vec3 a, Vec3 b, int color) {
        var normal = b.subtract(a).normalize();
        vertex(out, pose, a, normal, color);
        vertex(out, pose, b, normal, color);
    }

    private static void vertex(
            VertexConsumer out, PoseStack.Pose pose, Vec3 p, Vec3 normal, int color) {
        out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                .setColor(color)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
