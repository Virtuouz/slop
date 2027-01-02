package io.github.virtuouz.slop.combat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.effect.HeadCues;
import io.github.virtuouz.slop.combat.client.effect.MoveTrails;
import io.github.virtuouz.slop.combat.client.effect.Pain;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import io.github.virtuouz.slop.combat.impl.effect.Meetings;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage;
import io.github.virtuouz.slop.combat.impl.net.ImpactMessage.Reaction;
import io.github.virtuouz.slop.combat.impl.pose.Recoil;
import io.github.virtuouz.slop.core.client.MobRecoil;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A short reaction on top of the mob's own motion. All of it is only seen. */
public final class ClientImpacts {
    // How far the legs of a struck mob may swing, 1 being a run, and for how many ticks.
    private static final float STRIDE = 0.4F;
    private static final int STEADY = 8;

    // How hard a blow looks if the server didn't say it.
    private static final float PLAIN = 0.3F;

    private record Struck(ImpactMessage hit, double start) {}

    /** Sparks at a place, thrown toward x and z. */
    private record Burst(
            Vec3 point, double start, int number, double x, double z, double tilt, double force) {}

    // The newest is last. Blows of one move may follow each other faster than a mob recovers.
    private static final Map<LivingEntity, List<Struck>> HURT = new WeakHashMap<>();
    private static final ArrayDeque<Burst> SPARKS = new ArrayDeque<>();
    private static final Meetings MOVES = new Meetings();
    private static double shook = -100;
    private static float strength;
    private static long ticks;

    private ClientImpacts() {}

