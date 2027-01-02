package io.github.virtuouz.slop.mobaffixes;

import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.command.AffixCommand;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.DeathTicks;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopMobAffixes implements ModInitializer {
    public static final String MOD_ID = "slop_mob_affixes";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<AffixConfig> CONFIG =
            ConfigFile.register(
                    MOD_ID, AffixConfig.CODEC, AffixConfig.DEFAULT, AffixConfig.UPGRADE);

    @Override
    public void onInitialize() {
        BossBlows.fighters(
                (mob, player) -> Aggro.fight(mob).stream().anyMatch(one -> one.player() == player));
        AffixedMobs.register();
        EventActions.offerLeader(
                id("netherite"),
                mob -> {
                    var settings = CONFIG.get();
                    if (!settings.enabled() || !AffixedMobs.isEligible(mob)) return false;
                    // Repeatable on recall, without extra spawns, breakthrough or a second reward.
                    var powers =
                            List.of(Keywords.TITANIC, Keywords.SHIELDBREAKER).stream()
                                    .filter(k ->
                                            settings.keyword(k).enabled()
                                                    && k.worksOn(AffixedMobs.typeOf(mob)))
                                    .toList();
                    AffixedMobs.assign(mob, Tier.NETHERITE, powers, true);
                    return true;
                });
        Behaviors.register();
        Aggro.register(); // after the moves, which may claim a target
        Minibosses.register();
        BossPoses.register(Behaviors.titlesWithMoves());
        MobLooks.register();
        DeathTicks.register();
        SpawnEggs.register();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> AffixCommand.register(dispatcher, access));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
