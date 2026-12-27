package io.github.virtuouz.slop.mobaffixes;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.command.AffixCommand;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.miniboss.Minibosses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.DeathTicks;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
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
        AffixedMobs.register();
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
