package io.github.virtuouz.slop.combat.impl.weapon.spear;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class Spear implements WeaponRule {
    private static final class Guard {
        final ItemStack grip;
        final Map<Mob, Integer> incoming = new WeakHashMap<>();
        int last = -100;
        int rushed;
        int lungeAction = -1;
        double pullback;
        UUID victim;
        boolean shaft;
        Vec3 point;

        Guard(ServerPlayer player) {
            grip = player.getMainHandItem();
        }
    }

    private final Map<ServerPlayer, Guard> guards = new WeakHashMap<>();

    public Spear() {
        // Record approach during guard as well as during active visits.
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(
                server -> {
                    for (var player : server.getPlayerList().getPlayers()) {
                        if (player.isAlive() && WeaponRule.held(player) == this) observe(player);
                        else guards.remove(player);
                    }
                });
    }

    private Guard guard(ServerPlayer player) {
        return guards.compute(
                player, (p, g) -> g != null && g.grip == p.getMainHandItem() ? g : new Guard(p));
    }

    @Override
    public String kind() {
        return "slop_combat:spear";
    }

    @Override
    public Choice choose(ServerPlayer player, Run current, Steering keys) {
        // The client previews the bound heavy graph even while a tap awaits
        // acknowledgement. Only the confirmed hold plays the gathering circle.
        Branch hold = new Branch(ResourceLocation.parse(kind() + "/gather"), 0, false);
        Branch tap = null;
        if (current == null && !player.isShiftKeyDown()) {
            if (!player.onGround() && player.isSprinting())
                tap = new Branch(ResourceLocation.parse(kind() + "/leap"), 0, true);
            else if (player.onGround() && !player.isSprinting() && keys.code() == 3)
                tap = new Branch(ResourceLocation.parse(kind() + "/advance"), 0, true);
        }
        return new Choice(tap, hold);
    }

    @Override
    public void pressed(ServerPlayer player, Run run, PressResult result) {
        var g = guard(player);
        if (player.tickCount - g.last < 5) g.rushed = player.tickCount + 10;
        g.last = player.tickCount;
        if (result != PressResult.DISCARDED && run != null && run.node().equals("follow_3")) {
            g.lungeAction = run.action();
            g.pullback = SpearStep.atPress(player);
        }
        observe(player);
    }

    double pullback(ServerPlayer player, Run run) {
        var g = guard(player);
        return g.lungeAction == run.action() ? g.pullback : 0;
    }

    private void observe(ServerPlayer player) {
        var g = guard(player);
        g.incoming.values().removeIf(t -> player.tickCount - t > 10);
        for (var mob :
                player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(6))) {
            // Compare against the same player position so our own advance cannot earn a stop.
            if (approaching(player, mob)) g.incoming.put(mob, player.tickCount);
        }
    }

    // The first contact can precede the end-of-tick observation.
    public static boolean approaching(ServerPlayer player, Mob mob) {
        Vec3 toPlayer = player.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
        Vec3 step = mob.position().subtract(mob.xo, mob.getY(), mob.zo);
        return mob.hurtTime == 0
                && (step.dot(toPlayer) > .01 || mob.getDeltaMovement().dot(toPlayer) > .01);
    }

    public static double leverage(boolean butt, boolean head, double gap) {
        return butt || head && gap >= 1.4 ? 1 : .5;
    }

    public static boolean catches(double gap, boolean head, int age) {
        return head && gap >= 2.2 && gap <= 3.4 && age >= 0 && age <= 10;
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer player, Run run, Graph.Blow blow, Contact hit, Entity victim) {
        var g = guard(player);
        g.victim = victim.getUUID();
        g.point = null;
        boolean butt = blow.id().equals("main_3");
        var edge =
                run.edge(
                        blow,
                        Engine.standing(player).orElseGet(() -> Travel.stand(player)),
                        hit.time());
        Vec3 tip = edge.getLast();
        Vec3 base = tip.add(edge.getFirst().subtract(tip).normalize().scale(.35));
        double gap = player.position().subtract(victim.position()).horizontalDistance();
        var box = victim.getBoundingBox().inflate(blow.radius());
        boolean head =
                !butt && gap >= 1.4 && (box.contains(tip) || box.clip(base, tip).isPresent());
        g.shaft = leverage(butt, head, gap) < 1;
        if (victim instanceof Mob mob
                && catches(
                        gap,
                        head,
                        approaching(player, mob)
                                ? 0
                                : player.tickCount - g.incoming.getOrDefault(mob, -100)))
            g.point = tip;
        return Resolution.NORMAL;
    }

    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        var g = guard(player);
        double timing = player.tickCount < g.rushed ? .56 : 1;
        // Flanking bodies deny room for the long push. A file of enemies
        // along the thrust axis leaves both shoulders free.
        Vec3 forward = victim.position().subtract(player.position()).multiply(1, 0, 1).normalize();
        Vec3 across = new Vec3(-forward.z, 0, forward.x);
        int flankers = 0;
        boolean alone = true;
        for (var mob :
                player.level()
                        .getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(3.5))) {
            if (mob == victim
                    || !mob.isAlive()
                    || mob.isAlliedTo(player)
                    || !(mob instanceof net.minecraft.world.entity.monster.Enemy)) continue;
            Vec3 relative = mob.position().subtract(player.position());
            alone = false;
            if (relative.lengthSqr() <= 3.5 * 3.5 && Math.abs(across.dot(relative)) > .55)
                flankers++;
        }
        double room = 1 / (1 + .23 * Math.min(2, flankers));
        // At full extension the push depends on having both shoulders clear.
        // This depends only on spacing, never on whether the target is closing.
        if (victim.position().subtract(player.position()).horizontalDistance() >= 2.6)
            room *= 1 + .24 * (1 - Math.min(2, flankers));
        if (alone
                && (run.node().equals("main")
                        || run.node().equals("follow_1")
                        || run.node().equals("follow_4"))) room *= .60;
        return timing * room * (g.shaft && victim.getUUID().equals(g.victim) ? .5 : 1);
    }

    @Override
    public void hit(ServerPlayer player, Run run, Graph.Blow blow, Entity victim) {
        var g = guard(player);
        if (!(victim instanceof Mob mob)
                || !mob.isAlive()
                || g.point == null
                || !mob.getUUID().equals(g.victim)) return;
        var point = g.point;
        g.point = null;
        g.incoming.remove(mob);
        interceptMob(player, mob, point, blow.stagger());
    }

    public static void interceptMob(ServerPlayer player, Mob mob, Vec3 point, double extra) {
        if (WeaponSession.fixed(mob)) return;
        Stagger.add(mob, player, extra);
        if (StaggerBars.interrupt(mob, player)) {
            Engine.stop(mob);
            WeaponSession.of(player).hold(mob, 4, 0);
            mob.setDeltaMovement(Vec3.ZERO);
        }
        var spark = new DustParticleOptions(Vec3.fromRGB24(0xFFFFE8).toVector3f(), .25f);
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            var offset =
                    player.getLookAngle().cross(new Vec3(0, 1, 0)).scale(.12 * Math.cos(angle));
            Vec3 at = point.add(offset).add(0, .12 * Math.sin(angle), 0);
            player.serverLevel().sendParticles(spark, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        player.level()
                .playSound(null, mob, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, .55f, .7f);
    }
}
