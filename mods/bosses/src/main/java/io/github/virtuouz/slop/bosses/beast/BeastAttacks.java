package io.github.virtuouz.slop.bosses.beast;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackKind;
import io.github.virtuouz.slop.bosses.attack.AttackKinds;
import io.github.virtuouz.slop.bosses.attack.BossNumbers;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.resources.ResourceLocation;

/**
 * All that the beast can do. Which comes when, and every number, is in {@code
 * data/slop_bosses/boss_fight/morwenna_beast.json}.
 */
public final class BeastAttacks {
    /** At her feet: the edge of what a swipe will reach, and then the slash. */
    public static final ResourceLocation SLASH = SlopBosses.id("beast/slash");

    /** The pool she is in; its stages are in {@link PoolStage}. */
    public static final ResourceLocation POOL = SlopBosses.id("beast/pool");

    /** The upright portal, and the lane before it. */
    public static final ResourceLocation PORTAL = SlopBosses.id("beast/portal");

    /** The ring around her that is safe, and all orbs of a volley. */
    public static final ResourceLocation VOLLEY = SlopBosses.id("beast/volley");

    static final ResourceLocation SCYTHE = SlopBosses.id("eclipse_scythe");
    static final ResourceLocation RISING = SlopBosses.id("eclipse_rising");
    static final ResourceLocation DASH = SlopBosses.id("eclipse_dash");
    static final ResourceLocation ORB = SlopBosses.id("eclipse_orb");

    private BeastAttacks() {}

    public static void register() {
        ResourceLocation fight = SlopBosses.id("morwenna_beast");
        BossNumbers.register(fight, BeastNumbers.CODEC);
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/swipes"),
                                SwipesAttack.Numbers.CODEC,
                                SwipesAttack::new)
                        .checked(SwipesAttack.Numbers::problem)
                        .hurtsWith(SCYTHE));
        AttackKinds.register(pool(fight.withSuffix("/pool")));
        // The same out of need, when there is no other way to her prey.
        AttackKinds.register(
                pool(fight.withSuffix("/reach")).when((boss, numbers) -> of(boss).isStuck(boss)));
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/volley"),
                                VolleyAttack.Numbers.CODEC,
                                VolleyAttack::new)
                        .survives(Ending.VANISHED, Ending.WEAK)
                        .resumes()
                        .hurtsWith(ORB));
    }

    private static AttackKind<PoolAttack.Numbers> pool(ResourceLocation id) {
        return new AttackKind<>(id, PoolAttack.Numbers.CODEC, PoolAttack::new)
                .survives(Ending.VANISHED)
                .resumes()
                .checked(PoolAttack.Numbers::problem)
                .hurtsWith(SCYTHE, RISING, DASH);
    }

    static BeastBehavior of(Boss boss) {
        return (BeastBehavior) boss.behavior();
    }
}
