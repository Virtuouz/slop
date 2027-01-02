package io.github.virtuouz.slop.bosses;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.AttackEffects;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.attack.MoveAttack;
import io.github.virtuouz.slop.bosses.aveline.AvelineParticles;
import io.github.virtuouz.slop.bosses.beam.GreatBeams;
import io.github.virtuouz.slop.bosses.beast.BeastAttacks;
import io.github.virtuouz.slop.bosses.bolt.Bolts;
import io.github.virtuouz.slop.bosses.bula.BulaAttacks;
import io.github.virtuouz.slop.bosses.bula.BulaWanders;
import io.github.virtuouz.slop.bosses.called.CalledMobs;
import io.github.virtuouz.slop.bosses.calling.Callings;
import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival;
import io.github.virtuouz.slop.bosses.celophane.CelophaneAttacks;
import io.github.virtuouz.slop.bosses.command.BossCommand;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.egg.BossEggs;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import io.github.virtuouz.slop.bosses.fight.BossMemory;
import io.github.virtuouz.slop.bosses.fight.HoldGround;
import io.github.virtuouz.slop.bosses.fight.Loot;
import io.github.virtuouz.slop.bosses.follower.FollowerKinds;
import io.github.virtuouz.slop.bosses.giant.GiantBehavior;
import io.github.virtuouz.slop.bosses.hole.BlackHoles;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.bosses.lives.LivesFiles;
import io.github.virtuouz.slop.bosses.lives.NextLifeStep;
import io.github.virtuouz.slop.bosses.morwenna.MorwennaAttacks;
import io.github.virtuouz.slop.bosses.morwenna.Spells;
import io.github.virtuouz.slop.bosses.net.JoinCheck;
import io.github.virtuouz.slop.bosses.net.ShakeMessage;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.scene.SceneCommand;
import io.github.virtuouz.slop.bosses.scene.step.BossSteps;
import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import io.github.virtuouz.slop.bosses.sky.SkyBreaks;
import io.github.virtuouz.slop.bosses.wound.Wounds;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopBosses implements ModInitializer {
    public static final String MOD_ID = "slop_bosses";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        BossBlows.fighters((mob, player) ->
                mob instanceof Boss boss && boss.fight().fighters().contains(player.getUUID()));
        BossConfig.register();
        Bosses.register();
        AvelineParticles.register();
        BossTrims.register();
        BossEggs.register();
        FollowerKinds.register();
        CalledMobs.register();
        MoveAttack.register();
        Pillars.register();
        Spells.register();
        MorwennaAttacks.register();
        BeastAttacks.register();
        BulaAttacks.register();
        BulaWanders.register();
        AttackEffects.register();
        JoinCheck.register();
        ShakeMessage.register();
        ForceFields.register();
        Possessions.register();
        ArenaReset.register();
        IslandBreaks.register();
        BossSteps.register();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> SceneCommand.register(dispatcher));
        LivesFiles.register();
        NextLifeStep.register();
        BetweenLives.register();
        GreatBeams.register();
        BossMemory.register();
        Loot.register();
        FightFiles.register();
        HoldGround.register();
        BlackHoles.register();
        Bolts.register();
        Wounds.register();
        CelophaneAttacks.register();
        SkyBreaks.register();
        Callings.register();
        CelophaneArrival.register();
        GiantBehavior.registerAll();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> BossCommand.register(dispatcher));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> LargeEntities.add(entity));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            LargeEntities.remove(entity);
            if (entity instanceof Boss boss) {
                boss.unloaded();
            }
        });
        // What a fighting mod needs, through the core. Without one, nothing asks.
        EnemyHitboxes.register(entity ->
                entity instanceof BossPart
                        // A fist that is stuck: a wide swing takes it along as it does her hands.
                        || entity instanceof AttackEffect effect && effect.isKind(Wounds.KIND));
        EnemyHitboxes.registerOwner(entity -> entity instanceof BossPart part ? part.boss() : null);
        EnemyHitboxes.preventLockWhen(entity ->
                switch (entity) {
                    case BossPart part -> unavailable(part.boss());
                    case AttackEffect effect when effect.isKind(Wounds.KIND) ->
                            unavailable(effect.boss());
                    case Boss boss -> unavailable(boss);
                    default -> false;
                });
        WeakStates.register(id("boss"), entity -> entity instanceof Boss boss && boss.isWeak());
        Stagger.register(id("boss"), mob -> mob instanceof Boss boss ? boss.staggerTarget() : null);
    }

    private static boolean unavailable(@org.jetbrains.annotations.Nullable Boss boss) {
        return boss == null
                || !boss.isAlive()
                || boss.isInvulnerable()
                || boss.isArriving()
                || boss.isGone()
                || boss.isChanging()
                || boss.animation().startsWith("change_");
    }
}
