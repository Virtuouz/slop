package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Progress;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.monster.Enemy;

/** Gives mobs their tier and keywords, and reads them back. */
public final class AffixedMobs {
    private static final AttachmentType<MobAffixes> AFFIXES =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("affixes"), MobAffixes.CODEC);

    private AffixedMobs() {}

    public static void register() {
        ServerLivingEntityEvents.MOB_CONVERSION.register(
                (previous, converted, keepEquipment) -> convert(previous, converted));
    }

    public static MobAffixes get(Mob mob) {
        return mob.getAttachedOrElse(AFFIXES, MobAffixes.NONE);
    }

    /** Hostile, not a boss, not owned by a player, and not turned off in the config. */
    public static boolean isEligible(Mob mob) {
        return mob instanceof Enemy
                && !mob.getType().is(ConventionalEntityTypeTags.BOSSES)
                && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                && !SlopMobAffixes.CONFIG.get().excludes(typeOf(mob));
    }

    /** Called for every mob the first time it enters the world, but not when it is loaded. */
    public static void onFirstSpawn(Mob mob) {
        AffixConfig config = SlopMobAffixes.CONFIG.get();
        if (mob.hasAttached(AFFIXES) || !isEligible(mob)) {
            return;
        }
        if (!config.enabled()) {
            // Remembered, so turning the mod back on doesn't change mobs that already exist.
            mob.setAttached(AFFIXES, MobAffixes.NONE);
            return;
        }
        // Vexes that an evoker calls.
        boolean summoned = mob instanceof TraceableEntity t && t.getOwner() instanceof Mob;
        roll(mob, summoned);
    }

    /** Rolls for a mob that isn't in the world yet, unless it was already given something. */
    public static void rollIfNew(Mob mob, boolean summoned) {
        if (!mob.hasAttached(AFFIXES) && isEligible(mob)) {
            roll(mob, summoned);
        }
    }

    /** Rolls for a mob that isn't in the world yet. Called and split mobs are never minibosses. */
    public static void roll(Mob mob, boolean summoned) {
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), mob.getRandom());
        Tier highest = Tier.NETHER_STAR;
        if (mob.level() instanceof ServerLevel level) {
            highest = Progress.highestTier(level.getServer());
            if (highest.isMiniboss()
                    && (summoned || !Minibosses.canSpawn(level, mob.blockPosition()))) {
                highest = Tier.DIAMOND;
            }
        }
        Tier tier = roller.rollTier(highest);
        if (mob.level() instanceof ServerLevel) {
            tier = withRoom(mob, tier);
        }
        assign(mob, tier, roller.rollKeywords(tier, typeOf(mob), summoned), summoned);
    }

    /** A miniboss that wouldn't fit where it is becomes a Diamond. */
    public static Tier withRoom(Mob mob, Tier tier) {
        return tier.isMiniboss() && !Sizes.hasRoom(mob, tier) ? Tier.DIAMOND : tier;
    }

    /** Gives a mob that isn't in the world yet exactly these keywords. */
    public static void assign(Mob mob, Tier tier, List<Keyword> keywords, boolean summoned) {
        Optional<Component> givenName = Optional.ofNullable(mob.getCustomName());
        set(mob, new MobAffixes(tier, keywords, givenName, summoned));
        TierStats.apply(mob, tier);
        Sizes.apply(mob, tier);
        Behaviors.forEach(mob, (behavior, values) -> behavior.onAssign(mob, values));
        if (tier != Tier.NONE) {
            mob.setHealth(mob.getMaxHealth());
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
