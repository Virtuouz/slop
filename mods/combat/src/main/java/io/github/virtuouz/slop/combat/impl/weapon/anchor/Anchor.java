package io.github.virtuouz.slop.combat.impl.weapon.anchor;

import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import java.util.WeakHashMap;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class Anchor implements WeaponRule {
    public Anchor() {
        // Weapon rules are discovered on both sides. Keep rendering classes
        // out of the dedicated server class path.
        if (net.fabricmc.loader.api.FabricLoader.getInstance().getEnvironmentType()
                == net.fabricmc.api.EnvType.CLIENT) {
            try {
                Class.forName("io.github.virtuouz.slop.combat.client.anchor.AnchorLinks");
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static final class Drive {
        final float[] heading = new float[6];
        int grounded, samples;
        int turnedUntil;
        boolean spent;
        Vec3 start;
    }

    private final WeakHashMap<ServerPlayer, Drive> drives = new WeakHashMap<>();
    private final WeakHashMap<ServerPlayer, Integer> rushed = new WeakHashMap<>();

    @Override
    public String kind() {
        return "slop_combat:anchor_chain";
    }

    public static boolean turn(float initial, float current) {
        return Math.abs(Mth.wrapDegrees(current - initial)) >= 45;
    }

    private static final ResourceLocation EXTENSION =
            ResourceLocation.parse("slop_combat:anchor_extension");

    private static void endContact(ServerPlayer p) {
        p.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(EXTENSION);
    }

    @Override
    public void hit(ServerPlayer p, Run r, Graph.Blow b, Entity victim) {
        endContact(p);
    }

    private static final ResourceLocation RUSH =
            ResourceLocation.parse("slop_combat:anchor_rushed");

    private static void recover(ServerPlayer p) {
        p.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(RUSH);
    }

    @Override
    public void pressed(ServerPlayer p, Run r, PressResult result) {
        if (r != null
                && result == PressResult.DISCARDED
                && r.plan().id().getPath().endsWith("/main")) {
            rushed.put(p, p.tickCount + 6);
            recover(p);
            p.getAttribute(Attributes.ATTACK_DAMAGE)
                    .addTransientModifier(
                            new AttributeModifier(
                                    RUSH, -.42, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @Override
    public Resolution beforeHit(ServerPlayer p, Run r, Graph.Blow b, Contact c, Entity victim) {
        endContact(p);
        // At extension the flukes carry more speed. Price each contact
        // separately so the inner victim of a sweep never inherits it.
        if (r.plan().id().getPath().endsWith("/main")
                && p.distanceTo(victim) >= 2.25
                && rushed.getOrDefault(p, 0) <= p.tickCount)
            p.getAttribute(Attributes.ATTACK_DAMAGE)
                    .addTransientModifier(
                            new AttributeModifier(
                                    EXTENSION,
                                    r.node().startsWith("brace_") ? .20 : .10,
                                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        if (b.edge().equals("comet_1")) {
            // The landing ring finds candidates. If a crowd held back the
            // owner, do not award a second impact beneath an empty hand.
            var cast = r.part().thrown().orElse(null);
            if (p.isInWater() || cast == null || r.held() || r.lock() == null)
                return Resolution.MISS;
            var stand = Engine.standing(p).orElse(new Stand(p.position(), p.getYRot(), 0));
            var eye = r.world(cast.track(), new Vec3(0, 0, .94), stand, c.time());
            var end = r.world(cast.track(), new Vec3(0, 0, 2.34), stand, c.time());
            var target = victim.getBoundingBox().inflate(.14);
            if (!target.contains(eye) && target.clip(eye, end).isEmpty()) return Resolution.MISS;
        }
        return Resolution.NORMAL;
    }

    @Override
    public void entered(ServerPlayer p, Run r) {
        if (r.charge() != null
                && r.before() == 0
                && (r.node().equals("special") || !drives.containsKey(p))) {
            Drive d = new Drive();
            d.start = p.position();
            java.util.Arrays.fill(d.heading, p.getYRot());
            drives.put(p, d);
        }
    }

    private record Bite(Vec3 last, net.minecraft.core.BlockPos block) {}

    private final WeakHashMap<ServerPlayer, Bite> hooks = new WeakHashMap<>();

    private void catchBlock(ServerPlayer p) {
        Vec3 start = p.getEyePosition();
        var hit =
                p.level()
                        .clip(
                                new net.minecraft.world.level.ClipContext(
                                        start,
                                        start.add(p.getLookAngle().scale(10)),
                                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                        net.minecraft.world.level.ClipContext.Fluid.NONE,
                                        p));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        // Invisible borders can stop motion but cannot hold a visible fluke.
        if (p.level().getBlockState(hit.getBlockPos()).getRenderShape()
                == net.minecraft.world.level.block.RenderShape.INVISIBLE) return;
        Vec3 pin = hit.getLocation().subtract(p.getLookAngle().scale(.02));
        double d = start.distanceTo(pin);
        if (d < 1 || d > 10 || p.isInWater()) return;
        hooks.put(p, new Bite(start, hit.getBlockPos()));
        new Tether(p.level().getGameTime(), pin, pin, new Winch.Line(d, 10, .15)).sync(p);
    }

    @Override
    public String redirect(ServerPlayer p, Run r) {
        if (hooks.containsKey(p)) {
            if (!r.node().startsWith("hang_")) return "hang_a";
            if (r.tick(p.server.getTickCount()) >= 4)
                return r.node().equals("hang_a") ? "hang_b" : "hang_a";
            return null;
        }
        if (r.charge() != null) {
            if (p.isInWater() || !Rules.Movement.floor(p)) return "early";
            if (r.before() > 0) {
                int step =
                        r.node().equals("special")
                                ? 0
                                : (r.node().equals("stride_3")
                                        ? 2
                                        : Integer.parseInt(r.node().substring(7)) + 1);
                return "stride_" + step;
            }
        }
        Drive d = drives.get(p);
        if (d != null && r.node().equals("release") && !d.spent) {
            d.spent = true;
            if (d.grounded < 29 || p.isInWater() || d.start.distanceTo(p.position()) < 3)
                return "early";
            if (d.turnedUntil >= d.samples) return "mow";
        }
        return null;
    }

    @Override
    public void tick(ServerPlayer p, Run r) {
        endContact(p);
        if (rushed.getOrDefault(p, Integer.MAX_VALUE) <= p.tickCount) {
            rushed.remove(p);
            recover(p);
        }
        double time = p.server.getTickCount();
        double t = r.tick(time);
        if (r.node().startsWith("comet") && t >= 13 && t < 14) catchBlock(p);
        Bite bite = hooks.get(p);
        if (bite != null) {
            var line = Tether.of(p);
            var eye = p.getEyePosition();
            if (line == null
                    || p.isInWater()
                    || p.level().isEmptyBlock(bite.block())
                    || line.blocked(p)
                    || eye.distanceTo(line.pin()) < .68
                    || !line.line()
                            .valid(
                                    eye.distanceTo(line.pin()),
                                    eye.distanceTo(bite.last()),
                                    (int) (p.level().getGameTime() - line.start()))) {
                Engine.stop(p);
                return;
            }
            hooks.put(p, new Bite(eye, bite.block()));
            Cables.socket(
                    p,
                    0,
                    "bar",
                    p.getRopeHoldPosition(1),
                    line.pin(),
                    (float) (eye.distanceTo(line.pin()) * .80));
            return;
        }
        var cast = r.part().thrown().orElse(null);
        if (r.charge() != null) {
            Drive d = drives.get(p);
            if (d != null) {
                int slot = d.samples++ % d.heading.length;
                if (turn(d.heading[slot], p.getYRot())) d.turnedUntil = d.samples + 6;
                d.heading[slot] = p.getYRot();
                if (Rules.Movement.floor(p) && !p.isInWater()) d.grounded++;
            }
            var stand = Engine.standing(p).orElse(new Stand(p.position(), p.getYRot(), 0));
            var at = r.world(cast.track(), new Vec3(0, 0, 2.34), stand, time);
            Vec3 trail = at.subtract(p.position()).multiply(1, 0, 1);
            if (trail.length() > 2.65)
                at = at.subtract(trail.normalize().scale(trail.length() - 2.65));
            if (Math.abs(at.y - p.getY()) < .17 && Rules.Movement.floor(p) && !p.isInWater()) {
                p.serverLevel()
                        .sendParticles(
                                new BlockParticleOption(
                                        ParticleTypes.BLOCK, Blocks.GRAVEL.defaultBlockState()),
                                at.x,
                                p.getY() + .08,
                                at.z,
                                4,
                                .12,
                                .04,
                                .12,
                                .05);
                p.serverLevel()
                        .sendParticles(
                                ParticleTypes.CRIT,
                                at.x,
                                p.getY() + .12,
                                at.z,
                                2,
                                .04,
                                .02,
                                .08,
                                .03);
            }
        }
        if (r.node().startsWith("comet")) {
            if (t >= 21 && t < 22 && !p.isInWater()) {
                var stand = Engine.standing(p).orElse(new Stand(p.position(), p.getYRot(), 0));
                var impact = r.world(cast.track(), new Vec3(0, 0, 2.34), stand, time);
                p.serverLevel()
                        .sendParticles(
                                new BlockParticleOption(
                                        ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                                impact.x,
                                impact.y,
                                impact.z,
                                14,
                                .4,
                                .2,
                                .4,
                                .09);
            }
            if (t >= 27
                    && t < 28
                    && !p.isInWater()
                    && r.lock() != null
                    && !r.held()
                    && p.position()
                                    .distanceTo(
                                            r.world(
                                                    cast.track(),
                                                    new Vec3(0, 0, 2.34),
                                                    r.lock(),
                                                    time))
                            < 2.2)
                p.serverLevel()
                        .sendParticles(
                                new BlockParticleOption(
                                        ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                                p.getX(),
                                p.getY(),
                                p.getZ(),
                                30,
                                .85,
                                .1,
                                .85,
                                .17);
        }
    }

    private static void closeSpan(ServerPlayer p) {
        if (Cables.view(p).stream()
                .anyMatch(e -> e.slot() == 0 && e.start().socket().equals("bar")))
            Cables.span(p, 0, Vec3.ZERO, Vec3.ZERO, 0);
    }

    @Override
    public void over(ServerPlayer p, Run r) {
        endContact(p);
        closeSpan(p);
        if (hooks.remove(p) != null) Tether.clear(p);
        recover(p);
        drives.remove(p);
        rushed.remove(p);
    }
}