    static void register() {
        MobRecoil.provide(ClientImpacts::recoil);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, game) -> {
            HURT.clear();
            SPARKS.clear();
            MOVES.clear();
            Pain.clear();
            shook = -100;
        });
        ClientRuns.onContact(ClientImpacts::met);
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (game.level == null || game.isPaused()) return;
            ticks++;
            arrive(ticks);
            MOVES.unanswered(ticks).forEach(blow -> plain(game, blow));
            HURT.values()
                    .removeIf(hits -> {
                        hits.removeIf(struck -> ticks - struck.start > 16);
                        return hits.isEmpty();
                    });
            HURT.forEach((mob, hits) -> steady(mob, hits.getLast()));
            while (!SPARKS.isEmpty() && ticks - SPARKS.getFirst().start > 6) SPARKS.removeFirst();
        });
        WorldRenderEvents.START.register(context ->
                arrive(ticks + context.tickCounter().getGameTimeDeltaPartialTick(false)));
        WorldRenderEvents.AFTER_ENTITIES.register(ClientImpacts::sparks);
    }

    /** Whoever turns red now also has their legs flung apart by the game. */
    private static void arrive(double time) {
        if (Pain.show(time)) {
            HURT.forEach((mob, hits) -> steady(mob, hits.getLast()));
        }
    }

    /** Exactly when and where a move's blow met somebody. How hard comes right after it. */
    private static void met(ContactMessage message) {
        Minecraft game = Minecraft.getInstance();
        if (!message.hurt() || game.level == null || game.player == null) return;
        var contact = message.contact();
        Seen seen = ClientRuns.of(contact.attacker());
        Run run = seen == null ? null : seen.run();
        float part = game.getTimer().getGameTimeDeltaPartialTick(false);
        if (contact.blow().equals("special_0")
                && run != null
                && run.plan().id().getPath().equals("dagger/special")
                && game.level.getEntity(contact.attacker())
                        instanceof net.minecraft.world.entity.player.Player player
                && game.level.getEntity(contact.victim()) instanceof LivingEntity victim)
            io.github.virtuouz.slop.combat.client.pose.MovePoses.hooked(
                    player, victim, contact.action());
        double wait = Meetings.wait(contact, run, ClientRuns.now() - 1 + part);
        double at = ticks + part + wait;
        MOVES.hurt(contact, Meetings.place(run, contact.blow()), ticks, at);
        Pain.met(contact.attacker(), contact.victim(), at);
        if (contact.attacker() == game.player.getId()) {
            var duration = MOVES.hold(contact, run);
            if (duration.isEmpty()) return;
            MoveTrails.hold(
                    game.player,
                    contact.time(),
                    duration.getAsDouble() * ClientSettings.get().stop());
            shook = at;
            strength = PLAIN;
        }
    }

    private static boolean blade(int attacker) {
        Seen seen = ClientRuns.of(attacker);
        return seen != null && HeadCues.scythe(seen.run());
    }

    /** Blows of which nobody said how hard they were, such as a creature's. */
    private static void plain(Minecraft game, Meetings.Plain blow) {
        if (ClientSettings.get().sparks() <= 0) return;
        Contact contact = blow.contact();
        if (blade(contact.attacker())) return;
        var camera = game.gameRenderer.getMainCamera();
        if (contact.victim() == camera.getEntity().getId() && !camera.isDetached()) return;
        var source = game.level.getEntity(contact.attacker());
        Vec3 away =
                source == null
                        ? Vec3.ZERO
                        : contact.place().subtract(source.position()).multiply(1, 0, 1).normalize();
        Vec3 point = seen(game, contact.attacker(), contact.victim(), contact.place());
        spark(new Burst(point, blow.at(), contact.action(), away.x, away.z, 0, PLAIN));
    }

    private static Vec3 seen(Minecraft game, int attacker, int victim, Vec3 place) {
        var source = game.level.getEntity(attacker);
        var target = game.level.getEntity(victim);
        var seen = ClientRuns.of(attacker);
        if (source != null
                && target != null
                && seen != null
                && seen.run() != null
                && seen.run().plan().id().getPath().equals("dagger/special")
                && seen.run().node().equals("boss_hook")) {
            // The broad collision hull extends past the visible chest.
            var normal =
                    source.position().subtract(target.position()).multiply(1, 0, 1).normalize();
            return target.position()
                    .add(normal.scale(.30 * target.getBbWidth()))
                    .add(0, Math.clamp(place.y - target.getY(), .1, target.getBbHeight() - .1), 0);
        }
        return source == null || target == null
                ? place
                : Meetings.surface(
                        target.getBoundingBox(),
                        new Vec3(source.getX(), place.y, source.getZ()),
                        place);
    }

    private static void spark(Burst burst) {
        if (SPARKS.size() == 64) SPARKS.removeFirst();
        SPARKS.addLast(burst);
    }

    /**
     * @param swings whether it may be the first hit of the own swing, which is asked only if it
     *     belongs to no move
     */
    static void receive(Minecraft game, ImpactMessage hit, BooleanSupplier swings) {
        if (game.level == null || game.player == null) return;
        float part = game.getTimer().getGameTimeDeltaPartialTick(false);
        var answer = MOVES.impact(hit.attacker(), hit.number(), hit.blow(), hit.target());
        if (answer.kind() != Meetings.Kind.ALONE) {
            if (hit.attacker() == game.player.getId() && shook > ticks - 2) strength = hit.force();
        } else if (swings.getAsBoolean()) {
            PlayerPoses.bite(game.player, part, ClientSettings.get().stop());
            shook = ticks + part;
            strength = hit.force();
        }
        double at = answer.kind() == Meetings.Kind.MET ? answer.at() : ticks + part;
        if (!(game.level.getEntity(hit.target()) instanceof LivingEntity target)) return;
        if (hit.reaction() != Reaction.NONE && ClientSettings.get().reactions() > 0) {
            Struck struck = new Struck(hit, at);
            HURT.computeIfAbsent(target, mob -> new ArrayList<>()).add(struck);
            steady(target, struck);
        }
        if (ClientSettings.get().sparks() > 0
                && !blade(hit.attacker())
                && answer.kind() != Meetings.Kind.LATE) {
            Vec3 point =
                    answer.place() != null
                            ? seen(game, hit.attacker(), hit.target(), answer.place())
                            : front(game, hit, target, part);
            spark(new Burst(point, at, hit.number(), hit.x(), hit.z(), hit.tilt(), hit.force()));
        }
    }

    /** Where a swing, which has no exact place, meets a body: on the side of who strikes. */
    private static Vec3 front(Minecraft game, ImpactMessage hit, LivingEntity target, float part) {
        var source = game.level.getEntity(hit.attacker());
        Vec3 toward =
                source == null
                        ? new Vec3(-hit.x(), 0, -hit.z())
                        : source.position()
                                .subtract(target.position())
                                .multiply(1, 0, 1)
                                .normalize();
        return target.getPosition(part)
                .add(0, target.getBbHeight() * .65, 0)
                .add(toward.scale(.51 * target.getBbWidth()));
    }

    /** The game has the legs of whatever is hurt fly apart, up to a split. */
    private static void steady(LivingEntity mob, Struck struck) {
        var legs = mob.walkAnimation;
        if (ticks - struck.start < STEADY && legs.speed() > STRIDE) {
            legs.setSpeed(STRIDE);
            // Also for the picture between this tick and the last.
            legs.update(STRIDE, 1);
        }
    }

    public static void slam(float partial) {
        shook = ticks + partial;
        strength = .85F;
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

    private static @Nullable MobRecoil recoil(LivingEntity entity, float partial) {
        List<Struck> hits = HURT.get(entity);
        if (hits == null || !entity.isAlive() || entity.isPassenger()) return null;
        double yaw = Math.toRadians(Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot));
        MobRecoil all = null;
        for (Struck struck : hits) {
            double age = ticks + partial - struck.start;
            if (age <= 0 || age >= 11) continue;
            MobRecoil one = recoil(struck.hit, age, yaw);
            // Another blow adds to what is left of the last, or the body would jump back first.
            all = all == null ? one : both(all, one);
        }
        return all;
    }

    private static MobRecoil recoil(ImpactMessage hit, double age, double yaw) {
        float side = (float) (hit.x() * Math.cos(yaw) + hit.z() * Math.sin(yaw));
        float back = (float) (hit.x() * Math.sin(yaw) - hit.z() * Math.cos(yaw));
        float force = (float) (ClientSettings.get().reactions() * Math.sqrt(hit.force()));
        return new MobRecoil(
                side,
                back,
                hit.tilt(),
                force * Recoil.pulse(age, 0),
                force * Recoil.pulse(age, .3),
                force * Recoil.pulse(age, .72),
                force * Recoil.pulse(age, 1));
    }

    private static MobRecoil both(MobRecoil a, MobRecoil b) {
        float of = a.head() + a.shoulder() + a.arms() + a.hips();
        float and = b.head() + b.shoulder() + b.arms() + b.hips();
        float part = of + and < 1e-6F ? 1 : and / (of + and);
        return new MobRecoil(
                Mth.lerp(part, a.side(), b.side()),
                Mth.lerp(part, a.back(), b.back()),
                Mth.lerp(part, a.down(), b.down()),
                either(a.head(), b.head()),
                either(a.shoulder(), b.shoulder()),
                either(a.arms(), b.arms()),
                either(a.hips(), b.hips()));
    }

    private static float either(float a, float b) {
        return a + b - a * b;
    }

    private static void sparks(WorldRenderContext context) {
        if (SPARKS.isEmpty() || context.consumers() == null || context.matrixStack() == null)
            return;
        var camera = context.camera();
        double now = ticks + context.tickCounter().getGameTimeDeltaPartialTick(false);
        VertexConsumer out = context.consumers().getBuffer(RenderType.lightning());
        for (Burst burst : SPARKS) {
            double age = now - burst.start;
            if (age < 0 || age > 5) continue;
            Vec3 center = burst.point.subtract(camera.getPosition());
            double distance = center.lengthSqr();
            if (distance > 32 * 32) continue;
            int count = (int) Math.round((7 + 9 * burst.force) * ClientSettings.get().sparks());
            if (distance > 12 * 12) count = (count + 2) / 3;
            for (int i = 0; i < count; i++) {
                double angle = i * 2.4 + burst.number;
                double life = 1 - age / (3 + i % 3);
                if (life <= 0) continue;
                Vec3 direction =
                        new Vec3(
                                        Math.cos(angle) + burst.x * .5,
                                        Math.sin(angle) - burst.tilt * .38,
                                        Math.sin(i * 4) + burst.z * .5)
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
