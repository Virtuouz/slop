package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/** Lets tests go through all moves and abilities, and see how far one has got. */
public final class TestMoves {
    private TestMoves() {}

    /** The active abilities of the lesser tiers, by who has them. */
    public static Map<EntityType<? extends Mob>, List<String>> abilities() {
        Map<EntityType<? extends Mob>, List<String>> all = new LinkedHashMap<>();
        all.put(EntityType.CREEPER, active(CreeperAbilities.list()));
        all.put(EntityType.ZOMBIE, active(ZombieAbilities.list()));
        all.put(EntityType.SKELETON, active(SkeletonAbilities.list()));
        all.put(EntityType.SPIDER, active(SpiderAbilities.list()));
        all.put(EntityType.ENDERMAN, active(EndermanAbilities.list()));
        all.put(EntityType.WITCH, active(WitchAbilities.list()));
        all.put(EntityType.EVOKER, active(EvokerAbilities.list()));
        return all;
    }

    private static List<String> active(List<Ability> abilities) {
        return abilities.stream()
                .filter(ability -> ability.move() != null)
                .map(ability -> ability.keyword().id())
                .toList();
    }

    /** Ticks until the move of a boss strikes, less than 0 after that. 0 if it makes none. */
    public static int strikesIn(Mob boss) {
        Attack attack = MoveSet.running(boss);
        return attack == null
                ? 0
                : (int) (attack.start + attack.windUp - boss.level().getGameTime());
    }
}
