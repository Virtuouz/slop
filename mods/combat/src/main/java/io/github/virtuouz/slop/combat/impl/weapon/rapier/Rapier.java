package io.github.virtuouz.slop.combat.impl.weapon.rapier;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class Rapier implements WeaponRule {
    private static final ResourceLocation ID = ResourceLocation.parse("slop_combat:rapier");
    private static final LivePass.Part TIP = new LivePass.Part("tip", 1, .026, 1, 1);
    private final WeaponSettings<Float> damage =
            new WeaponSettings<>(kind(), Codec.floatRange(1, 100).fieldOf("damage").codec());
    private final Map<ServerPlayer, Duel> duels = new IdentityHashMap<>();
    private final Map<ServerPlayer, Run> paid = new WeakHashMap<>();

    private final Map<ServerPlayer, Long> pending = new IdentityHashMap<>();

    private static final Window LINK = new Window(4, 1, 1);

    @Override
    public Window window(Run run) {
        return switch (run.plan().id().getPath()) {
            case "rapier/main",
                    "rapier/s_main",
                    "rapier/parry",
                    "rapier/s_parry",
                    "rapier/walk_forward",
                    "rapier/walk_back",
                    "rapier/walk_left",
                    "rapier/walk_right",
                    "rapier/s_walk_forward",
                    "rapier/s_walk_back",
                    "rapier/s_walk_left",
                    "rapier/s_walk_right" ->
                    LINK;
            default -> WeaponRule.super.window(run);
        };
    }

    public String kind() {
        return ID.toString();
    }

    private final Map<ServerPlayer, Long> rushed = new WeakHashMap<>();

    public void pressed(ServerPlayer p, Run current, PressResult result) {
        if (current != null && result == PressResult.DISCARDED) rushed.put(p, now(p) + 6);
    }

    public Rapier() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var p : List.copyOf(pending.keySet())) {
                if (now(p) >= pending.get(p) || !p.isAlive() || p.isRemoved()) {
                    pending.remove(p);
                    if (p.isAlive() && !p.isRemoved()) WeaponSession.of(p).open(0);
                }
            }
            for (var p : List.copyOf(duels.keySet())) {
                var duel = active(p);
                if (duel != null) duel.show(p);
            }
        });
    }

    private static long now(ServerPlayer p) {
        return p.serverLevel().getGameTime();
    }

    private static final class Duel {
        final LivingEntity target;
        final WeaponSession grip;
        final long expires;
        final DuelLight light = new DuelLight();

        int index;
        long opened;

        Duel(ServerPlayer p, LivingEntity body) {
            target = body;
            grip = WeaponSession.of(p);
            expires = now(p) + 120;
        }

        Vec3 point() {
            int part = index;
            double height = target.getBbHeight(), width = target.getBbWidth();
            // The narrow boss and humanoid share the same set of thrust heights.
            double y =
                    Math.min(height, 1.95)
                            * switch (part) {
                                case 0 -> .67;
                                case 1 -> .30;
                                case 2 -> .79;
                                default -> .61;
                            };
            double x =
                    switch (part) {
                        case 0 -> -.47;
                        case 1 -> .26;
                        case 2 -> -.16;
                        default -> 0;
                    };
            double depth = width * (part == 0 ? .18 : .42);
            if (part == 1) {
                // Walk cycle around the hip, with the same leg phase as the humanoid model.
                float stride = target.walkAnimation.position();
                double pitch = Math.cos(.6662 * stride) * 1.4 * target.walkAnimation.speed();
                double shin = height * .20;
                depth = .13 - shin * Math.sin(pitch);
                y += shin * (1 - Math.cos(pitch));
            }
            return target.position()
                    .add(
                            new Vec3(x * width, y, depth)
                                    .yRot((float) Math.toRadians(-target.yBodyRot)));
        }

        boolean touched(Vec3 contact) {
            // The engine returns the first surface struck. A diagonal may enter
            // on the side of the limb. Resolve along its local depth separately.
            Vec3 delta = contact.subtract(point()).yRot((float) Math.toRadians(target.yBodyRot));
            double across = index == 0 ? .22 : index == 1 ? .24 : .34;
            return Math.abs(delta.y) <= .18
                    && Math.abs(delta.x) <= across
                    && Math.abs(delta.z) <= target.getBbWidth() * .78;
        }

        void show(ServerPlayer p) {
            long elapsed = now(p) - opened;
            light.show(p, point(), index == 3, elapsed < 16 && elapsed % 8 < 3);
        }
    }

    private void clear(ServerPlayer p) {
        var d = duels.remove(p);
        if (d != null) {
            d.light.hide(p);
            States.take(d.target, ID, p);
        }
    }

    private Duel active(ServerPlayer p) {
        var d = duels.get(p);
        if (d != null
                && (!d.grip.active()
                        || !d.target.isAlive()
                        || d.target.isRemoved()
                        || d.target.level() != p.level()
                        || p.distanceToSqr(d.target) > 64
                        || now(p) >= d.expires
                        || WeaponSession.staggered(p)
                        || States.count(d.target, ID, p) == 0)) {
            clear(p);
            return null;
        }
        return d;
    }

    public int progress(ServerPlayer p) {
        var d = active(p);
        return d == null ? -1 : d.index;
    }

    public Vec3 point(ServerPlayer p) {
        var d = active(p);
        return d == null ? null : d.point();
    }

    public void entered(ServerPlayer p, Run run) {
        String name = run.node();
        if (name.endsWith("signature") || name.endsWith("answer")) WeaponActions.guard(p, 20, 2, 7);

        if (!name.endsWith("special")) acquire(p);
    }

    public void acquire(ServerPlayer p) {
        if (active(p) != null) return;
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(5));
        new LivePass()
                .sweep(p, List.of(new LivePass.Segment(TIP, eye, eye, end, end))).stream()
                        .findFirst()
                        .ifPresent(hit -> {
                            var duel = new Duel(p, hit.body());
                            if (duel.grip.mark(duel.target, ID) > 0) duels.put(p, duel);
                        });
    }

    public Choice choose(
            ServerPlayer p, Run current, io.github.virtuouz.slop.combat.api.Steering keys) {
        String prefix = p.getOffhandItem().is(Items.SHIELD) ? "s_" : "";
        String tap =
                switch (keys.code()) {
                    case 3 -> "walk_forward";
                    case 4 -> "walk_left";
                    case 5 -> "walk_right";
                    case 7 -> "parry";
                    case 8 -> "walk_back";
                    default -> "main";
                };
        if (tap.equals("main")
                && keys.code() == 0
                && p.onGround()
                && !p.isShiftKeyDown()
                && !p.isSprinting()) {
            if (progress(p) == 3) tap = "heart";
            else if (p.getXRot() > 14) tap = "low";
            else if (p.getXRot() < -3) tap = "high";
        }
        return new Choice(
                tap.equals("main") && prefix.isEmpty()
                        ? null
                        : new Branch(ResourceLocation.parse(kind() + "/" + prefix + tap), 0, true),
                new Branch(ResourceLocation.parse(kind() + "/" + prefix + "special"), 32, false));
    }

    public Resolution beforeHit(
            ServerPlayer p, Run run, Graph.Blow blow, Contact c, Entity victim) {
        if (!(victim instanceof LivingEntity body) || !Targets.sweptUp(p, body))
            return Resolution.MISS;
        var last = paid.get(p);
        if (last != null && last.sameVisit(run) && last.start() == run.start())
            return Resolution.MISS;
        paid.put(p, run);
        if (rushed.getOrDefault(p, 0L) > now(p)) {
            return new LivePass.Hit(body, TIP, c.place(), 0).apply(p, damage.get(p) * .21, 1)
                    ? Resolution.STORED
                    : Resolution.MISS;
        }
        return strike(p, body, c.place(), run.node(), blow.damage(), blow.stagger());
    }

    public Resolution strike(
            ServerPlayer p,
            LivingEntity body,
            Vec3 place,
            String node,
            double multiplier,
            double weight) {
        boolean counter = WeaponActions.counter(p, body.getUUID());
        boolean special = node.startsWith("release_");
        var d = active(p);
        boolean heart = d != null && d.index == 3;
        boolean correct =
                d != null
                        && d.target == body
                        && d.touched(place)
                        && (!heart || special || node.endsWith("_3"));
        double amount = damage.get(p) * (correct ? heart ? 4 : counter ? 1.4 : multiplier : .35);
        // Narrow bosses now take the ordinary four lines at their real height.
        if (Harm.isBoss(body)) amount *= 1.07;
        double stagger = correct ? heart ? 20 : weight : 2;
        if (special) {
            WeaponSession.of(p).defer(body, place, amount, stagger, 12, 1, 1);
            pending.put(p, now(p) + 7);
        } else if (!new LivePass.Hit(body, TIP, place, 0).apply(p, amount, stagger))
            return Resolution.MISS;
        if (correct) {
            p.serverLevel()
                    .sendParticles(
                            net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                            place.x,
                            place.y,
                            place.z,
                            4,
                            .025,
                            .025,
                            .025,
                            .06);
            if (heart) clear(p);
            else if (++d.index == 3) d.opened = now(p);
        }
        return Resolution.STORED;
    }
}
