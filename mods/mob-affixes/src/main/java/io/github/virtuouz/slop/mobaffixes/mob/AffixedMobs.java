package io.github.virtuouz.slop.mobaffixes.mob;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.api.biome.BiomeLife;
import io.github.virtuouz.slop.core.api.combat.Called;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.mobaffixes.Parts;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Breakthrough;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Progress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** Gives mobs their tier and keywords, and reads them back. */
public final class AffixedMobs {
    private static final AttachmentType<MobAffixes> AFFIXES =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("affixes"), MobAffixes.CODEC);

    /** The tier a miniboss rolled, until it has appeared. */
    private static final AttachmentType<Tier> PENDING =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("pending_tier"), Tier.CODEC);

    /** Kept with the mob, as it may be saved before anybody kills it. */
    private static final AttachmentType<Boolean> EARNS =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("always_earns"), Codec.BOOL);

    private static final AttachmentType<Boolean> SUBSTITUTE =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("substitute"), Codec.BOOL);

    public static boolean substitute(Mob mob) {
        return mob.hasAttached(SUBSTITUTE);
    }

    private static final Set<Mob> WAITING = new LinkedHashSet<>();

    private AffixedMobs() {}

    public static void register() {
        Fortune.provideDice((factors, random) ->
                new AffixRoller(SlopMobAffixes.CONFIG.get(), random)
                        .rollTier(
                                Tier.NETHER_STAR,
                                1,
                                tier -> factors.applyAsDouble(tier.getSerializedName()))
                        .getSerializedName());
        Mobs.provideCombatTiers(
                mob ->
                        switch (get(mob).tier()) {
                            case LEATHER -> 1;
                            case GOLD -> 2;
                            case IRON -> 3;
                            case DIAMOND -> 4;
                            default -> 0;
                        },
                mob -> get(mob).tier().isMiniboss(),
                Behaviors::isHeld);
        Mobs.provideTiers(
                mob -> mob.hasAttached(PENDING) || get(mob).tier() != Tier.NONE,
                mob -> {
                    MobAffixes affixes = get(mob);
                    return !mob.hasAttached(PENDING)
                            && affixes.tier() != Tier.NONE
                            && !affixes.tier().isMiniboss()
                            && affixes.givenName().isEmpty();
                });
        ServerLivingEntityEvents.MOB_CONVERSION.register(
                (previous, converted, keepEquipment) -> convert(previous, converted));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && mob.hasAttached(PENDING)) {
                WAITING.add(mob);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                WAITING.remove(mob);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
        ServerTickEvents.END_WORLD_TICK.register(Parts.APPEARING.world(AffixedMobs::tick));
    }

    public static MobAffixes get(Mob mob) {
        return mob.getAttachedOrElse(AFFIXES, MobAffixes.NONE);
    }

    /**
     * Hostile, no boss or part of its fight, not owned by a player, and not turned off in the
     * config.
     */
    public static boolean isEligible(Mob mob) {
        return mob instanceof Enemy
                && !mob.getType().is(ConventionalEntityTypeTags.BOSSES)
                && !Called.is(mob)
                && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                && !SlopMobAffixes.CONFIG.get().excludes(typeOf(mob));
    }

    /** Whether it came in a way that the farm limit leaves alone, such as with a place. */
    public static boolean alwaysEarns(Mob mob) {
        return mob.hasAttached(EARNS);
    }

    /** Called for every mob the first time it enters the world, but not when it is loaded. */
    public static Mob onFirstSpawn(Mob mob) {
        // Now, as how it came is forgotten once it is there.
        Mobs.spawnReason(mob)
                .filter(SlopMobAffixes.CONFIG.get().farmLimit().exemptSpawns()::contains)
                .ifPresent(reason -> mob.setAttached(EARNS, true));
        Parts.APPEARING.enter();
        try {
            Mob result = onFirstSpawnUnmeasured(mob);
            if (result != mob) {
                if (alwaysEarns(mob)) result.setAttached(EARNS, true);
                result.setAttached(SUBSTITUTE, true);
            }
            return result;
        } finally {
            Parts.APPEARING.exit();
        }
    }

    private static Mob onFirstSpawnUnmeasured(Mob mob) {
        // Rebuilding an event roster must not roll new powers or a second miniboss.
        if (EventActions.owned(mob)) return mob;
        AffixConfig config = SlopMobAffixes.CONFIG.get();
        if (mob.hasAttached(AFFIXES) || mob.hasAttached(PENDING) || !isEligible(mob)) {
            return mob;
        }
        if (!config.enabled() || Occupations.of(mob).isPresent()) {
            // Remembered, so turning the mod back on doesn't change mobs that already exist, and
            // a guard that turns into another mob doesn't roll then.
            mob.setAttached(AFFIXES, MobAffixes.NONE);
            return mob;
        }
        // Vexes that an evoker calls.
        boolean summoned = mob instanceof TraceableEntity t && t.getOwner() instanceof Mob;
        return roll(mob, summoned, summoned ? Optional.empty() : Occupations.lineup(mob));
    }

    /** Rolls for a mob that isn't in the world yet, unless it was already given something. */
    public static void rollIfNew(Mob mob, boolean summoned) {
        if (!mob.hasAttached(AFFIXES)
                && !mob.hasAttached(PENDING)
                && isEligible(mob)
                && Occupations.of(mob).isEmpty()) {
            roll(mob, summoned);
        }
    }

    /** Rolls for a mob that isn't in the world yet. Called and split mobs are never minibosses. */
    public static void roll(Mob mob, boolean summoned) {
        roll(mob, summoned, Optional.empty());
    }

    private static Mob roll(Mob mob, boolean summoned, Optional<Occupations.Lineup> lineup) {
        if (lineup.filter(Occupations.Lineup::captain).isPresent()) {
            mob.setAttached(AFFIXES, MobAffixes.NONE);
            return mob;
        }
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), mob.getRandom());
        Tier highest = Tier.NETHER_STAR;
        double factor = 1;
        ToDoubleFunction<Tier> each = tier -> 1;
        if (mob.level() instanceof ServerLevel level) {
            highest = Progress.highestTier(level.getServer());
            if (!summoned) {
                factor = BiomeLife.eliteFactor(level, mob.blockPosition(), typeOf(mob));
                Optional<ToDoubleFunction<String>> fortune = Fortune.tiers(level, mob);
                if (fortune.isPresent()) {
                    each = tier -> fortune.get().applyAsDouble(tier.getSerializedName());
                }
            }
            if (highest.isMiniboss()
                    && (summoned || !Minibosses.canSpawn(level, mob.blockPosition()))) {
                highest = Tier.DIAMOND;
            }
        }
        AffixRoller.Draw draw =
                roller.draw(
                        highest,
                        factor,
                        each,
                        lineup.isPresent(),
                        lineup.map(Occupations.Lineup::placeShare).orElse(0.0),
                        lineup.map(Occupations.Lineup::spread)
                                .orElseGet(DoubleUnaryOperator::identity));
        Tier tier = draw.tier();
        Mob result = mob;
        if (lineup.isPresent()) {
            var plan = lineup.get();
            if (tier != Tier.NONE) {
                result = plan.tiered().get();
                if (result != mob
                        && (!isEligible(result)
                                || !Sizes.fits(mob, Tier.NONE)
                                || !Sizes.fits(result, tier)
                                || !mob.level().noCollision(mob)
                                || !mob.checkSpawnObstruction(mob.level()))) {
                    result = mob;
                    tier = Tier.NONE;
                    plan.equip().run();
                }
            } else if (draw.occupied()) {
                plan.equip().run();
            }
        }
        if (result.level() instanceof ServerLevel && tier.isMiniboss()) {
            pend(result, tier);
        } else {
            assign(result, tier, roller.rollKeywords(tier, typeOf(result), summoned), summoned);
        }
        return result;
    }

    /**
     * Keeps a miniboss's tier for its first tick. Only then are the blocks around it surely loaded,
     * and can it make room for itself.
     */
    public static void pend(Mob mob, Tier tier) {
        mob.setAttached(PENDING, tier);
    }

    /** The minibosses that have yet to appear. */
    public static Set<Mob> waiting() {
        return Collections.unmodifiableSet(WAITING);
    }

    private static void tick(ServerLevel level) {
        for (Mob mob : new ArrayList<>(WAITING)) {
            Tier tier = mob.getAttached(PENDING);
            if (mob.level() == level
                    && mob.isAlive()
                    && level.isPositionEntityTicking(mob.blockPosition())
                    && Sizes.loaded(mob, tier)) {
                appear(level, mob, tier);
            }
        }
    }

    /** Gives a waiting miniboss its tier where there is room, and a Diamond where there is none. */
    private static void appear(ServerLevel level, Mob mob, Tier rolled) {
        mob.removeAttached(PENDING);
        WAITING.remove(mob);
        Tier tier = makeRoom(level, mob, rolled) ? rolled : Tier.DIAMOND;
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), mob.getRandom());
        assign(mob, tier, roller.rollKeywords(tier, typeOf(mob), false), false);
        if (tier.isMiniboss()) {
            breakOut(level, mob);
            Behaviors.arrive(mob);
        }
        Behaviors.load(mob);
        Minibosses.load(level, mob);
        BossPoses.update(mob);
    }

    private static boolean makeRoom(ServerLevel level, Mob mob, Tier tier) {
        if (!Breakthrough.allowed(level)) {
            return Sizes.settle(level, mob, tier);
        }
        Vec3 spot = Breakthrough.spot(level, mob, Sizes.box(mob, tier));
        if (spot != null && !spot.equals(mob.position())) {
            mob.teleportTo(spot.x, spot.y, spot.z);
        }
        return spot != null;
    }

    /** Has a miniboss in the world take its full size at once, through whatever is in the way. */
    public static void breakOut(ServerLevel level, Mob mob) {
        Tier tier = get(mob).tier();
        if (Breakthrough.allowed(level)
                && tier.isMiniboss()
                && !Breakthrough.shielded(level, Sizes.box(mob, tier))) {
            Sizes.force(mob, tier);
            Breakthrough.open(level, mob);
        }
    }

    /**
     * Gives a new mob exactly this tier, as the spawn command and the spawn eggs both do. Without
     * keywords they are rolled.
     */
    public static void give(Mob mob, Tier tier, List<Keyword> keywords) {
        assign(
                mob,
                tier,
                keywords.isEmpty()
                        ? new AffixRoller(SlopMobAffixes.CONFIG.get(), mob.level().getRandom())
                                .rollKeywords(tier, typeOf(mob), false)
                        : keywords,
                false);
    }

    /** Puts a mob from {@link #give} into the world. */
    public static void release(ServerLevel level, Mob mob) {
        rightHanded(mob, get(mob).tier());
        Behaviors.arrive(mob);
        level.addFreshEntityWithPassengers(mob);
        breakOut(level, mob);
    }

    /** Gives a mob that isn't in the world yet exactly these keywords. */
    public static void assign(Mob mob, Tier tier, List<Keyword> keywords, boolean summoned) {
        Optional<Component> givenName = Optional.ofNullable(mob.getCustomName());
        set(mob, new MobAffixes(tier, keywords, givenName, summoned));
        rightHanded(mob, tier);
        TierStats.apply(mob, tier);
        Sizes.apply(mob, tier);
        Behaviors.forEach(mob, (behavior, values) -> behavior.onAssign(mob, values));
        if (tier != Tier.NONE) {
            mob.setHealth(mob.getMaxHealth());
        }
    }

    /**
     * The game makes one mob in twenty left-handed. A miniboss's clips strike with the right hand,
     * and the weapon would hang in the other one.
     */
    private static void rightHanded(Mob mob, Tier tier) {
        if (tier.isMiniboss()) {
            mob.setLeftHanded(false);
        }
    }

    /** Uses a player's name tag as the base name and keeps the keywords around it. */
    public static void rename(Mob mob, Component name) {
        set(mob, get(mob).withGivenName(Optional.of(name)));
    }

    /** A boss saved by an older version still has its old title in its name. */
    public static void refreshTitle(Mob mob) {
        MobAffixes affixes = get(mob);
        if (AffixNames.hasTitle(affixes)) {
            set(mob, affixes);
        }
    }

    /** Pieces of a split slime copy its name, so give them the name without keywords and roll. */
    public static void onSplit(Mob parent, Mob piece) {
        if (parent.hasAttached(AFFIXES)) {
            piece.setCustomName(get(parent).givenName().orElse(null));
            if (isEligible(piece) && SlopMobAffixes.CONFIG.get().enabled()) {
                roll(piece, true);
            } else {
                piece.setAttached(AFFIXES, MobAffixes.NONE);
            }
        }
    }

    /** Keeps the tier and universal keywords, and drops those that belong to the old mob. */
    private static void convert(Mob previous, Mob converted) {
        if (!previous.hasAttached(AFFIXES)) {
            return;
        }
        MobAffixes old = get(previous);
        if (old.tier() != Tier.NONE) {
            // Without the keywords and the form. A mob without a tier keeps its name as it is.
            converted.setCustomName(old.givenName().orElse(null));
        }
        if (!isEligible(converted)) {
            return; // such as a cured zombie villager
        }
        ResourceLocation type = typeOf(converted);
        List<Keyword> kept = new ArrayList<>();
        for (Keyword keyword : old.keywords()) {
            if (!keyword.isSpecific() && keyword.worksOn(type)) {
                kept.add(keyword);
            }
        }
        if (old.tier().isMiniboss()
                && kept.stream().noneMatch(k -> k.kind() == Keyword.Kind.MINIBOSS_ENDING)) {
            // A miniboss always has an ending, so one that lost its title gets a new one.
            new AffixRoller(SlopMobAffixes.CONFIG.get(), converted.getRandom())
                    .rollEnding(type, kept)
                    .ifPresent(kept::add);
        }
        if (old.tier().isMiniboss()) {
            Minibosses.skipAnnouncement(converted);
        }
        assign(converted, old.tier(), kept, old.summoned());
    }

    private static void set(Mob mob, MobAffixes affixes) {
        mob.setAttached(AFFIXES, affixes);
        if (affixes.tier() == Tier.NONE) {
            affixes.givenName().ifPresent(mob::setCustomName);
        } else {
            Component base =
                    AffixNames.baseName(
                            typeOf(mob),
                            mob.getType().getDescription(),
                            affixes,
                            SlopMobAffixes.CONFIG.get().cosmetics().formNames());
            mob.setCustomName(AffixNames.build(base, affixes));
        }
    }

    public static ResourceLocation typeOf(Mob mob) {
        return EntityType.getKey(mob.getType());
    }
}
