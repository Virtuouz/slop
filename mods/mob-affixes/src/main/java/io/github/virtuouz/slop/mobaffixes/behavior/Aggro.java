package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.mobaffixes.Parts;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.AggroSettings;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Whom a mob with a tier fights: whoever did it the most damage lately. Every change of its target
 * is decided here. While it remembers no damage, vanilla decides. Nothing is saved.
 *
 * <p>There is no lock of its own: the mob's target is the choice, and {@link #decide} keeps others
 * from changing it.
 */
public final class Aggro {
    private static final AttachmentType<State> STATE =
            AttachmentRegistry.create(SlopMobAffixes.id("aggro"));
    private static final Set<Mob> FIGHTING = new LinkedHashSet<>();
    private static final int TURN_TICKS = 10;
    private static final int CHECK_EVERY = 20;
    private static final float TURN_DEGREES = 36;

    // Above 0 while this class sets a target itself.
    private static int forcing;

    private Aggro() {}

    /** One hit by a player, or by something of theirs. */
    private record Dealt(long time, UUID player, float damage) {}

    private static final class State {
        final Deque<Dealt> dealt = new ArrayDeque<>();

        /** When each player last hurt it or was hurt by it. */
        final Map<UUID, Long> inFight = new HashMap<>();

        /** Lost their place as they couldn't be got at, and can't take it back until they can. */
        final Set<UUID> stranded = new HashSet<>();

        /** The target as last seen, to notice changes. */
        @Nullable LivingEntity chosen;

        /** Whom a move or title of its own wants it to hunt, ahead of the list. */
        @Nullable LivingEntity claimed;

        long claimedUntil;

        /** A claim ended and the list has yet to take over again. */
        boolean repick;

        BooleanSupplier claimHolds = () -> false;
        long holdUntil;
        long turnUntil;
        long unreachableSince = -1;
        @Nullable UUID litBy;
        @Nullable UUID poisonedBy;
        @Nullable UUID witheredBy;
    }

    /** A player and the damage it remembers from them. */
    public record Damage(UUID player, String name, float damage) {}

    /**
     * A player in the fight.
     *
     * @param damage what they did to it lately, which may be nothing
     */
    public record Fighter(ServerPlayer player, float damage, double distance, boolean canSee) {}

