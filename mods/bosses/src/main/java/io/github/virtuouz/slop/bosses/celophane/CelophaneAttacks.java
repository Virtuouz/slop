package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackKind;
import io.github.virtuouz.slop.bosses.attack.AttackKinds;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import net.minecraft.resources.ResourceLocation;

/**
 * All that Celophane can do. Which comes when, and every number, is in {@code
 * data/slop_bosses/boss_fight/celophane.json}. None has a limit: Doom goes on until her hands are
 * down, and the settings can make the others as long as they like.
 */
public final class CelophaneAttacks {
    static final String DOOM = "doom";
    static final String FACE_BEAM = "face_beam";
    static final String LIGHTNING = "lightning";

    private CelophaneAttacks() {}

    public static void register() {
        ResourceLocation fight = SlopBosses.id("celophane");
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/" + DOOM),
                                DoomAttack.Numbers.CODEC,
                                DoomAttack::new)
                        .reserves(AttackKind.BODY, LightningAttack.HANDS)
                        .survives(Ending.WEAK, Ending.PHASE, Ending.VANISHED)
                        .steadfast()
                        .resumes()
                        .withoutTarget()
                        .limit(0)
                        // Without phases there is no last one.
                        .when((boss, numbers) -> !boss.phaseHealth().isEmpty())
                        .hurtsWith(DoomDeath.TYPE.location()));
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/" + FACE_BEAM),
                                FaceBeamAttack.Numbers.CODEC,
                                FaceBeamAttack::new)
                        .survives(Ending.WEAK, Ending.PHASE, Ending.VANISHED)
                        .withoutTarget()
                        .limit(0));
        AttackKinds.register(
                new AttackKind<>(
                                fight.withSuffix("/" + LIGHTNING),
                                LightningAttack.Numbers.CODEC,
                                LightningAttack::new)
                        .reserves(AttackKind.BODY, LightningAttack.HANDS)
                        .survives(Ending.PHASE)
                        .followsItself()
                        .leadsIn(LightningAttack.RAISE)
                        .withoutTarget()
                        .limit(0)
                        .when((boss, numbers) -> !CelophaneFight.fighters(boss).isEmpty())
                        .hurtsWith(SlopBosses.id("lightning")));
        FightFiles.carryOver(
                fight,
                "config/" + SlopBosses.MOD_ID + ".json",
                () -> OldSettings.changed(BossConfig.get().doom(), BossConfig.get().lightning()));
        DoomDeath.register();
        CelophaneCommand.register();
    }
}
