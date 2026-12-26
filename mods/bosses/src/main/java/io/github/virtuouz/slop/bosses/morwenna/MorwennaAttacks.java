package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackKind;
import io.github.virtuouz.slop.bosses.attack.AttackKinds;
import io.github.virtuouz.slop.bosses.attack.BossNumbers;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.resources.ResourceLocation;

/**
 * All that Morwenna can do herself. Which comes when, and every number, is in {@code
 * data/slop_bosses/boss_fight/morwenna.json}. None of it is stopped by a new phase, and none has a
 * limit, as the settings can make each as long as they like.
 */
public final class MorwennaAttacks {
    static final ResourceLocation BLACK_FLAME = SlopBosses.id("black_flame");

    /** What draws her rings. */
    public static final ResourceLocation FIRE_RINGS = SlopBosses.id("black_rings");

    static final ResourceLocation DROWNED_HANDS = SlopBosses.id("drowned_hands");

    private MorwennaAttacks() {}

    public static void register() {
        ResourceLocation fight = SlopBosses.id("morwenna");
        BossNumbers.register(fight, MorwennaNumbers.CODEC);
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/dance"),
                                DanceAttack.Numbers.CODEC,
                                DanceAttack::new)
                        .survives(Ending.PHASE, Ending.VANISHED)
                        .limit(0)
                        .checked(numbers -> numbers.rings().problem())
                        .hurtsWith(BLACK_FLAME));
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/teleport"),
                                TeleportAttack.Numbers.CODEC,
                                TeleportAttack::new)
                        .survives(Ending.WEAK, Ending.PHASE, Ending.VANISHED)
                        .overlaps()
                        .resumes()
                        .limit(0)
                        .when((boss, numbers) -> of(boss).wantsToLeave(boss))
                        .hurtsWith(DROWNED_HANDS));
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/answer"),
                                AnswerAttack.Numbers.CODEC,
                                AnswerAttack::new)
                        .survives(Ending.PHASE, Ending.VANISHED)
                        .limit(0)
                        .checked(numbers -> numbers.rings().problem())
                        .when((boss, numbers) -> of(boss).wantsToLeave(boss))
                        .hurtsWith(BLACK_FLAME));
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/revive"),
                                ReviveAttack.Numbers.CODEC,
                                ReviveAttack::new)
                        .survives(Ending.WEAK, Ending.PHASE)
                        .resumes()
                        .limit(0)
                        .when((boss, numbers) -> of(boss).wantsToRaise(boss)));
        FightFiles.carryOver(
                fight,
                "config/" + SlopBosses.MOD_ID + ".json",
                () -> OldSettings.changed(BossConfig.get().morwenna()));
    }

    static MorwennaBehavior of(Boss boss) {
        return (MorwennaBehavior) boss.behavior();
    }
}
