package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.mobaffixes.Parts;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.HitProxy;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import org.jetbrains.annotations.Nullable;

/** Connects keywords to what they do, and passes game events on to them. */
public final class Behaviors {
    private static final Map<Keyword, Behavior> ALL = new HashMap<>();
    private static final Set<Mob> LOADED = new LinkedHashSet<>();
    private static final int SIZE_CHECK_TICKS = 20;
    private static int keywordDamageDepth;

    /** The scale modifier of a skeleton boss that is down to its skull. */
    static final ResourceLocation UNSTRUNG_SIZE = SlopMobAffixes.id("unstrung_size");

    /** Whether it is down to its skull. The modifier reaches players with the mod too. */
    public static boolean isSkull(LivingEntity entity) {
        // Both are asked for while the entity is still being made.
        AttributeMap attributes = entity.getAttributes();
        AttributeInstance scale =
                attributes == null ? null : attributes.getInstance(Attributes.SCALE);
        return scale != null && scale.hasModifier(UNSTRUNG_SIZE);
    }

    /**
     * The hitbox of a mob shrunk to a skull: as wide as the skull it shows, not as narrow as a tiny
     * skeleton, so it can be hit. Players without the mod get it from {@code HitProxy}.
     *
     * @param scaled the box its type and scale give
     */
    public static EntityDimensions skullBox(EntityDimensions scaled) {
        return EntityDimensions.scalable(scaled.height() * 0.8F, scaled.height())
                .withEyeHeight(scaled.eyeHeight());
    }

    private Behaviors() {}

