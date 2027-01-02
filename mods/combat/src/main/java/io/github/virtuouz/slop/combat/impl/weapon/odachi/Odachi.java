package io.github.virtuouz.slop.combat.impl.weapon.odachi;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.GuardReply;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Odachi implements WeaponRule {
    private record Limits(int duration, int perTarget, int total, float bonus) {}

    private final WeaponSettings<Limits> settings =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.intRange(1, 72000)
                                                    .fieldOf("duration")
                                                    .forGetter(Limits::duration),
                                            Codec.intRange(1, 64)
                                                    .fieldOf("per_target")
                                                    .forGetter(Limits::perTarget),
                                            Codec.intRange(1, 64)
                                                    .fieldOf("total")
                                                    .forGetter(Limits::total),
                                            Codec.floatRange(0, 1)
                                                    .fieldOf("bonus")
                                                    .forGetter(Limits::bonus))
                                    .apply(i, Limits::new)));

    public String kind() {
        return "slop_combat:large_katana";
    }

    private static final class State {
        final WeaponSession grip;
        int idle, early;
        Run rushed;
        Steering buffered, pending;
        String entry = "fold";
        boolean still, all, interrupted;
        UUID attacker;
        long raised = -100, clash = -100;
        boolean projectile, opened;
        int action;
        String saved;
        long expires;
        Projectile incoming;
        Run reply;
        long catchEnd;
        final Set<UUID> struck = new HashSet<>();
        Vec3 last;

        State(WeaponSession grip) {
            this.grip = grip;
        }
    }

    private final Map<ServerPlayer, State> states = new IdentityHashMap<>();

    private State state(ServerPlayer p) {
        var grip = WeaponSession.of(p);
        return states.compute(
                p, (key, old) -> old != null && old.grip == grip ? old : new State(grip));
    }

    private static final String REDIRECTED = "slop_combat.odachi_return";

    public Odachi() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, damage) ->
                !(source.getDirectEntity() instanceof Projectile shot
                        && shot.getOwner() == victim
                        && shot.getTags().contains(REDIRECTED)));
        CombatSignals.PERFECT_BLOCK.register((who, source, prevented) -> {
            if (!(who instanceof ServerPlayer p) || WeaponRule.held(p) != this || !Blocks.isUp(p))
                return;
            var s = state(p);
            GuardReply.cancel(p);
            Blocks.spent(p);
            long now = p.server.getTickCount();
            if (s.clash == now) return;
            s.clash = now;
            var shot =
                    s.incoming != null
                            ? s.incoming
                            : source.getDirectEntity() instanceof Projectile projectile
                                    ? projectile
                                    : null;
            s.projectile = shot != null;
            if (shot == null
                    && source.getEntity() instanceof net.minecraft.world.entity.Mob mob
                    && !WeaponSession.fixed(mob)) {
                BodyPose.reel(mob, 1);
            }
            s.attacker = source.getEntity() == null ? null : source.getEntity().getUUID();
            s.all = s.still;
            s.opened = false;
            s.buffered = null;
            s.idle = 0;
            if (now > s.catchEnd) s.entry = "fold";
            var bank = s.grip.bank();
            s.grip.forget(bank.size());
            restore(p, s, bank);
            Blocks.lower(p);
            start(p, s, "slash_" + (s.entry.equals("fold") ? "guard" : s.entry));
            if (shot == null && source.getEntity() instanceof LivingEntity foe) {
                var cross =
                        contactPoint(
                                p,
                                p.getEyePosition().lerp(foe.getEyePosition(), .45).add(0, -.36, 0));
                p.serverLevel()
                        .sendParticles(
                                ParticleTypes.CRIT,
                                cross.x,
                                cross.y,
                                cross.z,
                                6,
                                .02,
                                .02,
                                .02,
                                .025);
            }
            if (shot != null && s.incoming == null)
                reflect(p, shot, contactPoint(p, shot.position()));
        });
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            for (var p : server.getPlayerList().getPlayers()) {
                if (Blocks.isUp(p) && WeaponRule.held(p) == this) meetArrows(p);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // Marks may have been granted outside the current attack visit.
            for (var player : server.getPlayerList().getPlayers()) {
                if (WeaponRule.held(player) == this && !WeaponSession.of(player).bank().isEmpty())
                    state(player);
            }
            states.entrySet().removeIf(e -> !e.getValue().grip.active());
            for (var p : List.copyOf(states.keySet())) update(p, states.get(p));
        });
    }

    private void start(ServerPlayer p, State s, String node) {
        var id = ResourceLocation.parse(kind() + "/slash");
        var plan = MoveData.plan(p.registryAccess(), id).orElse(null);
        var wish = Wish.of(p, id, Steering.NONE, false, true).orElse(null);
        if (plan == null || wish == null) return;
        var next =
                Run.opening(
                        ++s.action,
                        plan,
                        wish,
                        node,
                        p.server.getTickCount(),
                        plan.node(node).from());
        Engine.start(new Return(p, s), next);
    }

    public static Projectile reflect(ServerPlayer p, Projectile shot, Vec3 point) {
        var velocity = p.getLookAngle().normalize().scale(shot.getDeltaMovement().length());
        // A live bullet retains a private homing target even after ownership changes.
        // Launch the same bullet type without a target and retire its guided flight.
        if (shot instanceof ShulkerBullet bullet) {
            var free =
                    new ShulkerBullet(
                            net.minecraft.world.entity.EntityType.SHULKER_BULLET, p.serverLevel());
            free.setPos(point);
            free.setNoGravity(true);
            free.setOwner(p);
            free.setDeltaMovement(velocity);
            if (p.serverLevel().addFreshEntity(free)) {
                bullet.discard();
                shot = free;
            }
        }
        shot.addTag(REDIRECTED);
        shot.setPos(point);
        shot.deflect(
                (entity, by, random) -> {
                    entity.setDeltaMovement(velocity);
                    entity.hasImpulse = true;
                },
                p,
                p,
                false);
        shot.setOwner(p);
        shot.setDeltaMovement(velocity);
        shot.hurtMarked = true;
        p.serverLevel()
                .sendParticles(
                        ParticleTypes.CRIT, point.x, point.y, point.z, 9, .055, .055, .055, .05);
        p.serverLevel()
                .playSound(
                        null,
                        point.x,
                        point.y,
                        point.z,
                        SoundEvents.AMETHYST_CLUSTER_BREAK,
                        SoundSource.PLAYERS,
                        .7F,
                        1.9F);
        return shot;
    }

    // Project the crossing onto the blade actually held at the beginning of the reply.
    private Vec3 contactPoint(ServerPlayer p, Vec3 crossing) {
        var run = Engine.of(p).orElse(null);
        var stand = Engine.standing(p).orElse(null);
        if (run == null || stand == null || !run.node().startsWith("slash_")) return crossing;
        var edge = run.edge(run.part().blows().getFirst(), stand, run.start());
        Vec3 best = edge.getFirst();
        for (int i = 1; i < edge.size(); i++) {
            var a = edge.get(i - 1);
            var d = edge.get(i).subtract(a);
            double u = crossing.subtract(a).dot(d) / Math.max(1e-9, d.lengthSqr());
            var candidate = a.add(d.scale(Math.clamp(u, 0, 1)));
            if (candidate.distanceToSqr(crossing) < best.distanceToSqr(crossing)) best = candidate;
        }
        return best;
    }

    // Intercept on the incoming flight segment. Waiting for the damage packet
    // lets a fast shaft render beyond the defender for one client picture.
    private void meetArrows(ServerPlayer p) {
        var level = p.serverLevel();
        if (p.server.getTickCount() - state(p).raised > 5) return;
        var forward = p.getLookAngle().multiply(1, 0, 1).normalize();
        for (var arrow :
                level.getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(8))) {
            if (!arrow.isAlive() || arrow.getOwner() == p || arrow instanceof ThrownTrident)
                continue;
            var velocity = arrow.getDeltaMovement();
            var origin = arrow.position();
            double closing = -velocity.dot(forward);
            if (closing <= 0) continue;
            double t = (origin.subtract(p.position()).dot(forward) - .68) / closing;
            if (t < 0 || t > 1) continue;
            var point = origin.add(velocity.scale(t));
            if (!p.getBoundingBox()
                    .inflate(.3)
                    .clip(origin, point.add(velocity.normalize()))
                    .isPresent()) continue;
            if (level.clip(
                                    new ClipContext(
                                            origin,
                                            point,
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            arrow))
                            .getType()
                    != HitResult.Type.MISS) continue;
            var first =
                    net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                            level,
                            arrow,
                            origin,
                            point,
                            arrow.getBoundingBox().expandTowards(velocity).inflate(1),
                            entity ->
                                    entity != arrow.getOwner()
                                            && entity.isPickable()
                                            && !entity.isSpectator());
            if (first != null && first.getEntity() != p) continue;
            var source = p.damageSources().arrow(arrow, arrow.getOwner());
            intercept(
                    p,
                    new Impact(
                            source,
                            arrow,
                            point,
                            arrow.getPierceLevel(),
                            (float) Math.ceil(velocity.length() * arrow.getBaseDamage())));
        }
    }

    @Override
    public boolean intercept(ServerPlayer p, Impact hit) {
        var shot = hit.shot();
        var source = hit.source();
        var s = state(p);
        long now = p.server.getTickCount();
        if (shot.getOwner() == p
                || source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)
                || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)) return false;
        if (shot.getOwner() != null
                && shot.getOwner()
                        .getType()
                        .is(
                                net.minecraft.tags.TagKey.create(
                                        net.minecraft.core.registries.Registries.ENTITY_TYPE,
                                        ResourceLocation.parse("c:bosses")))
                && !source.is(
                        net.minecraft.tags.TagKey.create(
                                net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                                ResourceLocation.parse("slop_combat:perfect_blockable"))))
            return false;
        if (s.clash != now) {
            if (!Blocks.isUp(p) || now - s.raised > 5) return false;
            if (hit.pierce() > 0) source = new DamageSource(source.typeHolder(), hit.point());
            s.incoming = shot;
            try {
                Blocks.hit(
                        p,
                        source,
                        false,
                        new Blocks.Amount() {
                            float damage = hit.amount();

                            public float get() {
                                return damage;
                            }

                            public void set(float n) {
                                damage = n;
                            }
                        });
            } finally {
                s.incoming = null;
            }
            if (s.clash != now) return false;
        } else {
            var face = p.getLookAngle().multiply(1, 0, 1).normalize();
            var delta = shot.position().subtract(p.position());
            if (delta.dot(face) < .5 * delta.horizontalDistance()) return false;
        }
        // Vanilla finishes onHit after a cancelled damage call, potentially reversing
        // or discarding the incoming shaft. Continue its flight with a fresh entity.
        var point = contactPoint(p, hit.point());
        if (shot instanceof ShulkerBullet) reflect(p, shot, point);
        else if (shot.getType().create(p.serverLevel()) instanceof Projectile out) {
            var data = shot.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            data.remove("UUID");
            out.load(data);
            out.setDeltaMovement(shot.getDeltaMovement());
            reflect(p, out, point);
            if (p.serverLevel().addFreshEntity(out)) {
                shot.setOwner(p);
                shot.discard();
            }
        }
        return true;
    }

    private void restore(ServerPlayer p, State s, List<WeaponSession.Cut> cuts) {
        var l = settings.get(p);
        for (var c : cuts)
            s.grip.defer(
                    c.victim(),
                    c.localPoint().add(c.victim().position()),
                    c.damage(),
                    c.stagger(),
                    l.duration,
                    l.perTarget,
                    l.total);
    }

    // The normal sweep resolves on the closing side of a tick. Test the opening
    // edge too, before a second input can retract a blade already in contact.
    private void touch(ServerPlayer p, State s) {
        Run run = s.reply;
        if (run == null || run.tick(p.server.getTickCount()) != 1) return;
        var stand = Engine.standing(p).orElse(null);
        if (stand == null || !s.grip.active() || WeaponSession.staggered(p)) return;
        var blow = run.part().blows().getFirst();
        for (double at = .5; at <= 2; at += .125) {
            touchEdge(p, run, blow, run.time(at), run.edge(blow, stand, run.time(at)));
        }
    }

    private void touchEdge(ServerPlayer p, Run run, Graph.Blow blow, double time, List<Vec3> edge) {
        for (int i = 1; i < edge.size(); i++) {
            var a = edge.get(i - 1);
            var b = edge.get(i);
            var bounds = new net.minecraft.world.phys.AABB(a, b).inflate(blow.radius());
            for (var mob : p.serverLevel().getEntitiesOfClass(LivingEntity.class, bounds)) {
                if (mob == p) continue;
                var box = mob.getBoundingBox().inflate(blow.radius());
                var point = box.contains(a) ? a : box.clip(a, b).orElse(null);
                if (point == null || !p.hasLineOfSight(mob)) continue;
                var contact =
                        new Contact(
                                p.getId(),
                                run.action(),
                                blow.id(),
                                Graph.Side.MAIN,
                                time,
                                mob.getId(),
                                point,
                                Vec3.ZERO);
                beforeHit(p, run, blow, contact, mob);
            }
        }
    }

    private void update(ServerPlayer p, State s) {
        touch(p, s);
        var bank = s.grip.bank();
        long now = p.server.getTickCount();

        if (bank.isEmpty()) {
            s.interrupted = false;
            s.still = false;
            s.idle = 0;
            return;
        }
        if (now % 6 == 0 && now - s.clash > 8) {
            for (var c : bank) {
                var point = c.localPoint().add(c.victim().position());
                for (int i = -2; i <= 2; i++)
                    p.serverLevel()
                            .sendParticles(
                                    ParticleTypes.CRIT,
                                    point.x + .09 * i,
                                    point.y + .055 * i,
                                    point.z,
                                    1,
                                    0,
                                    0,
                                    0,
                                    0);
            }
        }
        var run = Engine.of(p).orElse(null);
        boolean quiet =
                p.onGround()
                        && !p.isSwimming()
                        && !Blocks.isUp(p)
                        && s.last != null
                        && s.last.subtract(p.position()).horizontalDistance() < .02;
        s.last = p.position();
        if (!quiet) {
            s.idle = 0;
            if (!Blocks.isUp(p)) s.still = false;
            return;
        }
        if (run == null && s.idle == 1) start(p, s, "lower");
        if (run != null && !run.node().startsWith("lower")) {
            double at = run.part().from() + run.tick(now);
            boolean ready =
                    switch (run.node()) {
                        case "follow_3" -> at >= 75;
                        case "follow_giant_3" -> at >= 75;
                        case "special" -> at >= 11;
                        case "release" -> at >= 53;
                        default -> false;
                    };
            if (!ready) {
                s.idle = 0;
                return;
            }
        }
        s.idle++;
        boolean authored = run != null && !run.node().startsWith("lower");
        s.still = authored || s.idle > 14;
        if (s.idle >= (authored ? 6 : 20)) {
            s.idle = 0;
            s.still = false;
            s.grip.open(payoutBonus(p, s));
            s.interrupted = false;
        }
    }

    private double payoutBonus(ServerPlayer p, State s) {
        return payoutBonus(settings.get(p).bonus, s.interrupted);
    }

    static double payoutBonus(double bonus, boolean interrupted) {
        return interrupted ? .75 * bonus : bonus;
    }

    public float incoming(ServerPlayer p, DamageSource source, float loss) {
        if (loss > 0) {
            var s = state(p);
            s.interrupted = !s.grip.bank().isEmpty();
            s.idle = 0;
            s.still = false;
            if (s.reply != null && Engine.of(p).filter(s.reply::sameVisit).isPresent())
                Engine.stop(p);
            s.reply = null;
            s.saved = null;
            s.buffered = null;
            s.attacker = null;
        }
        return loss;
    }

    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        double distance = player.position().subtract(victim.position()).horizontalDistance();
        double draw = Math.clamp((1.85 - distance) / .45, 0, 1);
        return victim instanceof LivingEntity body && Harm.isBoss(body)
                ? .74 + .92 * draw
                : .34 + 1.02 * draw;
    }

    public Resolution beforeHit(
            ServerPlayer p, Run run, Graph.Blow blow, Contact contact, Entity target) {
        if (!(target instanceof LivingEntity mob)
                || !mob.isAlive()
                || !Targets.sweptUp(p, mob)
                || mob instanceof ServerPlayer other && Blocks.covers(other, p))
            return Resolution.MISS;
        var s = state(p);
        boolean slash = run.node().startsWith("slash_");
        if (slash && s.reply == null) return Resolution.MISS;
        if (!s.struck.add(mob.getUUID())) return Resolution.MISS;
        var l = settings.get(p);
        // Price a draw through the middle of the blade above a grazing point.
        double base = p.getAttributeValue(Attributes.ATTACK_DAMAGE) * force(p, run, mob);
        // A single early tap is harmless. Repeated attempts before the edge
        // arrives reduce this cut only. Never discard or delay the next link.
        if (!slash && s.rushed != null && run.sameVisit(s.rushed) && s.early >= 2) base *= .50;
        if (!slash) {
            p.serverLevel().broadcastDamageEvent(mob, p.damageSources().playerAttack(p));
            if (!WeaponSession.fixed(mob)) {
                var away = mob.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                double step = .075 * (1 - mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                mob.push(away.x * step, 0, away.z * step);
            }
        }
        s.grip.defer(
                mob,
                contact.place(),
                base * blow.damage(),
                blow.stagger(),
                l.duration,
                l.perTarget,
                l.total);
        if (slash) {
            var keep =
                    s.all && !s.opened && (s.projectile || mob.getUUID().equals(s.attacker))
                            ? List.<WeaponSession.Cut>of()
                            : s.grip.bank().stream().filter(c -> c.victim() != mob).toList();
            if (!keep.isEmpty()) {
                var pay = s.grip.bank().stream().filter(c -> c.victim() == mob).toList();
                s.grip.forget(l.total);
                restore(p, s, pay);
            }
            if (s.projectile || mob.getUUID().equals(s.attacker)) s.opened = true;
            s.grip.open(payoutBonus(p, s));
            if (keep.isEmpty()) s.interrupted = false;
            restore(p, s, keep);
        }
        return Resolution.STORED;
    }

    public static String catchAt(String node, double at) {
        if (node.startsWith("lower")) return "fold";
        if (node.startsWith("into_")) return catchAt(node.substring(5), at - 14);
        return switch (node) {
            case "main", "follow_1", "follow_2", "giant", "follow_giant_1", "follow_giant_2" ->
                    at >= 14 && at < 15
                            ? "low"
                            : at >= 30 && at < 31 ? "high" : at >= 45 ? "wide" : "";
            case "follow_3" -> at >= 70 && at < 90 ? "fold" : "";
            case "follow_giant_3" -> at >= 66 && at < 84 ? "fold" : "";
            case "back" -> at >= 17 && at <= 20 ? "fold" : "";
            case "left", "sprint" -> at >= 20 ? "fold" : "";
            case "right" -> at >= 21 ? "fold" : "";
            case "jump" -> at >= 23 ? "fold" : "";
            case "crouch" -> at >= 19 ? "fold" : "";
            case "release" -> at >= 40 && at < 59 ? "fold" : "";
            case "special", "lower" -> "fold";
            default -> "";
        };
    }

    public boolean canRaise(ServerPlayer p, Run run) {
        boolean allowed =
                run == null
                        || !catchAt(
                                        run.node(),
                                        run.part().from() + run.tick(p.server.getTickCount()))
                                .isEmpty();
        if (allowed) state(p).raised = p.server.getTickCount();
        return allowed;
    }

    public void over(ServerPlayer p, Run run) {
        var s = state(p);
        s.reply = null;
        int now = p.server.getTickCount();
        double at = run.part().from() + run.tick(now);
        if (Blocks.isUp(p)) {
            String key = catchAt(run.node(), at);
            if (key.isEmpty()) return;
            if (run.node().startsWith("lower") && now <= s.catchEnd) key = s.entry;
            s.catchEnd = now + 5;
            s.entry = key;
        } else if (now >= run.end()) {
            String key = catchAt(run.node(), at);
            s.catchEnd = now + Graph.KEEP;
            s.entry = key.isEmpty() ? "fold" : key;
        }
    }

    // Only the clash grants the slash. Ordinary links still need a player press.
    private final class Return implements Fighter {
        private final ServerPlayer player;
        private final State state;

        Return(ServerPlayer player, State state) {
            this.player = player;
            this.state = state;
        }

        public LivingEntity body() {
            return player;
        }

        public boolean able(Run run) {
            return state.grip.active() && !WeaponSession.staggered(player);
        }

        public boolean aims(Entity target) {
            return Targets.sweptUp(player, target);
        }

        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            return beforeHit(player, run, blow, contact, victim) == Resolution.STORED;
        }

        public void beat(Run run, Beat beat, String name) {
            if (beat != Beat.NODE) return;
            if (!run.node().startsWith("slash_")) {
                state.buffered = null;
            }
            state.action = run.action();
            state.struck.clear();
            state.reply = run.node().startsWith("slash_") ? run : null;
        }

        public void over(Run run, End end) {
            Odachi.this.over(player, run);
            if (end == End.DONE && run.node().startsWith("slash_")) {
                state.saved =
                        switch (run.node()) {
                            case "slash_low" -> "follow_1";
                            case "slash_high" -> "follow_2";
                            case "slash_wide" -> "follow_3";
                            default -> null;
                        };
                state.expires = player.server.getTickCount() + Graph.KEEP;
            }
        }
    }

    public Choice choose(ServerPlayer p, Run run, Steering keys) {
        state(p).pending = keys;
        return new Choice(null, new Branch(ResourceLocation.parse(kind() + "/special"), 24, false));
    }

    public void pressed(ServerPlayer p, Run run, PressResult result) {
        if (run == null) return;
        var s = state(p);
        if (result == PressResult.DISCARDED) {
            if (s.rushed == null || !run.sameVisit(s.rushed)) {
                s.rushed = run;
                s.early = 0;
            }
            s.early++;
            return;
        }
        if (run.node().startsWith("slash_") || run.node().startsWith("lower"))
            s.buffered = s.pending;
    }

    public String redirect(ServerPlayer p, Run run) {
        var s = state(p);
        if (!run.node().startsWith("lower")) return null;
        if (s.buffered == null) {
            int offset = (int) run.part().from();
            return offset < 16 && run.tick(p.server.getTickCount()) >= 4
                    ? "lower_" + (offset + 4)
                    : null;
        }
        var keys = s.buffered;
        s.buffered = null;
        String reply = p.server.getTickCount() <= s.catchEnd ? s.entry : "fold";
        for (var link :
                run.plan().node("slash_" + (reply.equals("fold") ? "guard" : reply)).links()) {
            if (link.direction().isEmpty()
                    || switch (link.direction().get()) {
                        case LEFT ->
                                keys.across() == io.github.virtuouz.slop.combat.api.StepWay.LEFT;
                        case RIGHT ->
                                keys.across() == io.github.virtuouz.slop.combat.api.StepWay.RIGHT;
                        case BACK ->
                                keys.along() == io.github.virtuouz.slop.combat.api.StepWay.BACK;
                        default -> false;
                    }) return link.to();
        }
        return "main";
    }

    public void tick(ServerPlayer p, Run run) {
        var s = state(p);
        if (s.saved == null) return;
        String next = s.saved;
        s.saved = null;
        if (p.server.getTickCount() <= s.expires && run.node().equals("main")) {
            Engine.stop(p);
            start(p, s, next);
        }
    }

    public void entered(ServerPlayer p, Run run) {
        var s = state(p);
        s.idle = 0;
        s.action = run.action();
        s.still = false;
        s.struck.clear();
    }
}
