package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Hidden stagger bars. Only phase changes travel to observers, including late trackers. */
public final class Knockdown {
    public enum Phase {
        FALL,
        LIE,
        RISE,
        DROP
    }

    public enum From {
        FRONT,
        BACK,
        LEFT,
        RIGHT
    }

    public record Motion(
            Phase phase, From from, float strength, float facing, long start, int ticks) {}

    private static final AttachmentType<Motion> MOTION =
            AttachmentRegistry.create(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "knockdown"),
                    builder ->
                            builder.syncWith(
                                    StreamCodec.composite(
                                            ByteBufCodecs.idMapper(
                                                    id -> Phase.values()[id], Phase::ordinal),
                                            Motion::phase,
                                            ByteBufCodecs.idMapper(
                                                    id -> From.values()[id], From::ordinal),
                                            Motion::from,
                                            ByteBufCodecs.FLOAT,
                                            Motion::strength,
                                            ByteBufCodecs.FLOAT,
                                            Motion::facing,
                                            ByteBufCodecs.VAR_LONG,
                                            Motion::start,
                                            ByteBufCodecs.VAR_INT,
                                            Motion::ticks,
                                            Motion::new),
                                    AttachmentSyncPredicate.all()));
    private static final AttachmentType<Boolean> WARNING =
            AttachmentRegistry.create(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "stagger_warning"),
                    builder ->
                            builder.syncWith(
                                    ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

    private static final Map<LivingEntity, Bar> BARS = new IdentityHashMap<>();
    private static final Map<ServerPlayer, DamageSource> GUARDED = new IdentityHashMap<>();

    private static final class Bar {
        final StaggerPool pool = new StaggerPool();
        Vec3 push = Vec3.ZERO;
        long started;
        boolean bossFight, followed, kneeling;
        int steps, duration;
        double floor;
        boolean stopped, landed, cliff, moving;
        Vec3 descent;
        long landedAt;
        float height;
        float facing;
        float strength;
        From from;
        ServerPlayer attacker;
        KnockdownSettings clock;
    }

    private Knockdown() {}

    static void register() {
        BossBlows.targeting(Knockdown::mayTarget);
        Stagger.provideRecovery(
                player -> {
                    Motion m = motion(player);
                    return m == null
                            ? null
                            : new Stagger.Recovery(m.phase().name(), m.start(), m.ticks());
                },
                player -> {
                    Bar bar = BARS.get(player);
                    return bar != null && bar.pool.protectedAt(player.server.getTickCount());
                });
        Stagger.provideBreakingPoints(Knockdown::breakingPoints);
        Stagger.PLAYER_HIT.register(Knockdown::playerHit);
        Stagger.FILL.register((player, source, excess) -> {
            if (!Rolls.protects(player) && !excluded(player)) {
                if (settings().sources().bossesGivePoints()
                        && source.getEntity() instanceof Mob mob
                        && isBoss(mob))
                    BARS.computeIfAbsent(player, key -> new Bar()).bossFight = true;
                add(
                        player,
                        source.getSourcePosition(),
                        capacity(player) - points(player) + excess,
                        null);
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((body, source, base, taken, blocked) -> {
            if (!blocked && taken >= 6 && body instanceof Mob mob) endKneel(mob);
            if (!(body instanceof ServerPlayer player)
                    || blocked
                    || taken <= 0
                    || GUARDED.get(player) == source) return;
            if (source.getEntity() instanceof Mob boss && isBoss(boss)) {
                if (active(player)) BARS.get(player).followed = true;
                else bossHit(player, source, boss, false);
                return;
            }
            var settings = settings().sources();
            double gain;
            if (source.is(DamageTypeTags.IS_EXPLOSION))
                gain = Math.min(settings.explosionCap(), taken);
            else if (source.getDirectEntity() instanceof AbstractArrow) gain = settings.arrow();
            else if (source.getEntity() instanceof Mob mob
                    && source.getDirectEntity() == mob
                    && (source.is(DamageTypes.MOB_ATTACK)
                            || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                            || source.is(DamageTypes.STING))) {
                gain = meleePoints(mob);
            } else return;
            Stagger.add(player, source, gain);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((body, source, amount) ->
                !(body instanceof ServerPlayer
                                && !mayTarget(body)
                                && source.getEntity() instanceof Mob mob
                                && isBoss(mob))
                        && !(source.getDirectEntity() instanceof LivingEntity attacker
                                && active(attacker)
                                && attacker != body));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            BARS.clear();
            GUARDED.clear();
        });
    }

    private static KnockdownSettings settings() {
        return CombatConfig.get().stagger().knockdown();
    }

    public static @Nullable Motion motion(LivingEntity body) {
        if (!body.level().isClientSide && BARS.isEmpty()) return null;
        return body.getAttached(MOTION);
    }

    public static boolean active(LivingEntity body) {
        // AI and travel ask on every tick. Most servers have no live bars.
        return (body.level().isClientSide || !BARS.isEmpty()) && body.hasAttached(MOTION);
    }

    public static long impactTick(ServerPlayer player) {
        return active(player) ? BARS.get(player).started : -1;
    }

    public static boolean low(LivingEntity body) {
        var m = motion(body);
        return m != null && m.phase() == Phase.LIE;
    }

    public static boolean warned(LivingEntity body) {
        return body.hasAttached(WARNING);
    }

    public static double points(LivingEntity body) {
        var bar = BARS.get(body);
        return bar == null ? 0 : bar.pool.points();
    }

    // A weapon guard can let damage through. The damage event and the later
    // weapon credit must both recognize the original source, even after a break.
    static void guard(ServerPlayer player, DamageSource source, boolean broken) {
        GUARDED.remove(player);
        if (broken) {
            if (source.getEntity() instanceof Mob mob && isBoss(mob))
                bossHit(player, source, mob, true);
            else Stagger.add(player, source, capacity(player) * .5);
        }
        GUARDED.put(player, source);
    }

    private static void playerHit(ServerPlayer player, DamageSource source, double gain) {
        if (GUARDED.get(player) == source || Rolls.protects(player)) return;
        Entity by = source.getEntity();
        if (by instanceof ServerPlayer other && (other == player || !other.canHarmPlayer(player)))
            return;
        if (by instanceof Mob mob && isBoss(mob)) {
            bossHit(player, source, mob, false);
            return;
        }
        add(player, source.getSourcePosition(), gain, null);
    }

    private static double meleePoints(Mob mob) {
        var sources = settings().sources();
        int tier = Mobs.ordinaryRank(mob);
        return tier > 0
                ? sources.melee() + (sources.tierMax() - sources.melee()) * tier / 4.0
                : sources.melee() * scale(mob);
    }

    private static double breakingPoints(ServerPlayer player, DamageSource source) {
        var sources = settings().sources();
        if (source.getDirectEntity() instanceof AbstractArrow) return sources.arrow();
        if (source.getEntity() instanceof Mob mob) {
            if (isBoss(mob)) {
                var blow = BossBlows.current(mob);
                String key = blow == null ? "" : blow.name();
                return sources.bosses().gain(key, capacity(player), 0, false);
            }
            if (mob instanceof net.minecraft.world.entity.monster.Ravager) return sources.tierMax();
            return meleePoints(mob);
        }
        if (source.getEntity() instanceof ServerPlayer attacker) {
            var active = Engine.of(attacker);
            if (active.isPresent()) {
                for (var blow : active.get().part().blows()) {
                    if (blow.impact().knockPoints() > 0) return blow.impact().knockPoints();
                }
            }
            return 10;
        }
        return sources.melee();
    }

    private static void bossHit(
            ServerPlayer player, DamageSource source, Mob mob, boolean brokenGuard) {
        var sources = settings().sources();
        if (!sources.bossesGivePoints() || excluded(player) || Rolls.protects(player)) return;
        var rules = sources.bosses();
        // The spawn blast comes directly from the Wither. Its skulls have their own projectile.
        String fallback =
                mob instanceof WitherBoss
                                && source.getDirectEntity() == mob
                                && source.is(DamageTypeTags.IS_EXPLOSION)
                        ? "minecraft:wither_spawn"
                        : source.typeHolder()
                                .unwrapKey()
                                .map(k -> k.location().toString())
                                .orElse("");
        var blow = BossBlows.current(mob);
        String key = blow == null ? fallback : blow.name();
        // Only knockdowns require a long warning. A short strong strike still earns strong points.
        if (blow != null
                && blow.warning() < rules.minimumWarning()
                && rules.attacks().get(key) == BossRules.Kind.KNOCKDOWN) key = "";
        double gain = rules.gain(key, capacity(player), points(player), brokenGuard);
        if (gain <= 0) return;
        BARS.computeIfAbsent(player, ignored -> new Bar()).bossFight = true;
        add(player, source.getSourcePosition(), gain, null);
    }

    // Followers attack in turns with their boss. Their hits share its ceiling and
    // follow-up allowance, without giving the followers stagger bars of their own.
    private static final TagKey<EntityType<?>> BOSS_FOLLOWERS =
            TagKey.create(
                    Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "boss_followers"));

    private static boolean isBoss(Mob mob) {
        return mob.getType().is(BOSS_FOLLOWERS)
                || Harm.isBoss(mob)
                || Mobs.isMiniboss(mob)
                || mob.getType().is(StaggerBars.STAGGERABLE);
    }

    private static boolean mayTarget(LivingEntity body) {
        if (!(body instanceof ServerPlayer player)
                || body.level().isClientSide
                || !active(body)
                || !settings().sources().bossesGivePoints()) return true;
        Bar bar = BARS.get(body);
        return !bar.followed
                && bar.landed
                && player.server.getTickCount() - bar.started
                        >= Math.max(
                                bar.landedAt
                                        - bar.started
                                        + Math.max(
                                                0,
                                                bar.clock.rollFromTicks() - bar.clock.fallTicks())
                                        + 1,
                                bar.clock.sources().bosses().followDelay());
    }

    private static double scale(Mob mob) {
        return Math.max(mob.getBbWidth() / .6F, mob.getBbHeight() / 2);
    }

    public static double capacity(LivingEntity body) {
        var s = settings();
        if (body instanceof Mob mob) {
            int rank = Mobs.ordinaryRank(mob);
            return rank > 0
                    ? s.mobBar() + (s.largestBar() - s.mobBar()) * rank / 4.0
                    : Math.min(s.largestBar(), s.mobBar() * Math.max(1, scale(mob)));
        }
        return s.playerBar()
                + (s.armoredBar() - s.playerBar()) * Math.min(20, body.getArmorValue()) / 20.0;
    }

    private static boolean excluded(LivingEntity body) {
        if (!body.isAlive()
                || body.isRemoved()
                || body.isInWaterOrBubble()
                || body.isInLava()
                || body.onClimbable()
                || body.isPassenger()
                || body.isSleeping()
                || body.isFallFlying()) return true;
        if (body instanceof ServerPlayer p)
            return p.isCreative() || p.isSpectator() || p.getAbilities().flying || Held.is(p);
        return !(body instanceof Mob mob)
                || Mobs.isMiniboss(mob)
                || Immovable.is(mob)
                || mob.getType().is(StaggerBars.STAGGERABLE)
                || Harm.pinned(mob)
                || Mobs.held(mob);
    }

    static void add(
            LivingEntity body,
            @Nullable Vec3 origin,
            double gain,
            @Nullable ServerPlayer attacker) {
        if (!(gain > 0) || !Double.isFinite(gain) || excluded(body)) return;
        long now = body.getServer().getTickCount();
        Bar bar = BARS.computeIfAbsent(body, key -> new Bar());
        if (active(body) || bar.pool.full() || bar.pool.protectedAt(now)) return;
        double size = capacity(body);
        double excess = bar.pool.fill(now, gain, size);
        boolean full = excess >= 0;
        if (body instanceof ServerPlayer
                && !full
                && bar.pool.points() >= .75 * size
                && !warned(body)) body.setAttached(WARNING, true);
        if (!full) return;
        body.removeAttached(WARNING);
        bar.facing = body.yBodyRot;
        Vec3 forward = Vec3.directionFromRotation(0, bar.facing);
        Vec3 toward =
                origin == null
                        ? forward
                        : origin.subtract(body.position()).multiply(1, 0, 1).normalize();
        if (toward.lengthSqr() < .01) toward = forward;
        double dot = forward.dot(toward);
        bar.from =
                Math.abs(dot) >= Math.sqrt(.5)
                        ? (dot > 0 ? From.FRONT : From.BACK)
                        : (forward.cross(toward).y > 0 ? From.LEFT : From.RIGHT);
        bar.strength = (float) settings().distance(excess);
        bar.push = toward.scale(-bar.strength);
        bar.attacker = attacker;
        begin(body, bar, now);
    }

    public static boolean kneeling(LivingEntity body) {
        var bar = BARS.get(body);
        return bar != null && bar.kneeling && active(body);
    }

    public static void endKneel(Mob mob) {
        if (!kneeling(mob)) return;
        BodyPose.recover(mob);
        finish(mob, BARS.get(mob), mob.getServer().getTickCount());
    }

    private static boolean knees(ServerPlayer player) {
        if (player == null) return false;
        var item =
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
                        player.getMainHandItem().getItem());
        String path =
                item.getNamespace().equals("slop_weapons")
                        ? item.getPath()
                        : item.getNamespace() + "/" + item.getPath();
        var file = ResourceLocation.parse("slop_combat:slop_combat/reaction/" + path + ".json");
        var resource = player.getServer().getResourceManager().getResource(file);
        if (resource.isEmpty()) return false;
        try (var reader = resource.get().openAsReader()) {
            return com.google.gson.JsonParser.parseReader(reader)
                    .getAsJsonObject()
                    .get("reaction")
                    .getAsString()
                    .equals("kneel");
        } catch (java.io.IOException | RuntimeException ex) {
            com.mojang.logging.LogUtils.getLogger().warn("Invalid reaction {}", file, ex);
            return false;
        }
    }

    private static void begin(LivingEntity body, Bar bar, long now) {
        if (!body.onGround()
                || Engine.of(body)
                        .filter(run ->
                                run.part().blows().stream().anyMatch(b -> b.impact().committed()))
                        .isPresent()) return;
        bar.pool.empty();
        bar.started = now;
        bar.followed = false;
        if (body instanceof ServerPlayer player && settings().sources().bossesGivePoints()) {
            if (!bar.bossFight)
                bar.bossFight =
                        !player.level()
                                .getEntitiesOfClass(
                                        Mob.class,
                                        player.getBoundingBox().inflate(64),
                                        mob -> isBoss(mob) && BossBlows.fighting(mob, player))
                                .isEmpty();
        }
        bar.clock = settings();
        bar.steps = 0;
        bar.height = body.getDimensions(Pose.STANDING).height();
        bar.floor = body.getY();
        bar.stopped = false;
        bar.landed = false;
        bar.duration = bar.clock.duration(bar.strength);
        bar.descent = null;
        bar.cliff = false;
        bar.kneeling = body instanceof Mob && !WeaponSession.fixed(body) && knees(bar.attacker);
        if (bar.kneeling) {
            BodyPose.kneel((Mob) body);
            phase(body, bar, Phase.LIE, 40);
        } else {
            plan(body, bar);
            phase(body, bar, bar.cliff ? Phase.DROP : Phase.FALL, bar.duration);
        }
        body.stopUsingItem();
        body.setDeltaMovement(Vec3.ZERO);
        if (body instanceof ServerPlayer p) {
            Blocks.lower(p);
            PlayerMoves.guard(p);
        } else if (body instanceof Mob mob) {
            Engine.stop(mob);
            StaggerBars.halt(mob, bar.attacker);
        }
        bar.attacker = null;
        if (!body.isSilent())
            body.level()
                    .playSound(
                            null,
                            body.getX(),
                            body.getY(),
                            body.getZ(),
                            SoundEvents.PLAYER_BIG_FALL,
                            body.getSoundSource(),
                            .85F,
                            .65F);
    }

    private static void phase(LivingEntity body, Bar bar, Phase phase, int duration) {
        body.setAttached(
                MOTION,
                new Motion(
                        phase,
                        bar.from,
                        bar.strength,
                        bar.facing,
                        body.level().getGameTime(),
                        duration));
        body.refreshDimensions();
    }

    private static boolean room(LivingEntity body) {
        var box = body.getBoundingBox().setMaxY(body.getY() + BARS.get(body).height).deflate(1e-6);
        return !body.level().getBlockCollisions(body, box).iterator().hasNext();
    }

    static boolean mayRoll(ServerPlayer p) {
        if (!active(p)) return true;
        Bar bar = BARS.get(p);
        var s = bar.clock;
        long age = p.server.getTickCount() - bar.started;
        return (bar.landed
                                && (!bar.cliff || p.onGround())
                                && p.server.getTickCount() - bar.landedAt
                                        >= Math.max(0, s.rollFromTicks() - s.fallTicks())
                        || !bar.cliff
                                && age >= bar.duration - s.rollThroughTicks()
                                && age < bar.duration)
                && room(p);
    }

    static void rolled(ServerPlayer player) {
        if (active(player)) finish(player, BARS.get(player), player.server.getTickCount());
    }

    private static void finish(LivingEntity body, Bar bar, long now) {
        body.removeAttached(POSITION);
        body.removeAttached(MOTION);
        body.refreshDimensions();
        int ticks = bar.clock.mobProtection();
        if (body instanceof ServerPlayer) {
            ticks = bar.clock.playerProtection();
            if (bar.bossFight && bar.clock.sources().bossesGivePoints()) {
                // The encounter clock starts on impact, ordinary protection on recovery.
                long remaining = bar.started + bar.clock.sources().bosses().protection() - now;
                ticks = (int) Math.max(ticks, remaining);
            }
        }
        bar.pool.protect(now, ticks);
        bar.bossFight = false;
    }

    // Position updates for the owner. Ordinary observers already interpolate entity movement.
    private static final AttachmentType<List<Vec3>> POSITION =
            AttachmentRegistry.create(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "throw_position"),
                    builder ->
                            builder.syncWith(
                                    ByteBufCodecs.fromCodec(Vec3.CODEC.listOf()),
                                    AttachmentSyncPredicate.targetOnly()));

    // Send one short itinerary. Packet spacing must not decide when the owner advances.
    // Recheck collisions on the server as we go, in case the terrain changes.
    private static void plan(LivingEntity body, Bar bar) {
        if (bar.duration > 128) return;
        var path = new java.util.ArrayList<Vec3>();
        var at = body.position();
        for (int i = 0; i < bar.duration; i++) {
            at = next(body, bar, at);
            if (unsupported(body, bar, at)) {
                bar.cliff = true;
                break;
            }
            path.add(at);
        }
        bar.steps = 0;
        bar.stopped = false;
        if (body instanceof ServerPlayer) body.setAttached(POSITION, List.copyOf(path));
    }

    public static int follow(LivingEntity body, int step) {
        var path = body.getAttached(POSITION);
        if (path == null || path.isEmpty()) return 0;
        int index = flying(body) ? Math.min(step, path.size() - 1) : path.size() - 1;
        body.setPos(path.get(index));
        return index + 1;
    }

    public static boolean flying(LivingEntity body) {
        var motion = motion(body);
        return motion != null && (motion.phase() == Phase.FALL || motion.phase() == Phase.DROP);
    }

    private static double progress(Bar bar, int step) {
        double t = Math.min(1, step / (double) bar.duration);
        if (bar.strength <= 1.5) return t * (2 - t);
        // Reserve the last half block for the landing slide.
        double end = 1 - 2.0 / bar.duration;
        double slide = .5 / bar.strength;
        if (t < end) return t / end * (1 - slide);
        double left = (1 - t) / (1 - end);
        return 1 - slide * left * left;
    }

    private static Vec3 next(LivingEntity body, Bar bar, Vec3 at) {
        double before = progress(bar, bar.steps);
        double after = progress(bar, ++bar.steps);
        Vec3 horizontal = bar.stopped ? Vec3.ZERO : bar.push.scale(after - before);
        Vec3 to = at.add(horizontal);
        var level = body.level();
        if (body instanceof ServerPlayer && !bar.clock.flight().playersThrownOverEdges()) {
            AABB sole =
                    new AABB(
                            to.x - .01,
                            bar.floor - .09,
                            to.z - .01,
                            to.x + .01,
                            bar.floor,
                            to.z + .01);
            if (!level.getBlockCollisions(body, sole).iterator().hasNext()) {
                bar.stopped = true;
                horizontal = Vec3.ZERO;
            }
        }
        double t = Math.min(1, bar.steps / (double) Math.max(1, bar.duration - 2));
        double height = Math.max(0, bar.strength - 1.5) * .23;
        double dy = bar.floor + 4 * height * t * (1 - t) - at.y;

        Vec3 want = horizontal.add(0, dy, 0);
        Vec3 delta =
                Entity.collideBoundingBox(
                        body,
                        want,
                        body.getBoundingBox().move(at.subtract(body.position())),
                        level,
                        List.of());
        if (delta.subtract(want).horizontalDistanceSqr() > 1e-10) bar.stopped = true;
        return at.add(delta);
    }

    private static boolean unsupported(LivingEntity body, Bar bar, Vec3 at) {
        if (at.y > bar.floor + .001) return false;
        var feet = body.getBoundingBox().move(at.subtract(body.position())).move(0, -.015, 0);
        return !body.level().getBlockCollisions(body, feet).iterator().hasNext();
    }

    // Only the server's own move may pass the movement lock during flight.
    public static boolean descending(LivingEntity body) {
        var bar = BARS.get(body);
        return bar != null && bar.moving;
    }

    private static void drop(LivingEntity body, Bar bar) {
        Vec3 from = body.position();
        Vec3 speed = bar.descent;
        bar.moving = true;
        try {
            body.setDeltaMovement(speed);
            body.move(net.minecraft.world.entity.MoverType.SELF, speed);
        } finally {
            bar.moving = false;
        }
        Vec3 moved = body.position().subtract(from);
        if (body instanceof ServerPlayer player)
            player.doCheckFallDamage(moved.x, moved.y, moved.z, body.onGround());
        Vec3 after = body.getDeltaMovement();
        // Block landing callbacks may have reflected the velocity (slime, beds).
        // A bounce too small to lift the feet on the next tick has settled.
        bar.landed = body.onGround() && after.y <= body.getGravity();
        bar.descent = after.add(0, -body.getGravity(), 0).multiply(.91, .98, .91);
        body.setDeltaMovement(Vec3.ZERO);
    }

    private static void release(LivingEntity body, Bar bar, long now) {
        if (bar.descent != null && flying(body) && !body.isPassenger() && body.isAlive()) {
            body.setDeltaMovement(bar.descent);
            body.hurtMarked = true;
        }
        finish(body, bar, now);
    }

    private static void step(LivingEntity body, Bar bar) {
        if (bar.descent != null) {
            bar.steps++;
            drop(body, bar);
        } else {
            var from = body.position();
            var to = next(body, bar, from);
            boolean edge = unsupported(body, bar, to);
            body.setPos(to);
            body.setDeltaMovement(Vec3.ZERO);
            body.fallDistance = 0;
            boolean ground =
                    !edge
                            && !body.level()
                                    .noCollision(body, body.getBoundingBox().move(0, -.015, 0));
            body.setOnGround(ground);
            if (edge) {
                bar.cliff = true;
                bar.descent = to.subtract(from).add(0, -body.getGravity(), 0);
            }
            bar.landed = bar.steps >= bar.duration && ground;
        }
        if (body instanceof ServerPlayer) {
            var path = body.getAttached(POSITION);
            if (path == null
                    || bar.steps > path.size()
                    || path.get(bar.steps - 1).distanceToSqr(body.position()) > 1e-8)
                body.setAttached(POSITION, List.of(body.position()));
        }
    }

    static void tick(long now) {
        if (!GUARDED.isEmpty()) GUARDED.clear();
        if (BARS.isEmpty()) return;
        for (var body : List.copyOf(BARS.keySet())) {
            Bar bar = BARS.get(body);
            if (bar.pool.protectedAt(now) && !body.isRemoved() && body.isAlive()) continue;
            if (excluded(body)) {
                if (active(body)) {
                    release(body, bar, now);
                    if (body.isAlive() && !body.isRemoved()) continue;
                }
                body.removeAttached(WARNING);
                BARS.remove(body);
                continue;
            }
            Motion m = motion(body);
            if (m == null) {
                if (bar.pool.full()) begin(body, bar, now);
                else {
                    var s = settings();
                    bar.pool.tick(now, s.drainPerSecond() / 20.0, s.drainDelay(), 0);
                    if (warned(body) && bar.pool.points() < .75 * capacity(body))
                        body.removeAttached(WARNING);
                    if (bar.pool.points() == 0 && !bar.pool.protectedAt(now)) BARS.remove(body);
                }
                continue;
            }
            body.setDeltaMovement(0, Math.min(0, body.getDeltaMovement().y), 0);
            if (flying(body)) {
                if (now <= bar.started) continue;
                step(body, bar);
                if (excluded(body)) {
                    release(body, bar, now);
                    continue;
                }
                if (!bar.landed) continue;
                bar.landedAt = now;
                phase(body, bar, Phase.LIE, bar.clock.lieTicks());
                continue;
            }
            if (body.level().getGameTime() - m.start() < m.ticks()) continue;
            switch (m.phase()) {
                case LIE -> {
                    if (bar.kneeling) finish(body, bar, now);
                    else if (room(body)) phase(body, bar, Phase.RISE, bar.clock.riseTicks());
                }
                case RISE -> finish(body, bar, now);
            }
        }
    }
}