    public static void register() {
        Cooldowns.register();
        Delayed.register();
        MoveSet.register();
        WeakStates.register(
                SlopMobAffixes.id("weak_state"),
                entity -> entity instanceof Mob mob && MoveSet.isExposed(mob));
        BoneSovereignMoves.register();
        AbilityMoves.register();
        Tally.register();
        Steering.register();
        Temporary.register();
        Spells.register();
        Summons.register();
        TemporaryWebs.register();
        StatKeywords.register();
        HitKeywords.register();
        ActionKeywords.register();
        MinibossPrefixKeywords.register();
        MinibossEndingKeywords.register();
        MartialTitleKeywords.register();
        ArcaneTitleKeywords.register();
        RaiderKeywords.register();
        WildKeywords.register();
        UndeadKeywords.register();
        Abilities.register();
        ZombieAbilities.register();
        Bodies.register();
        BoneShards.register();
        Fight.register();

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                load(mob);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            // The game is going through the chunk's entities. Reading a block here loads the chunk
            // again, and moving or removing an entity breaks the list: both stop the server. So
            // this only undoes what is on the mob, and what is in the world goes later in the tick.
            if (entity instanceof Mob mob) {
                MoveSet.unload(mob);
                AbilityMoves.end(mob);
                Bodies.unload(mob);
                LOADED.remove(mob);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOADED.clear());
        ServerTickEvents.END_WORLD_TICK.register(Parts.KEYWORDS.world(Behaviors::tick));
        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                (target, source, baseDamage, damage, blocked) ->
                        afterDamage(target, source, damage, blocked));
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                !(entity instanceof Mob mob)
                        || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                        || !preventsDeath(mob, source));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Mob mob) {
                MoveSet.release(mob);
                AbilityMoves.end(mob);
                Bodies.remove(mob);
                forEach(mob, (behavior, values) -> behavior.onDeath(mob, source, values));
            }
        });
    }

    /** Runs the keywords of a mob that is in the world, if it has a tier. */
    public static void load(Mob mob) {
        if (AffixedMobs.get(mob).tier() != Tier.NONE) {
            LOADED.add(mob);
            BoneShards.disarm(mob);
        }
    }

    static void add(Keyword keyword, Behavior behavior) {
        if (ALL.put(keyword, behavior) != null) {
            throw new IllegalStateException("Two behaviors for " + keyword.id());
        }
    }

    /** Titles whose mob has its own attacks, and a custom model for players with the mod. */
    public static Set<Keyword> titlesWithMoves() {
        return ALL.entrySet().stream()
                .filter(entry -> entry.getValue() instanceof MoveSet)
                .map(Map.Entry::getKey)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static boolean hasOwnMoves(Mob mob) {
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            if (ALL.get(keyword) instanceof MoveSet) {
                return true;
            }
        }
        return false;
    }

    /** The names of the moves of a title, without the enrage. Empty if it has none. */
    public static List<String> moveNames(Keyword title) {
        return ALL.get(title) instanceof MoveSet set ? set.moveNames() : List.of();
    }

    /** Makes a mob use a move or ability now, at its target if it has one. False if it can't. */
    public static boolean startMove(Mob mob, String move) {
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            if (ALL.get(keyword) instanceof MoveSet set
                    && set.force(move, mob, new Values(keyword, set.growth(mob)))) {
                return true;
            }
        }
        return AbilityMoves.force(mob, move);
    }

    /** A water bottle broke here, within the reach the game gives it. */
    public static void waterSplash(Entity bottle) {
        for (Mob mob :
                bottle.level()
                        .getEntitiesOfClass(Mob.class, bottle.getBoundingBox().inflate(4, 2, 4))) {
            if (mob.distanceToSqr(bottle) < 16) {
                CataclysmMoves.splashed(mob);
            }
        }
    }

    /** It is in the middle of one of its own moves or abilities, and must stand still. */
    public static boolean isAttacking(Mob mob) {
        return MoveSet.isAttacking(mob) || AbilityMoves.isAttacking(mob);
    }

    /** It is in the weak state of its title. */
    public static boolean isExposed(Mob mob) {
        return MoveSet.isExposed(mob);
    }

    /** Whether it is a boss with a weak state, which a stagger bar can bring on. */
    public static boolean hasWeakState(Mob mob) {
        if (!AffixedMobs.get(mob).tier().isMiniboss()) {
            return false;
        }
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            if (ALL.get(keyword) instanceof MoveSet set && set.hasState(mob)) {
                return true;
            }
        }
        return false;
    }

    /** Its stagger bar is full: see {@link MoveSet#staggered}. */
    public static void staggered(Mob mob) {
        MoveSet.staggered(mob);
    }

    /** The enderman boss in its weak state, which can't teleport and can be shot. */
    public static boolean isSightless(Entity entity) {
        return entity instanceof Mob mob && VoidHeraldMoves.isSightless(mob);
    }

    /** A hold that already owns this creature, independent of its own attacks. */
    public static boolean isHeld(Mob mob) {
        return Steering.isHeld(mob) || MoveSet.isHeld(mob) || AbilityMoves.isHeld(mob);
    }

    /** It must stand still, for a move, an ability or a weak state. */
    public static boolean isImmobile(Mob mob) {
        return MoveSet.isAttacking(mob) || MoveSet.isHeld(mob) || AbilityMoves.isBusy(mob);
    }

    public static boolean isImplemented(Keyword keyword) {
        return ALL.containsKey(keyword) || Abilities.get(keyword) != null;
    }

    /** For one that has just appeared: a boss that takes its time arriving starts to. */
    public static void arrive(Mob mob) {
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            if (ALL.get(keyword) instanceof MoveSet set) {
                set.arrive(mob);
            }
        }
    }

    /** The scale a title's moves are made for, or 1 if it has none. */
    public static double designSize(Keyword title) {
        return ALL.get(title) instanceof MoveSet set ? set.designSize() : 1;
    }

    /** How much larger it is than the size its title's moves are meant for. 1 without any. */
    static double growth(Mob mob) {
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            if (ALL.get(keyword) instanceof MoveSet set) {
                return set.growth(mob);
            }
        }
        return 1;
    }

    public static void forEach(Mob mob, BiConsumer<Behavior, Values> action) {
        double growth = growth(mob);
        for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
            Behavior behavior = ALL.get(keyword);
            // In its grave nothing else of it acts: no storms, auras or calls for help.
            if (behavior != null
                    && (behavior instanceof ZombieAbilities.ShallowGrave
                            || !ZombieAbilities.ShallowGrave.isBuried(mob))) {
                action.accept(behavior, new Values(keyword, growth));
            }
        }
    }

    /**
     * Deals damage that a keyword causes, such as a death blast. It doesn't count as a hit, so it
     * can't set off the mob's other keywords.
     */
    public static void withoutHits(Runnable damage) {
        keywordDamageDepth++;
        try {
            damage.run();
        } finally {
            keywordDamageDepth--;
        }
    }

    private static void tick(ServerLevel level) {
        for (Mob mob : new ArrayList<>(LOADED)) {
            if (mob.level() == level
                    && mob.isAlive()
                    && !mob.isRemoved()
                    && level.isPositionEntityTicking(mob.blockPosition())) {
                // A skull is small on purpose.
                if (mob.tickCount % SIZE_CHECK_TICKS == 1 && !isSkull(mob)) {
                    Parts.SIZES.enter();
                    try {
                        Sizes.grow(mob);
                    } finally {
                        Parts.SIZES.exit();
                    }
                }
                if (AffixedMobs.get(mob).tier().isMiniboss()) {
                    Parts.BOSS_FIGHT.enter();
                    try {
                        Fight.tick(mob);
                    } finally {
                        Parts.BOSS_FIGHT.exit();
                    }
                }
                forEach(
                        mob,
                        (behavior, values) -> {
                            Perf.Part part =
                                    behavior instanceof MoveSet
                                            ? Parts.TITLE_MOVES
                                            : Parts.KEYWORDS;
                            part.enter();
                            try {
                                behavior.tick(mob, values);
                            } finally {
                                part.exit();
                            }
                        });
                // Given one anyway, such as by a command.
                BoneShards.takeBows(mob);
                Parts.ABILITIES.enter();
                try {
                    AbilityMoves.tick(mob);
                } finally {
                    Parts.ABILITIES.exit();
                }
                Parts.BODIES.enter();
                try {
                    Bodies.tick(mob);
                } finally {
                    Parts.BODIES.exit();
                }
                Parts.HITBOXES.enter();
                try {
                    HitProxy.sync(mob);
                } finally {
                    Parts.HITBOXES.exit();
                }
                Parts.SIZES.enter();
                try {
                    Giants.trample(level, mob);
                } finally {
                    Parts.SIZES.exit();
                }
                Parts.PARTICLES.enter();
                try {
                    TierParticles.show(level, mob);
                } finally {
                    Parts.PARTICLES.exit();
                }
            }
        }
    }

    /** A splash potion that a mob threw reached someone. */
    public static void splashed(Mob thrower, LivingEntity victim) {
        if (Effects.canAffect(victim)) {
            forEach(thrower, (behavior, values) -> behavior.onSplash(thrower, victim, values));
        }
    }

    public static double outgoingDamageMultiplier(
            Mob mob, LivingEntity victim, DamageSource source) {
        Parts.DAMAGE.enter();
        try {
            return outgoingDamageMultiplierUnmeasured(mob, victim, source);
        } finally {
            Parts.DAMAGE.exit();
        }
    }

    private static double outgoingDamageMultiplierUnmeasured(
            Mob mob, LivingEntity victim, DamageSource source) {
        if (mob == victim
                || mob.level().isClientSide
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return 1;
        }
        double[] result = {1};
        forEach(
                mob,
                (b, values) ->
                        result[0] *= b.outgoingDamageMultiplier(mob, victim, source, values));
        return result[0];
    }

    private static void afterDamage(
            LivingEntity target, DamageSource source, float damage, boolean blocked) {
        Parts.DAMAGE.enter();
        try {
            afterDamageUnmeasured(target, source, damage, blocked);
        } finally {
            Parts.DAMAGE.exit();
        }
    }

    private static void afterDamageUnmeasured(
            LivingEntity target, DamageSource source, float damage, boolean blocked) {
        if (!blocked && target instanceof Mob mob) {
            MoveSet.hurtWhileExposed(mob, source);
            forEach(mob, (behavior, values) -> behavior.onHurt(mob, source, damage, values));
        }
        if (source.getEntity() instanceof Mob mob && mob != target && isHit(mob, source)) {
            Hit hit = new Hit(mob, target, source, blocked);
            forEach(mob, (behavior, values) -> behavior.onHit(hit, values));
        }
    }

    private static boolean preventsDeath(Mob mob, DamageSource source) {
        boolean[] result = {false};
        forEach(mob, (b, values) -> result[0] = result[0] || b.preventDeath(mob, source, values));
        return result[0];
    }

    private static boolean isHit(Mob mob, DamageSource source) {
        if (keywordDamageDepth > 0 || source.is(DamageTypes.THORNS)) {
            return false;
        }
        // A blast is only an attack when it is how the mob fights.
        return !source.is(DamageTypeTags.IS_EXPLOSION)
                || mob instanceof Creeper && source.getDirectEntity() == mob;
    }

    /** Whom a mob fights when something tells it to fight this one. */
    public static @Nullable LivingEntity allowedTarget(Mob mob, @Nullable LivingEntity wanted) {
        return BoneSovereignMoves.guardTarget(mob, wanted);
    }

    public static double otherDamageMultiplier(Mob mob) {
        double[] result = {1};
        forEach(mob, (b, values) -> result[0] *= b.otherDamageMultiplier(mob, values));
        return result[0];
    }

    public static double incomingDamageMultiplier(Mob mob, DamageSource source) {
        Parts.DAMAGE.enter();
        try {
            return incomingDamageMultiplierUnmeasured(mob, source);
        } finally {
            Parts.DAMAGE.exit();
        }
    }

    private static double incomingDamageMultiplierUnmeasured(Mob mob, DamageSource source) {
        if (mob.level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return 1;
        }
        double[] result = {1};
        forEach(mob, (b, values) -> result[0] *= b.incomingDamageMultiplier(mob, source, values));
        return result[0];
    }

    public static double xpMultiplier(Mob mob) {
        double[] result = {1};
        forEach(mob, (b, values) -> result[0] *= b.xpMultiplier(mob, values));
        return result[0];
    }

    public static int extraLootRolls(Mob mob) {
        int[] result = {0};
        forEach(mob, (b, values) -> result[0] += b.extraLootRolls(mob, values));
        return result[0];
    }

    /** Affixed mobs that are loaded, for limits such as how many a mob may call. */
    public static List<Mob> loaded(ServerLevel level) {
        return LOADED.stream().filter(mob -> mob.level() == level && mob.isAlive()).toList();
    }
}
