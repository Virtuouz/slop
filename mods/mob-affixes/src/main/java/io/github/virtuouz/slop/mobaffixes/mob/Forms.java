package io.github.virtuouz.slop.mobaffixes.mob;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * What the mobs with a boss variant are called on each step of the ladder. Only what players read
 * depends on the tier. IDs, saves and commands stay the same.
 */
final class Forms {
    /** Leather to Diamond, in that order. */
    private static final Map<ResourceLocation, List<String>> FORMS =
            Map.of(
                    mob("creeper"),
                            List.of(
                                    "Charred Creeper",
                                    "Hollow Creeper",
                                    "Cinder Husk",
                                    "Furnace Abomination"),
                    mob("zombie"),
                            List.of(
                                    "Barrow Zombie",
                                    "Gravebound Zombie",
                                    "Rustbound Corpse",
                                    "Corpse Goliath"),
                    mob("skeleton"),
                            List.of(
                                    "Skeleton Apprentice",
                                    "Fevered Scholar",
                                    "Runebound Adept",
                                    "Fleshless Magus"),
                    mob("spider"),
                            List.of(
                                    "Pallid Spider",
                                    "Masked Spider",
                                    "Silk Stalker",
                                    "Brood Horror"),
                    mob("enderman"),
                            List.of(
                                    "Shrouded Enderman",
                                    "Watching Enderman",
                                    "Riftwalker",
                                    "Faceless Omen"),
                    mob("witch"),
                            List.of(
                                    "Horned Witch",
                                    "Withered Witch",
                                    "Charm Hag",
                                    "Rotwood Horror"),
                    mob("evoker"),
                            List.of(
                                    "Chained Evoker",
                                    "Bloodmarked Evoker",
                                    "Silent Zealot",
                                    "Flesh Hierophant"));

    /** A boss title is the keyword's own text, except at Nether Star. */
    private static final Map<Keyword, String> NETHER_STAR_TITLES =
            Map.of(
                    Keywords.WALKING_CATACLYSM, "the World-Ender",
                    Keywords.GRAVELORD, "the Grave of Nations",
                    Keywords.BONE_SOVEREIGN, "the Ossuary Leviathan",
                    Keywords.SILK_TYRANT, "the Thousandfold Maw",
                    Keywords.VOID_HERALD, "the Star-Eater",
                    Keywords.HEXMOTHER, "the Mother of Plagues",
                    Keywords.ARCHSUMMONER, "the Sleeping God");

    private Forms() {}

    /** The name of a mob's form, if it has one at this tier. */
    static Optional<Component> name(ResourceLocation mob, Tier tier) {
        List<String> names = FORMS.get(mob);
        if (names == null || tier == Tier.NONE || tier.isMiniboss()) {
            return Optional.empty();
        }
        String key =
                "form."
                        + SlopMobAffixes.MOD_ID
                        + "."
                        + mob.getPath()
                        + "."
                        + tier.getSerializedName();
        return Optional.of(
                Component.translatableWithFallback(
                        key, names.get(tier.ordinal() - Tier.LEATHER.ordinal())));
    }

    static boolean isTitle(Keyword keyword) {
        return NETHER_STAR_TITLES.containsKey(keyword);
    }

    /** A keyword as it is shown on a mob of this tier. */
    static MutableComponent displayName(Keyword keyword, Tier tier) {
        if (tier != Tier.NETHER_STAR || !isTitle(keyword)) {
            return keyword.displayName();
        }
        return Component.translatableWithFallback(
                "keyword." + SlopMobAffixes.MOD_ID + "." + keyword.id() + ".nether_star",
                NETHER_STAR_TITLES.get(keyword));
    }

    private static ResourceLocation mob(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }
}
