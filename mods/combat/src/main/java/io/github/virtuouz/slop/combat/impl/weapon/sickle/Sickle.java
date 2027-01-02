package io.github.virtuouz.slop.combat.impl.weapon.sickle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.ability.Grants;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.weapon.Head;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSettings;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class Sickle implements WeaponRule {
    private record Dash(int reach, int ticks) {}

    private static final ResourceLocation ID = ResourceLocation.parse("slop_combat:sickle");
    private final WeaponSettings<Dash> settings =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.intRange(1, 7)
                                                    .fieldOf("reach")
                                                    .forGetter(Dash::reach),
                                            Codec.intRange(1, 6)
                                                    .fieldOf("ticks")
                                                    .forGetter(Dash::ticks))
                                    .apply(i, Dash::new)));

    // A full hook bites in the direction of the cut. The ends of the arc only nick
    // bystanders. A broken chain already pays a flat glancing cut across its sweep.
    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        if (run.node().equals("recover")) return 1;
        var forward = Vec3.directionFromRotation(0, player.getYRot());
        var offset = victim.position().subtract(player.position());
        double across = Math.abs(forward.x * offset.z - forward.z * offset.x);
        if (across <= victim.getBbWidth() / 2 + .15) return 1;
        var from = player.position().add(0, .5, 0);
        var focus =
                Head.trace(
                                player,
                                from,
                                from.add(forward.scale(player.entityInteractionRange())),
                                .1)
                        .body();
        return focus == null || focus == victim ? 1 : .12;
    }

    private record Early(int action, double start, int count) {}

    private final Map<ServerPlayer, Early> early = new WeakHashMap<>();

    @Override
    public void pressed(ServerPlayer player, Run run, PressResult result) {
        if (run == null
                || result != PressResult.DISCARDED
                || !run.plan().id().getPath().equals("sickle/main")
                || run.part().links().isEmpty()
                || player.server.getTickCount() >= Rules.open(run) - 1) return;
        var last = early.get(player);
        int count =
                last != null && last.action == run.action() && last.start == run.start()
                        ? last.count + 1
                        : 1;
        early.put(player, new Early(run.action(), run.start(), count));
    }

    @Override
    public String redirect(ServerPlayer player, Run run) {
        var last = early.get(player);
        if (last == null
                || last.action != run.action()
                || last.start != run.start()
                || last.count < 2) return null;
        early.remove(player);
        return "recover";
    }

    @Override
    public Choice choose(
            ServerPlayer player, Run current, io.github.virtuouz.slop.combat.api.Steering keys) {
        if (current == null || !current.node().equals("dash") || !current.hurt()) return null;
        return new Choice(
                new Branch(ResourceLocation.parse("slop_combat:sickle/arrival"), 0, true), null);
    }

    private final Map<ServerPlayer, LivingEntity> aimed = new WeakHashMap<>();

    public Sickle() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) {
                if (Grants.active(player, ID)) shimmer(player);
            }
        });
    }

    private static void shimmer(ServerPlayer player) {
        var run = Engine.of(player).orElse(null);
        var stand =
                Engine.standing(player)
                        .orElseGet(() -> new Stand(player.position(), player.getYRot(), 0));
        var path = run == null ? null : run.plan().track(run.node(), "main");
        double u = (player.tickCount % 6) / 5.0;
        var point =
                path == null
                        ? new org.joml.Vector3d(-.39, 1.74 + .43 * u, .06 + .1 * u)
                        : path.at(run.part().from() + run.tick(player.server.getTickCount()))
                                .point(new Vec3(0, 0, -.52 - .43 * u));
        Vec3 p = stand.world(point, 0, 1.3);
        player.serverLevel()
                .sendParticles(
                        new DustParticleOptions(new Vector3f(.85f, .025f, .042f), .55f),
                        p.x,
                        p.y,
                        p.z,
                        1,
                        .01,
                        .01,
                        .01,
                        0);
    }

    @Override
    public String kind() {
        return ID.toString();
    }

    @Override
    public boolean canBegin(ServerPlayer player, ResourceLocation ability) {
        if (!ID.equals(ability)) return true;
        var dash = settings.get(player);
        return Grants.active(player, ID)
                && player.onGround()
                && !player.isUnderWater()
                && WeaponSession.of(player).dash(dash.reach(), dash.ticks(), false);
    }

    @Override
    public void ability(ServerPlayer player, ResourceLocation ability) {
        if (!ID.equals(ability)) return;
        Vec3 from = player.getEyePosition();
        var to = from.add(player.getLookAngle().scale(settings.get(player).reach()));
        aimed.put(player, Head.trace(player, from, to, 0).body());
    }

    @Override
    public void tick(ServerPlayer player, Run run) {
        if (!run.node().equals("dash") || run.hurt()) return;
        var target = aimed.get(player);
        if (target == null || !target.isAlive() || !player.hasLineOfSight(target)) {
            Engine.stop(player);
            return;
        }
        // Stride checks the landing. Also test the intervening floor so a
        // quick step cannot bridge a hole with both endpoints supported.
        var stand = Engine.standing(player).orElseThrow();
        var ahead = Vec3.directionFromRotation(0, (float) stand.yaw());
        double room = target.position().subtract(player.position()).dot(ahead) - 1.13;
        for (double d = .1; d <= Math.min(room, 1.65); d += .1) {
            var foot = player.getBoundingBox().move(ahead.scale(d)).move(0, -.2, 0);
            if (!player.level().getBlockCollisions(player, foot).iterator().hasNext()) {
                Engine.stop(player);
                return;
            }
        }
    }

    @Override
    public void over(ServerPlayer player, Run run) {
        early.remove(player);
        aimed.remove(player);
        if (run.node().equals("dash")) WeaponSession.of(player).close();
    }
}
