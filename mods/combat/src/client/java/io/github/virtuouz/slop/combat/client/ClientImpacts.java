package io.github.virtuouz.slop.combat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage.Reaction;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** A short reaction on top of the mob's own motion. Nothing here changes an entity. */
public final class ClientImpacts {
    private record Contact(ImpactMessage hit, double start, Vec3 point) {}

    private static final Map<LivingEntity, Contact> HURT = new WeakHashMap<>();
    private static final ArrayDeque<Contact> SPARKS = new ArrayDeque<>();
    private static double shook = -100;
    private static float strength;
    private static long ticks;

    private ClientImpacts() {}

    static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, game) -> {
            HURT.clear();
            SPARKS.clear();
            shook = -100;
        });
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (game.level == null || game.isPaused()) return;
            ticks++;
            HURT.values().removeIf(contact -> ticks - contact.start > 16);
            while (!SPARKS.isEmpty() && ticks - SPARKS.getFirst().start > 6) SPARKS.removeFirst();
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ClientImpacts::sparks);
    }

    static void receive(Minecraft game, ImpactMessage hit, boolean first) {
        if (game.level == null || game.player == null) return;
        float part = game.getTimer().getGameTimeDeltaPartialTick(false);
        if (first) {
            PlayerPoses.bite(game.player, part, ClientSettings.get().stop());
            shook = ticks + part;
            strength = hit.force();
        }
        if (!(game.level.getEntity(hit.target()) instanceof LivingEntity target)) return;
        var source = game.level.getEntity(hit.attacker());
        Vec3 toward =
                source == null
                        ? new Vec3(-hit.x(), 0, -hit.z())
                        : source.position()
                                .subtract(target.position())
                                .multiply(1, 0, 1)
                                .normalize();
        Vec3 point =
                target.getPosition(part)
                        .add(0, target.getBbHeight() * .65, 0)
                        .add(toward.scale(.51 * target.getBbWidth()));
        Contact contact = new Contact(hit, ticks + part, point);
        if (hit.reaction() != Reaction.NONE && ClientSettings.get().reactions() > 0)
            HURT.put(target, contact);
        if (ClientSettings.get().sparks() > 0) {
            if (SPARKS.size() == 64) SPARKS.removeFirst();
            SPARKS.addLast(contact);
        }
    }

    /** A vertical displacement of the eye, in blocks. */
    public static double shake(float part) {
        double age = ticks + part - shook;
        if (age <= 0 || age >= 3) return 0;
        double scale =
                Minecraft.getInstance().options.screenEffectScale().get()
                        * ClientSettings.get().shake();
        return scale * .024 * strength * Math.sin(age * 4.2) * Math.pow(1 - age / 3, 2);
    }

    public static void recoil(LivingEntity entity, PoseStack stack, float partial) {
        Contact contact = HURT.get(entity);
        if (contact == null || !entity.isAlive() || entity.isPassenger()) return;
        ImpactMessage hit = contact.hit;
        double t = ticks + partial - contact.start;
        double length =
                switch (hit.reaction()) {
                    case FALL -> 15;
                    case LIFT, THROW -> 10;
                    case STAGGER -> 8;
                    default -> 5;
                };
        if (t <= 0 || t >= length) return;
        double peak = hit.reaction() == Reaction.FALL ? 4 : 1.55;
        double part = t < peak ? t / peak : (length - t) / (length - peak);
        double pulse = part * part * (3 - 2 * part) * ClientSettings.get().reactions();
        double size = Math.min(1, entity.getBbHeight() / 1.8);
        double power = hit.force() * pulse;
        double away = size * power * (hit.reaction() == Reaction.THROW ? .38 : .06);
        double up = hit.reaction() == Reaction.LIFT ? .48 * size * power : 0;

        double angle =
                hit.reaction() == Reaction.FALL
                        ? pulse * (50 + 30 * hit.force())
                        : pulse * (4 + 23 * hit.force());
        // A broad body tipped about its feet would go through the ground.
        double width = entity.getBbWidth();
        angle *= Math.min(1, entity.getBbHeight() / width);
        up += Math.min(.25, width * .36) * Math.sin(Math.toRadians(angle));
        stack.translate(away * hit.x(), up, away * hit.z());
        stack.mulPose(
                new Quaternionf()
                        .rotationAxis((float) Math.toRadians(angle), hit.z(), 0, -hit.x()));
    }

    private static void sparks(WorldRenderContext context) {
        if (SPARKS.isEmpty() || context.consumers() == null || context.matrixStack() == null)
            return;
        var camera = context.camera();
        double now = ticks + context.tickCounter().getGameTimeDeltaPartialTick(false);
        VertexConsumer out = context.consumers().getBuffer(RenderType.lightning());
        for (Contact contact : SPARKS) {
            double age = now - contact.start;
            if (age < 0 || age > 5) continue;
            Vec3 center = contact.point.subtract(camera.getPosition());
            ImpactMessage hit = contact.hit;
            int count = (int) Math.round((7 + 9 * hit.force()) * ClientSettings.get().sparks());
            for (int i = 0; i < count; i++) {
                double angle = i * 2.4 + hit.number();
                double life = 1 - age / (3 + i % 3);
                if (life <= 0) continue;
                Vec3 direction =
                        new Vec3(
                                        Math.cos(angle) + hit.x() * .5,
                                        Math.sin(angle) - hit.tilt() * .38,
                                        Math.sin(i * 4) + hit.z() * .5)
                                .normalize();
                Vec3 point =
                        center.add(direction.scale(.09 + age * (.14 + .045 * (i % 4))))
                                .add(0, -.028 * age * age, 0);
                Vec3 width = point.cross(direction).normalize().scale(.032 * life);
                Vec3 tip = point.add(direction.scale(.34 * life));
                Vec3 tail = point.subtract(direction.scale(.13 * life));
                PoseStack.Pose pose = context.matrixStack().last();
                spark(out, pose, tail, 0);
                spark(out, pose, point.add(width), life);
                spark(out, pose, tip, 0);
                spark(out, pose, point.subtract(width), life);
            }
        }
    }

    private static void spark(VertexConsumer out, PoseStack.Pose pose, Vec3 point, double alpha) {
        out.addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
                .setColor(1F, .76F, .38F, (float) alpha);
    }
}
