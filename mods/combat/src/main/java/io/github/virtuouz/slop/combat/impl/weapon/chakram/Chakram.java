package io.github.virtuouz.slop.combat.impl.weapon.chakram;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

public final class Chakram implements WeaponRule {
    private record Settings(double bonus, double miss, double rebound, double drive) {}

    private final WeaponSettings<Settings> settings =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.doubleRange(0, 1)
                                                    .fieldOf("step_bonus")
                                                    .forGetter(Settings::bonus),
                                            Codec.doubleRange(0, 8)
                                                    .fieldOf("miss_distance")
                                                    .forGetter(Settings::miss),
                                            Codec.doubleRange(0, 3)
                                                    .fieldOf("rebound")
                                                    .forGetter(Settings::rebound),
                                            Codec.doubleRange(1, 2)
                                                    .fieldOf("drive")
                                                    .forGetter(Settings::drive))
                                    .apply(i, Settings::new)));
    private static final float[] PITCH = {.75f, 1, 1.26f, 1.498f, 1.782f, 2};

    private static final class Play {
        final ItemStack grip;
        final Rally rally = new Rally();
        Vec3 receiver, start, route;
        double due = Double.POSITIVE_INFINITY;
        boolean airborne, special, spentBank;
        int slideUntil = -1, recoverUntil = -1;
        int premature;
        Vec3 previousFeet;
        double retreat;
        boolean choseEntry, choseCut;

        Play(ServerPlayer player) {
            grip = player.getMainHandItem();
            previousFeet = player.position();
        }
    }

    private final Map<ServerPlayer, Play> plays = new IdentityHashMap<>();

    public Chakram() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> plays.clear());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) {
                if (player.isShiftKeyDown() && player.isAlive()) retrieve(player);
            }
            for (var player : List.copyOf(plays.keySet())) {
                var play = plays.get(player);
                if (!player.isAlive() || player.isRemoved()) plays.remove(player);
                else if (play.grip != player.getMainHandItem()
                        || server.getTickCount() > play.due + CombatConfig.get().holdTicks())
                    lose(player, play);
            }
        });
    }

    @Override
    public String kind() {
        return "slop_combat:chakram";
    }

    @Override
    public void pressed(ServerPlayer owner, Run run, PressResult result) {
        Play play = plays.get(owner);
        if (play != null
                && run != null
                && result == PressResult.DISCARDED
                && owner.server.getTickCount() < run.end() - 1) play.premature++;
    }

    @Override
    public float incoming(ServerPlayer owner, DamageSource source, float loss) {
        var play = plays.get(owner);
        if (play != null
                && loss > 0
                && source.getEntity() instanceof LivingEntity mob
                && io.github.virtuouz.slop.core.impl.gear.Harm.isBoss(mob)) {
            // Only the positional test follows boss recoil. The link still needs a fresh input.
            play.slideUntil = owner.server.getTickCount() + 16;
            // Trading before the first catch costs the unbuilt momentum.
            // A rally already under way recovers as the slide ends.
            play.recoverUntil =
                    Math.max(
                            play.recoverUntil,
                            owner.server.getTickCount() + (play.rally.steps == 0 ? 60 : 16));
        }
        return loss;
    }

    @Override
    public void entered(ServerPlayer player, Run run) {
        var play = plays.computeIfAbsent(player, Play::new);
        if (play.airborne) {
            boolean hold = run.charge() != null;
            double delay = run.start() - play.due - (hold ? CombatConfig.get().holdTicks() - 1 : 0);
            double miss = player.position().subtract(play.receiver).horizontalDistance();
            boolean sliding = player.server.getTickCount() <= play.slideUntil;
            boolean crossed =
                    Rally.crossed(
                            play.route.horizontalDistance(),
                            player.position().subtract(play.start).dot(play.route.normalize()));
            boolean redirect = run.node().contains("_cast") && !run.node().endsWith("cast0");
            boolean finish = run.node().endsWith("_finish");
            if (!play.rally.catchAt(
                    delay,
                    miss,
                    crossed,
                    sliding,
                    play.premature,
                    hold || redirect || finish || play.special,
                    play.grip == player.getMainHandItem(),
                    player.isAlive())) {
                lose(player, play);
                return;
            }
            player.serverLevel()
                    .playSound(
                            null,
                            player.blockPosition(),
                            SoundEvents.AMETHYST_BLOCK_CHIME,
                            SoundSource.PLAYERS,
                            1.4f,
                            PITCH[play.rally.steps]);
            if (play.special) play.rally.steps = 0;
        }
        play.airborne = false;
        play.due = Double.POSITIVE_INFINITY;
        play.special = run.node().endsWith("release");
        play.rally.launch(play.special);
        play.spentBank = false;
        // Two rejected inputs break the rhythm of the next outgoing throw.
        if (!run.node().endsWith("cast0") && !run.node().endsWith("_cut")) play.premature = 0;
    }

    // Resolve once before the first plant. Directional nodes keep their own entry.
    @Override
    public String redirect(ServerPlayer player, Run run) {
        var play = plays.get(player);
        String base =
                switch (run.node()) {
                    case "main", "main_step", "main_cut", "main_follow_cut" -> "main";
                    case "rebound", "rebound_step", "rebound_cut", "rebound_follow_cut" ->
                            "rebound";
                    default -> null;
                };
        boolean backhand = run.node().endsWith("_cut");
        if (play == null || base == null || (backhand ? play.choseCut : play.choseEntry))
            return null;
        if (backhand) play.choseCut = true;
        else play.choseEntry = true;
        Vec3 aim = player.getLookAngle().multiply(1, 0, 1).normalize();
        double gap = Double.POSITIVE_INFINITY;
        for (var mob :
                player.serverLevel()
                        .getEntitiesOfClass(
                                LivingEntity.class, player.getBoundingBox().inflate(3, 1, 3))) {
            if (mob == player
                    || !mob.isAlive()
                    || !player.canAttack(mob)
                    || !player.hasLineOfSight(mob)) continue;
            var to = mob.position().subtract(player.position()).multiply(1, 0, 1);
            if (aim.dot(to.normalize()) < .90) continue;
            gap = Math.min(gap, to.length() - mob.getBbWidth() * .5);
        }
        if (gap > 2.35) return base + "_cast0";
        if (backhand) {
            if (gap > 1.70 && !run.node().endsWith("_follow_cut")) return base + "_follow_cut";
            return null;
        }
        String opening = gap <= 1.70 ? base : base + "_step";
        return opening.equals(run.node()) ? null : opening;
    }

    @Override
    public void tick(ServerPlayer player, Run run) {
        var play = plays.get(player);
        var flight = run.part().thrown().orElse(null);
        if (play == null) return;
        // A half-step out of striking distance gives the next pass room.
        // Exclude forced recoil and ignore tiny position corrections.
        Vec3 delta = player.position().subtract(play.previousFeet);
        play.previousFeet = player.position();
        double back = -delta.dot(player.getLookAngle().multiply(1, 0, 1).normalize());
        if (back > .08 && player.server.getTickCount() > play.slideUntil) play.retreat += back;
        if (flight == null) return;
        // The engine runs its clearance test after PlayerMoves on the release tick.
        if (run.held()) {
            play.airborne = false;
            play.due = Double.POSITIVE_INFINITY;
            return;
        }
        int now = player.server.getTickCount();
        double t = run.tick(now);
        if (t < flight.leave()) return;
        if (!play.airborne) {
            play.airborne = true;
            play.due = run.end();
            play.start = player.position();
            play.route = remaining(run, player, now).multiply(1, 0, 1);
            play.receiver = play.start.add(play.route);
        }
        // Let the return follow the live runner until the final two ticks.
        // A wall that stops the crossing still costs the catch.
        if (run.end() - now >= 2)
            play.receiver = player.position().add(remaining(run, player, now));
    }

    private static Vec3 remaining(Run run, ServerPlayer player, int now) {
        return run.stepped(run.end())
                .subtract(run.stepped(now))
                .yRot((float) -Math.toRadians(player.getYRot()));
    }

    // The inside edge bites a large target at arm’s length. A player who
    // bypasses both cuts for an immediate throw gives up this opening.
    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        if (!(victim instanceof LivingEntity target)
                || !io.github.virtuouz.slop.core.impl.gear.Harm.isBoss(target)) return 1;
        // Timing alone secures the catch. Stepping back during the rally
        // opens the distance for a full-strength pass against a boss.
        var play = plays.get(player);
        if (play != null
                && play.retreat < .45
                && play.rally.steps > 0
                && run.node().contains("_cast")) return .69;
        return switch (run.node()) {
            case "main",
                    "main_step",
                    "main_cut",
                    "rebound",
                    "rebound_step",
                    "rebound_cut",
                    "main_follow_cut",
                    "rebound_follow_cut" ->
                    1.65;
            default -> 1;
        };
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        var play = plays.get(player);
        if (play == null) return Resolution.MISS;
        if (!blow.track().equals("flying")) return Resolution.NORMAL;
        if (run.held()) return Resolution.MISS;
        var flight = run.part().thrown().orElseThrow();
        if (blow.at().first() > flight.leave() && blow.at().end() == flight.back())
            play.rally.turn();
        boolean grind = run.node().equals("grind_release");
        if (!grind && !play.rally.sweep(victim.getUUID(), contact.time())) return Resolution.MISS;
        // One earned bank can be driven into a boss instead of a second target.
        // Only the first real rim contact of a redirected pass spends it.
        boolean rebound =
                !play.special
                        && !play.spentBank
                        && play.rally.steps > 0
                        && victim instanceof LivingEntity target
                        && io.github.virtuouz.slop.core.impl.gear.Harm.isBoss(target);
        boolean driven = run.node().contains("_cast") && play.premature < 2;
        // A successful return drives the next free cut. Bosses cash it out
        // once as a flat rebound instead of multiplying every crossing.
        boolean accelerated =
                driven
                        && play.rally.steps > 0
                        && victim instanceof LivingEntity enemy
                        && !io.github.virtuouz.slop.core.impl.gear.Harm.isBoss(enemy);
        if (rebound || driven || play.special && play.rally.steps > 0) {
            double damage = blow.damage();
            if (driven) damage *= settings.get(player).drive;
            if (accelerated) damage *= play.rally.payoff(settings.get(player).bonus);
            if (rebound) {
                // A clean crossing preserves the rebound. Trading through a
                // boss blow still catches the ring but bleeds momentum.
                boolean traded = player.server.getTickCount() <= play.recoverUntil;
                damage += settings.get(player).rebound * (traded ? .15 : 1);
            }
            if (play.special) damage *= play.rally.payoff(settings.get(player).bonus);
            var boost =
                    new Graph.Blow(
                            blow.id(),
                            blow.at(),
                            blow.track(),
                            blow.edge(),
                            blow.radius(),
                            damage,
                            blow.stagger(),
                            false,
                            blow.cue(),
                            blow.contact(),
                            blow.impact(),
                            blow.swing());
            if (!PlayerStrikes.strike(player, run, boost, contact, victim)) return Resolution.MISS;
            if (rebound) {
                play.spentBank = true;
                play.rally.spendBank();
            }
            return Resolution.STORED;
        }
        return Resolution.NORMAL;
    }

    @Override
    public void over(ServerPlayer player, Run run) {
        var play = plays.get(player);
        if (play == null) return;
        if (!play.airborne) plays.remove(player);
        else if (player.server.getTickCount() < run.end() - 1) lose(player, play);
        else play.due = run.end();
    }

    // The tag survives chunk unload and death. Picking up requires deliberate crouch.
    private static String tag(ServerPlayer p) {
        return "chakram_" + p.getUUID();
    }

    private static void retrieve(ServerPlayer p) {
        for (var item :
                p.serverLevel()
                        .getEntitiesOfClass(
                                ItemEntity.class,
                                p.getBoundingBox().inflate(.5),
                                e -> e.getTags().contains(tag(p)) && e.distanceToSqr(p) <= .25)) {
            if (p.getInventory().add(item.getItem())) {
                p.take(item, 1);
                item.discard();
            }
        }
    }

    private void lose(ServerPlayer p, Play play) {
        plays.remove(p);
        if (!play.airborne || !p.isAlive() || play.grip.isEmpty()) return;
        if (p.getInventory().items.stream().noneMatch(item -> item == play.grip)
                && p.getOffhandItem() != play.grip) return;
        Vec3 eye = p.getEyePosition();
        Vec3 target = eye.subtract(p.getLookAngle().scale(settings.get(p).miss));
        Vec3 point =
                p.level()
                        .clip(
                                new ClipContext(
                                        eye,
                                        target,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        p))
                        .getLocation()
                        .lerp(eye, .025);
        var dropped = new ItemEntity(p.level(), point.x, point.y, point.z, play.grip.copy());
        dropped.setDeltaMovement(Vec3.ZERO);
        dropped.setTarget(p.getUUID());
        dropped.addTag(tag(p));
        dropped.setNeverPickUp();
        dropped.setUnlimitedLifetime();
        if (p.level().addFreshEntity(dropped)) play.grip.setCount(0);
    }
}
