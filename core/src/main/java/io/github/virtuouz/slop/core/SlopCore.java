package io.github.virtuouz.slop.core;

import io.github.virtuouz.slop.core.api.combat.InCombat;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.impl.DragonMemory;
import io.github.virtuouz.slop.core.impl.FactRules;
import io.github.virtuouz.slop.core.impl.GateRules;
import io.github.virtuouz.slop.core.impl.SlopCommand;
import io.github.virtuouz.slop.core.impl.choice.ChoiceServer;
import io.github.virtuouz.slop.core.impl.combat.JumpUses;
import io.github.virtuouz.slop.core.impl.combat.RollDashes;
import io.github.virtuouz.slop.core.impl.combat.VanillaFights;
import io.github.virtuouz.slop.core.impl.effect.EffectQueue;
import io.github.virtuouz.slop.core.impl.fortune.SpawnReasons;
import io.github.virtuouz.slop.core.impl.fx.FxServer;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.core.impl.jobs.ServerJobs;
import io.github.virtuouz.slop.core.impl.loot.BagKinds;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.github.virtuouz.slop.core.impl.perf.SharedParts;
import io.github.virtuouz.slop.core.impl.trait.Traits;
import io.github.virtuouz.slop.core.impl.unique.UniqueDrops;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopCore implements ModInitializer {
    public static final String MOD_ID = "slop_core";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<CoreConfig> CONFIG =
            ConfigFile.register(MOD_ID, CoreConfig.CODEC, CoreConfig.DEFAULT);

    @Override
    public void onInitialize() {
        Recorder.register();
        EffectQueue.register();
        FxServer.register();
        ServerJobs.register();
        ChoiceServer.register();
        InCombat.register();
        VanillaFights.register();
        JumpUses.register();
        RollDashes.register();
        BenchTabs.register();
        Bags.register();
        UniqueDrops.initialize();
        // For mods that don't use the core.
        FabricLoader.getInstance().getObjectShare().put(MOD_ID + ":perf", new SharedParts());
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> SlopCommand.register(dispatcher));
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new FactRules());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new GateRules());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new BagKinds());
        DragonMemory.register();
        PlacedBlocks.register();
        Scenes.register();
        SpawnReasons.register();
        Traits.register();
        ServerLifecycleEvents.SERVER_STARTED.register(GateRules::warnUnreachable);
    }
}
