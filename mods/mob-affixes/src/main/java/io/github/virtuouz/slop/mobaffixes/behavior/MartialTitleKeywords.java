package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;

/** Titles for zombies, skeletons, creepers and spiders. */
final class MartialTitleKeywords {
    private MartialTitleKeywords() {}

    static void register() {
        Behaviors.add(Keywords.GRAVELORD, new GravelordMoves());
        Behaviors.add(Keywords.BONE_SOVEREIGN, new BoneSovereignMoves());
        Behaviors.add(Keywords.WALKING_CATACLYSM, new CataclysmMoves());
        Behaviors.add(Keywords.SILK_TYRANT, new SilkTyrantMoves());
    }
}
