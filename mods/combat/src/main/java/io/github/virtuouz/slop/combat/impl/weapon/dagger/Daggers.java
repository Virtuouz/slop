package io.github.virtuouz.slop.combat.impl.weapon.dagger;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public final class Daggers implements WeaponRule {
    private final WeakHashMap<ServerPlayer, Run> exits = new WeakHashMap<>();

    private static final class Hook {
        final int action;
        final Mob victim;
        final Vec3 spot, offset;
        final float yaw, head, torso;
        final boolean noAi, noGravity;
        int next = 1;

        Hook(ServerPlayer player, Run run, Mob mob) {
            action = run.action();
            victim = mob;
            spot = mob.position();
            yaw = mob.getYRot();
            head = mob.yHeadRot;
            torso = mob.yBodyRot;
            noAi = mob.isNoAi();
            noGravity = mob.isNoGravity();
            var away = player.position().subtract(spot).multiply(1, 0, 1).normalize();
            var shoulder = away.scale(.44 + mob.getBbWidth() / 2);
            offset =
                    player.level()
                                    .noCollision(
                                            player,
                                            player.getBoundingBox()
                                                    .move(
                                                            spot.add(shoulder)
                                                                    .subtract(player.position())))
                            ? shoulder
                            : player.position().subtract(spot);
            Engine.stop(mob);
            mob.getNavigation().stop();
            mob.setNoAi(true);
            mob.setNoGravity(true);
            pin(player);
        }

        void pin(ServerPlayer player) {
            victim.setPos(spot);
            victim.setYRot(yaw);
            victim.yHeadRot = head;
            victim.yBodyRot = torso;
            victim.swinging = false;
            victim.swingTime = 0;
            victim.attackAnim = victim.oAttackAnim = 0;
            victim.setDeltaMovement(Vec3.ZERO);
            victim.fallDistance = 0;
            player.setPos(spot.add(offset));
            player.setDeltaMovement(Vec3.ZERO);
        }
    }

    private final WeakHashMap<ServerPlayer, Hook> hooks = new WeakHashMap<>();

    @Override
    public boolean tracksTurns(Run run) {
        return true;
    }

    @Override
    public String kind() {
        return "slop_combat:dagger";
    }

    @Override
    public boolean cancelsTail(Run run) {
        return run.node().equals("spin_left") || run.node().equals("spin_right");
    }

    private final WeakHashMap<ServerPlayer, Run> rushed = new WeakHashMap<>();

    private final WeakHashMap<ServerPlayer, Integer> inside = new WeakHashMap<>();

    @Override
    public void entered(ServerPlayer player, Run run) {
        inside.remove(player);
        if (!run.node().equals("one_main")) return;
        // Commit to the nearest foe already within free-hand reach at the press.
        player
                .level()
                .getEntitiesOfClass(
                        Mob.class,
                        player.getBoundingBox().inflate(1.25),
                        m ->
                                m.isAlive()
                                        && player.distanceToSqr(m) >= .78 * .78
                                        && player.distanceToSqr(m) <= 1.25 * 1.25
                                        && player.getLookAngle()
                                                        .dot(
                                                                m.position()
                                                                        .subtract(
                                                                                player.position()))
                                                > 0
                                        && Targets.sweptUp(player, m)
                                        && player.hasLineOfSight(m))
                .stream()
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr))
                .ifPresent(m -> inside.put(player, m.getId()));
    }

    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        var broken = rushed.get(player);
        double timing = broken != null && broken.sameVisit(run) ? .57 : 1;
        if (run.ask().held().across() != StepWay.NONE
                && run.plan().id().getPath().equals("dagger/main")) {
            boolean large = victim instanceof Mob mob && WeaponSession.fixed(mob);
            timing *= large ? .84 : .68;
        }
        if (cancelsTail(run) || run.node().equals("spin_exit")) {
            boolean large = victim instanceof Mob mob && WeaponSession.fixed(mob);
            if (large) return timing * (cancelsTail(run) ? 1.5 : .75);
            return .55 * timing;
        }
        if (run.node().equals("one_main") && inside.getOrDefault(player, -1) == victim.getId())
            return 2.18 * timing;
        return timing;
    }

    @Override
    public void pressed(ServerPlayer player, Run run, PressResult result) {
        if (run != null && result == PressResult.DISCARDED) rushed.put(player, run);
        if (run != null
                && result == PressResult.ACCEPTED
                && (run.node().equals("spin_left") || run.node().equals("spin_right"))
                && run.tick(player.getServer().getTickCount()) >= 14) exits.put(player, run);
    }

    @Override
    public String redirect(ServerPlayer player, Run run) {
        var exit = exits.get(player);
        if (exit == null
                || !exit.sameVisit(run)
                || run.tick(player.getServer().getTickCount()) < 17) return null;
        exits.remove(player);
        return "spin_exit";
    }

    @Override
    public Choice choose(ServerPlayer player, Run current, Steering keys) {
        boolean pair = player.getOffhandItem().is(player.getMainHandItem().getItem());
        if (Rolls.perfectDodge(player) != null) {
            return route(pair ? "wheels" : "evade");
        }
        if (keys.along() == StepWay.FORWARD
                && !player.isSprinting()
                && !player.isShiftKeyDown()
                && player.onGround()) {
            return route(pair ? "wheels" : "advance");
        }
        return null;
    }

    private Choice route(String graph) {
        return new Choice(new Branch(ResourceLocation.parse(kind() + "/" + graph), 0, true), null);
    }

    public void hook(ServerPlayer player, Run run, Entity victim) {
        if (!(victim instanceof Mob mob)
                || !mob.isAlive()
                || hooks.containsKey(player)
                || !(run.node().equals("special") || run.node().equals("boss_hook"))) return;
        int duration = (int) Math.ceil(run.time(24.5) - player.getServer().getTickCount());
        if (WeaponSession.of(player).hold(mob, duration, 6)) {
            hooks.put(player, new Hook(player, run, mob));
        }
    }

    @Override
    public void hit(ServerPlayer player, Run run, Graph.Blow blow, Entity victim) {
        if (blow.id().equals("special_0")) hook(player, run, victim);
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        // Once locked, only the three scheduled strikes can spend the remaining marks.
        return hooks.containsKey(player) ? Resolution.MISS : Resolution.NORMAL;
    }

    @Override
    public boolean intercept(ServerPlayer player, Impact impact) {
        Hook hook = hooks.get(player);
        if (hook == null) return false;
        if (hook.victim == impact.source().getEntity()) return true;
        if (impact.amount() > 0 && impact.source().getEntity() != null) {
            release(player);
            Engine.stop(player);
        }
        return false;
    }

    @Override
    public void tick(ServerPlayer player, Run run) {
        Hook hook = hooks.get(player);
        if (hook == null) return;
        Mob mob = hook.victim;
        double tick = run.tick(player.getServer().getTickCount());
        if (hook.action != run.action()
                || !player.isAlive()
                || !mob.isAlive()
                || mob.level() != player.level()
                || !player.getOffhandItem().is(player.getMainHandItem().getItem())
                || !run.node().equals("special")
                || tick >= 24.5) {
            release(player);
            return;
        }
        hook.pin(player);
        while (hook.next < run.part().blows().size()) {
            var blow = run.part().blows().get(hook.next);
            double mark = blow.contact().orElseThrow();
            if (tick < mark) break;
            hook.next++;
            var contact =
                    new Contact(
                            player.getId(),
                            run.action(),
                            blow.id(),
                            Graph.Side.MAIN,
                            run.time(mark),
                            mob.getId(),
                            mob.getBoundingBox().getCenter());
            PlayerStrikes.strike(player, run, blow, contact, mob);
            if (!mob.isAlive()) {
                release(player);
                return;
            }
            hook.pin(player);
        }
    }

    @Override
    public void over(ServerPlayer player, Run run) {
        exits.remove(player);
        rushed.remove(player);
        inside.remove(player);
        Hook hook = hooks.get(player);
        if (hook != null && hook.action == run.action()) release(player);
    }

    private void release(ServerPlayer player) {
        var hook = hooks.remove(player);
        hook.victim.setNoAi(hook.noAi);
        hook.victim.setNoGravity(hook.noGravity);
        WeaponSession.of(player).release(hook.victim);
    }
}
