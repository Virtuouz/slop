package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;

/** Titles for endermen, witches and evokers. */
final class ArcaneTitleKeywords {
    private ArcaneTitleKeywords() {}

    static void register() {
        Behaviors.add(Keywords.VOID_HERALD, new VoidHeraldMoves());
        Behaviors.add(Keywords.HEXMOTHER, new HexmotherMoves());
        Behaviors.add(Keywords.ARCHSUMMONER, new ArchsummonerMoves());
    }
}