    public static void register() {
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                drop(mob);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> FIGHTING.clear());
        ServerTickEvents.END_WORLD_TICK.register(Parts.TARGETS.world(Aggro::tick));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Mob mob) {
                drop(mob);
            } else if (entity instanceof ServerPlayer player) {
                FIGHTING.forEach(mob -> forget(mob, player.getUUID()));
            }
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, damage, blocked) -> {
            if (!blocked
                    && victim instanceof ServerPlayer player
                    && source.getEntity() instanceof Mob mob
                    && follows(mob)) {
                state(mob).inFight.put(player.getUUID(), mob.level().getGameTime());
            }
        });
    }

    /** What the mob's target becomes when this one is asked for. */
    public static @Nullable LivingEntity decide(Mob mob, @Nullable LivingEntity requested) {
        Parts.TARGETS.enter();
        try {
            return decideUnmeasured(mob, requested);
        } finally {
            Parts.TARGETS.exit();
        }
    }

    private static @Nullable LivingEntity decideUnmeasured(
            Mob mob, @Nullable LivingEntity requested) {
        State state = mob.getAttached(STATE);
        // Never direct a fresh attack at a player still recovering from the previous one.
        if (forcing == 0 && !BossBlows.mayTarget(requested) && boss(mob)) {
            return state == null ? null : successor(mob, state);
        }
        if (state == null || forcing > 0 || !settings().enabled() || overruled(mob)) {
            return requested;
        }
        long now = mob.level().getGameTime();
        if (claimed(mob, state, now)) {
            LivingEntity current = mob.getTarget();
            return current != null && busy(mob) && eligible(mob, current) ? current : state.claimed;
        }
        prune(state, now);
        if (state.dealt.isEmpty()) {
            return requested;
        }
        LivingEntity current = mob.getTarget();
        if (current != null && eligible(mob, current)) {
            if (requested == current) {
                return requested;
            }
            if (busy(mob)) {
                return current;
            }
            // Other mobs can still draw it off, as in vanilla. Their pets count as them.
            boolean fromPlayer =
                    requested == null || requested instanceof Player || ownerOf(requested) != null;
            return current instanceof Player && fromPlayer ? current : requested;
        }
        if (state.chosen != null && !eligible(mob, state.chosen) && !busy(mob)) {
            LivingEntity next = successor(mob, state);
            return next != null ? next : requested;
        }
        return requested;
    }

    /** Turns it to someone at once, whatever the list says. For the command. */
    public static void turnTo(Mob mob, LivingEntity target) {
        State state = mob.getAttached(STATE);
        if (state != null) {
            state.claimed = null;
        }
        set(mob, target);
    }

    /**
     * For a boss with a reason of its own to hunt someone, which comes ahead of the list. Call it
     * again and again while the reason lasts: the list takes over once the calls stop.
     *
     * @param ticks until the next call is due
     * @param holds whether the reason still stands, which may end between two calls
     */
    static void claim(Mob mob, LivingEntity prey, int ticks, BooleanSupplier holds) {
        if (!follows(mob)) {
            mob.setTarget(prey);
            return;
        }
        if (overruled(mob)) {
            return;
        }
        State state = state(mob);
        state.claimed = prey;
        state.claimHolds = holds;
        state.claimedUntil = mob.level().getGameTime() + ticks;
        if (mob.getTarget() != prey && !busy(mob)) {
            set(mob, prey);
        }
    }

    /**
     * Health and absorption that a hit really took, after armor, wards and weak states. It is never
     * more than the mob had.
     */
    public static void lost(Mob mob, DamageSource source, float amount) {
        Parts.TARGETS.enter();
        try {
            lostUnmeasured(mob, source, amount);
        } finally {
            Parts.TARGETS.exit();
        }
    }

    private static void lostUnmeasured(Mob mob, DamageSource source, float amount) {
        if (amount <= 0 || AffixedMobs.get(mob).tier() == Tier.NONE) {
            return;
        }
        UUID player = credit(mob, source);
        if (player == null) {
            return;
        }
        Fight.dealt(mob, player, amount);
        if (!settings().enabled()) {
            return;
        }
        State state = state(mob);
        long now = mob.level().getGameTime();
        state.dealt.add(new Dealt(now, player, amount));
        state.inFight.put(player, now);
        // A burning arrow sets it alight just before it hits.
        if (source.getDirectEntity() instanceof Projectile shot && shot.isOnFire()) {
            state.litBy = player;
        }
    }

    /** The fight is over: it forgets everyone and goes for nobody. */
    static void calm(Mob mob) {
        drop(mob);
        set(mob, null);
        mob.setLastHurtByMob(null);
    }

    /** It was set alight, by the weapon of this one. */
    public static void lit(Mob mob, @Nullable Entity by) {
        UUID player = playerBehind(by);
        if (player != null && follows(mob)) {
            state(mob).litBy = player;
        }
    }

    /** It got an effect from this one, who may be nobody. */
    public static void afflicted(Mob mob, MobEffectInstance effect, @Nullable Entity by) {
        boolean poison = effect.is(MobEffects.POISON);
        if (!poison && !effect.is(MobEffects.WITHER) || !follows(mob)) {
            return;
        }
        UUID player = playerBehind(by);
        State state = player != null ? state(mob) : mob.getAttached(STATE);
        if (state == null) {
            return;
        }
        if (poison) {
            state.poisonedBy = player;
        } else {
            state.witheredBy = player;
        }
    }

    /** The damage it remembers, the most first. */
    public static List<Damage> damage(Mob mob) {
        State state = mob.getAttached(STATE);
        if (state == null) {
            return List.of();
        }
        prune(state, mob.level().getGameTime());
        return totals(state).entrySet().stream()
                .map(entry -> {
                    ServerPlayer player = player(mob, entry.getKey());
                    String name =
                            player != null
                                    ? player.getGameProfile().getName()
                                    : entry.getKey().toString();
                    return new Damage(entry.getKey(), name, entry.getValue());
                })
                .sorted(Comparator.comparingDouble(Damage::damage).reversed())
                .toList();
    }

    /**
     * Everyone in the fight: they hurt it or were hurt by it lately, or are its target. Only those
     * it could still go for, though at any distance. The most damage first, those who are down
     * last.
     */
    public static List<Fighter> fight(Mob mob) {
        Set<UUID> ids = new LinkedHashSet<>();
        Map<UUID, Float> totals = Map.of();
        State state = mob.getAttached(STATE);
        if (state != null) {
            prune(state, mob.level().getGameTime());
            ids.addAll(state.inFight.keySet());
            totals = totals(state);
        }
        if (mob.getTarget() instanceof ServerPlayer target) {
            ids.add(target.getUUID());
        }
        List<Fighter> fighters = new ArrayList<>();
        for (UUID id : ids) {
            ServerPlayer player = player(mob, id);
            if (player != null && !gone(mob, player)) {
                fighters.add(
                        new Fighter(
                                player,
                                totals.getOrDefault(id, 0F),
                                mob.distanceTo(player),
                                mob.hasLineOfSight(player)));
            }
        }
        // Whoever is down comes last: most moves look for the first that fits.
        fighters.sort(
                Comparator.comparing((Fighter fighter) -> Downed.is(fighter.player()))
                        .thenComparing(Comparator.comparingDouble(Fighter::damage).reversed()));
        return fighters;
    }

    /** One tick for the mobs of a world that are in a fight. */
    public static void tick(ServerLevel level) {
        if (FIGHTING.isEmpty()) {
            return;
        }
        for (Mob mob : new ArrayList<>(FIGHTING)) {
            if (mob.level() == level && level.isPositionEntityTicking(mob.blockPosition())) {
                State state = mob.getAttached(STATE);
                if (state == null || !mob.isAlive() || mob.isRemoved()) {
                    drop(mob);
                } else if (ZombieAbilities.ShallowGrave.isBuried(mob)) {
                    standStill(state);
                } else if (settings().enabled()) {
                    update(mob, state, level.getGameTime());
                }
            }
        }
    }

    /**
     * A tick in which time doesn't pass for it, as it lies in a grave: it forgets nobody, and
     * judges nobody out of its reach.
     */
    private static void standStill(State state) {
        for (int i = state.dealt.size(); i > 0; i--) {
            Dealt hit = state.dealt.removeFirst();
            state.dealt.addLast(new Dealt(hit.time() + 1, hit.player(), hit.damage()));
        }
        state.inFight.replaceAll((player, time) -> time + 1);
        state.unreachableSince = -1;
    }

    private static void update(Mob mob, State state, long now) {
        prune(state, now);
        if (!mob.isOnFire()) {
            state.litBy = null;
        }
        if (!mob.hasEffect(MobEffects.POISON)) {
            state.poisonedBy = null;
        }
        if (!mob.hasEffect(MobEffects.WITHER)) {
            state.witheredBy = null;
        }
        if (state.claimed != null && !claimed(mob, state, now)) {
            state.claimed = null;
            state.repick = true;
        }
        if (!overruled(mob)) {
            if (state.claimed != null) {
                // A move that was running when the claim began is over now.
                if (mob.getTarget() != state.claimed && !busy(mob)) {
                    set(mob, state.claimed);
                }
            } else if (!busy(mob)) {
                choose(mob, state, now);
            }
            notice(mob, state, now);
            LivingEntity target = mob.getTarget();
            if (now < state.turnUntil && target != null && target == state.chosen && !busy(mob)) {
                mob.lookAt(target, TURN_DEGREES, 30);
                mob.setYHeadRot(mob.getYRot());
                mob.setYBodyRot(mob.getYRot());
            }
        }
        if (state.dealt.isEmpty()
                && state.inFight.isEmpty()
                && state.claimed == null
                && state.litBy == null
                && state.poisonedBy == null
                && state.witheredBy == null) {
            drop(mob);
        }
    }

    private static boolean claimed(Mob mob, State state, long now) {
        return state.claimed != null
                && now <= state.claimedUntil
                && !gone(mob, state.claimed)
                && state.claimHolds.getAsBoolean();
    }

    private static void choose(Mob mob, State state, long now) {
        boolean repick = state.repick;
        state.repick = false;
        LivingEntity current = mob.getTarget();
        LivingEntity chosen = state.chosen;
        if (chosen != null && (current == null || current == chosen) && !eligible(mob, chosen)) {
            LivingEntity next = successor(mob, state);
            if (next != null) {
                set(mob, next);
            } else if (current != null && gone(mob, current)) {
                set(mob, null);
            }
            return;
        }
        if (repick) {
            // What claimed it is over: straight back to the list.
            LivingEntity best = best(mob, state, null);
            if (best != null) {
                set(mob, best);
                return;
            }
        }
        if (current == null || state.dealt.isEmpty()) {
            return; // how it first notices players stays vanilla
        }
        // A brain forgets what setTarget says, and picks for itself.
        if (chosen != null && current != chosen && usesBrain(mob) && current instanceof Player) {
            set(mob, chosen);
            return;
        }
        if (now >= state.holdUntil) {
            takeOver(mob, state, current);
        }
        if ((now + mob.getId()) % CHECK_EVERY == 0) {
            checkReach(mob, state, mob.getTarget(), now);
        }
    }

    /** Gives the place to a player who has done clearly more, and enough to matter. */
    private static void takeOver(Mob mob, State state, LivingEntity current) {
        if (mob instanceof Witch && current instanceof Raider) {
            return; // she is healing it
        }
        LivingEntity best = best(mob, state, current);
        if (best == null) {
            return;
        }
        Map<UUID, Float> totals = totals(state);
        float theirs = totals.get(best.getUUID());
        float present = totals.getOrDefault(current.getUUID(), 0F);
        double percent =
                boss(mob) ? settings().bossMinDamagePercent() : settings().minDamagePercent();
        if (theirs >= present * settings().switchRatio()
                && theirs >= mob.getMaxHealth() * percent / 100) {
            set(mob, best);
        }
    }

    /** A target it can't reach or see for long loses its place to one that it can. */
    private static void checkReach(Mob mob, State state, @Nullable LivingEntity current, long now) {
        List<Fighter> others = new ArrayList<>(fight(mob));
        others.removeIf(f -> f.player() == current || !eligible(mob, f.player()));
        if (current == null || others.isEmpty()) {
            state.unreachableSince = -1; // nobody else to go for, so no need to look for a path
            return;
        }
        state.stranded.removeIf(id -> {
            ServerPlayer player = player(mob, id);
            return player == null || canGet(mob, player);
        });
        if (canGet(mob, current)) {
            state.unreachableSince = -1;
        } else if (state.unreachableSince < 0) {
            state.unreachableSince = now;
        } else if (now - state.unreachableSince >= ticks(settings().unreachableSeconds())) {
            for (Fighter other : others) {
                if (canGet(mob, other.player())) {
                    state.stranded.add(current.getUUID());
                    set(mob, other.player());
                    return;
                }
            }
        }
    }

    private static boolean canGet(Mob mob, LivingEntity target) {
        if (!mob.hasLineOfSight(target)) {
            return false;
        }
        // A miniboss has to walk up to someone on a pillar, whatever it can throw.
        if (!boss(mob) && shoots(mob)) {
            return true;
        }
        double near = (mob.getBbWidth() + target.getBbWidth()) / 2 + 1.5;
        if (mob.distanceToSqr(target) <= near * near) {
            return true;
        }
        if (!mob.onGround() && !mob.isInWater()) {
            return true; // no path can be found in mid-air, so don't judge
        }
        Path path = mob.getNavigation().createPath(target, 0);
        Node end = path == null ? null : path.getEndNode();
        if (end == null) {
            return false;
        }
        int x = end.x - target.getBlockX();
        int z = end.z - target.getBlockZ();
        double reach = 1.5 + mob.getBbWidth() / 2;
        return x * x + z * z <= reach * reach && Math.abs(end.y - target.getBlockY()) <= 2;
    }

    private static boolean shoots(Mob mob) {
        return mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem
                || mob.getMainHandItem().getItem() instanceof TridentItem
                || mob instanceof Witch
                || BoneShards.throwsShards(mob)
                || mob instanceof Evoker
                || mob instanceof Blaze
                || mob instanceof Ghast
                || mob instanceof Guardian
                || mob instanceof Shulker;
    }

    /** Who is next when the target is gone: the list, or else the nearest player it can see. */
    private static @Nullable LivingEntity successor(Mob mob, State state) {
        LivingEntity best = best(mob, state, state.chosen);
        if (best != null || neutral(mob)) {
            return best;
        }
        LivingEntity nearest = null;
        for (Player player : mob.level().players()) {
            if (player != state.chosen
                    && eligible(mob, player)
                    && (nearest == null || mob.distanceToSqr(player) < mob.distanceToSqr(nearest))
                    && mob.hasLineOfSight(player)) {
                nearest = player;
            }
        }
        return nearest;
    }

    private static boolean neutral(Mob mob) {
        return mob instanceof NeutralMob
                || mob instanceof AbstractPiglin
                || mob instanceof Spider
                        && mob.level().getMaxLocalRawBrightness(mob.blockPosition()) >= 12;
    }

    private static @Nullable LivingEntity best(
            Mob mob, State state, @Nullable LivingEntity except) {
        LivingEntity best = null;
        float most = 0;
        for (Map.Entry<UUID, Float> entry : totals(state).entrySet()) {
            ServerPlayer player = player(mob, entry.getKey());
            if (player != null
                    && player != except
                    && entry.getValue() > most
                    && !state.stranded.contains(entry.getKey())
                    && eligible(mob, player)) {
                best = player;
                most = entry.getValue();
            }
        }
        return best;
    }

    /** Reacts to a new target, however it came. */
    private static void notice(Mob mob, State state, long now) {
        LivingEntity target = mob.getTarget();
        if (target == null || target == state.chosen) {
            return;
        }
        boolean turned = state.chosen != null;
        state.chosen = target;
        state.unreachableSince = -1;
        if (!turned) {
            return;
        }
        double hold = boss(mob) ? settings().bossHoldSeconds() : settings().holdSeconds();
        state.holdUntil = now + ticks(hold);
        state.turnUntil = now + TURN_TICKS;
        announce(mob, target);
        for (Mob called : Summons.of(mob)) {
            // One that a player has hit goes by its own list.
            if (!busy(called)
                    && damage(called).isEmpty()
                    && !(called.getLastHurtByMob() instanceof Player)) {
                set(called, target);
            }
        }
    }

    /** Shows players, without a word, that it turned to someone new. */
    private static void announce(Mob mob, LivingEntity target) {
        if (!boss(mob)) {
            mob.playAmbientSound();
            return;
        }
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 from = mob.getEyePosition();
        Vec3 to = target.position().add(0, target.getBbHeight() / 2, 0);
        Fx.sound(level, from, turnSound(mob.getType()), 2, 0.6);
        Fx.line(level, color(mob).dust(1), from, to, 0.4);
        if (target instanceof ServerPlayer player) {
            player.playNotifySound(
                    SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.HOSTILE, 1, 0.6F);
        }
    }

    private static SoundEvent turnSound(EntityType<?> type) {
        if (type == EntityType.CREEPER) {
            return SoundEvents.CREEPER_HURT; // not its hiss, which warns of a blast
        } else if (type == EntityType.SKELETON) {
            return SoundEvents.SKELETON_AMBIENT;
        } else if (type == EntityType.SPIDER) {
            return SoundEvents.SPIDER_AMBIENT;
        } else if (type == EntityType.ENDERMAN) {
            return SoundEvents.ENDERMAN_AMBIENT;
        } else if (type == EntityType.WITCH) {
            return SoundEvents.WITCH_CELEBRATE;
        } else if (type == EntityType.EVOKER) {
            return SoundEvents.EVOKER_AMBIENT;
        }
        return SoundEvents.ZOMBIE_AMBIENT;
    }

    private static Fx.Theme color(Mob mob) {
        EntityType<?> type = mob.getType();
        if (type == EntityType.CREEPER) {
            return Fx.EMBER;
        } else if (type == EntityType.SKELETON) {
            return Fx.COLD;
        } else if (type == EntityType.SPIDER) {
            return Fx.SILK;
        } else if (type == EntityType.ENDERMAN) {
            return Fx.VOID;
        } else if (type == EntityType.WITCH) {
            return Fx.TOXIC;
        } else if (type == EntityType.EVOKER) {
            return Fx.BLOOD;
        }
        return Fx.GRAVE;
    }

    /** Its target must not change now, so that a warning stays true. */
    private static boolean busy(Mob mob) {
        return Behaviors.isAttacking(mob)
                || mob.isUsingItem()
                || BoneShards.THROW.equals(BossPoses.windingUp(mob))
                || mob instanceof Creeper creeper
                        && (creeper.getSwellDir() > 0 || creeper.isIgnited())
                || mob instanceof SpellcasterIllager caster && caster.isCastingSpell();
    }

    /** A weak state that chooses for itself. */
    private static boolean overruled(Mob mob) {
        Exposure exposure = MoveSet.exposure(mob, Exposure.class);
        return exposure != null && !exposure.followsAggro();
    }

    /** Dead, left, in another dimension, or in creative. */
    private static boolean gone(Mob mob, LivingEntity target) {
        return target.isRemoved() || target.level() != mob.level() || !Effects.canAffect(target);
    }

    private static boolean eligible(Mob mob, LivingEntity target) {
        // One that is angry with a single player has nobody better.
        return (!boss(mob) || BossBlows.mayTarget(target))
                && within(mob, target)
                && !(Downed.is(target) && !neutral(mob) && somebodyStands(mob));
    }

    /** Whether there is someone better to fight than those who are down. */
    private static boolean somebodyStands(Mob mob) {
        return mob.level().players().stream()
                .anyMatch(player ->
                        !Downed.is(player) && within(mob, player) && mob.hasLineOfSight(player));
    }

    private static boolean within(Mob mob, LivingEntity target) {
        double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        return !gone(mob, target)
                && !target.isInvisible()
                && mob.distanceToSqr(target) <= range * range
                && !mob.isAlliedTo(target);
    }

    private static @Nullable UUID credit(Mob mob, DamageSource source) {
        Entity by = source.getEntity();
        if (by != null) {
            return playerBehind(by);
        }
        State state = mob.getAttached(STATE);
        if (state == null) {
            return null;
        }
        if (source.is(DamageTypes.ON_FIRE)) {
            return state.litBy;
        }
        if (source.is(DamageTypes.WITHER)) {
            return state.witheredBy;
        }
        return source.is(DamageTypes.MAGIC)
                        && !source.is(DamageTypeTags.IS_FIRE)
                        && mob.hasEffect(MobEffects.POISON)
                ? state.poisonedBy
                : null;
    }

    private static @Nullable UUID playerBehind(@Nullable Entity by) {
        return by instanceof Player ? by.getUUID() : ownerOf(by);
    }

    private static @Nullable UUID ownerOf(@Nullable Entity pet) {
        return pet instanceof OwnableEntity owned ? owned.getOwnerUUID() : null;
    }

    private static @Nullable ServerPlayer player(Mob mob, UUID id) {
        return ((ServerLevel) mob.level()).getServer().getPlayerList().getPlayer(id);
    }

    private static void set(Mob mob, @Nullable LivingEntity target) {
        forcing++;
        try {
            mob.setTarget(target);
            if (usesBrain(mob)) {
                if (target == null) {
                    mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
                } else {
                    mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
                }
            }
        } finally {
            forcing--;
        }
    }

    private static boolean usesBrain(Mob mob) {
        return mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED);
    }

    private static boolean follows(Mob mob) {
        return settings().enabled() && AffixedMobs.get(mob).tier() != Tier.NONE;
    }

    private static boolean boss(Mob mob) {
        return AffixedMobs.get(mob).tier().isMiniboss();
    }

    private static State state(Mob mob) {
        State state = mob.getAttached(STATE);
        if (state == null) {
            state = new State();
            state.chosen = mob.getTarget();
            mob.setAttached(STATE, state);
            FIGHTING.add(mob);
        }
        return state;
    }

    private static void drop(Mob mob) {
        if (FIGHTING.remove(mob)) {
            mob.removeAttached(STATE);
        }
    }

    private static void forget(Mob mob, UUID player) {
        State state = mob.getAttached(STATE);
        if (state != null) {
            state.dealt.removeIf(hit -> hit.player().equals(player));
            state.inFight.remove(player);
            state.stranded.remove(player);
        }
    }

    private static void prune(State state, long now) {
        long memory = ticks(settings().memorySeconds());
        while (!state.dealt.isEmpty() && now - state.dealt.getFirst().time() >= memory) {
            state.dealt.removeFirst();
        }
        long fight = ticks(settings().fightSeconds());
        state.inFight.values().removeIf(time -> now - time >= fight);
    }

    private static Map<UUID, Float> totals(State state) {
        Map<UUID, Float> totals = new HashMap<>();
        for (Dealt hit : state.dealt) {
            totals.merge(hit.player(), hit.damage(), Float::sum);
        }
        return totals;
    }

    private static long ticks(double seconds) {
        return Math.round(seconds * 20);
    }

    private static AggroSettings settings() {
        return SlopMobAffixes.CONFIG.get().aggro();
    }
}
