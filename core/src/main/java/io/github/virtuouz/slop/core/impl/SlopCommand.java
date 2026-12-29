package io.github.virtuouz.slop.core.impl;

import com.mojang.brigadier.CommandDispatcher;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.ConfigReload;
import io.github.virtuouz.slop.core.impl.fx.FxCommand;
import io.github.virtuouz.slop.core.impl.perf.PerfCommand;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /slop reload} reads every Slop config file again; {@code /slop perf} measures; {@link
 * FactCommand} has the rest.
 */
public final class SlopCommand {
    private SlopCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("slop")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                Commands.literal("reload")
                                        .executes(context -> reload(context.getSource())))
                        .then(FactCommand.create())
                        .then(GateCommand.create())
                        .then(PerfCommand.command())
                        .then(FxCommand.create()));
    }

    private static int reload(CommandSourceStack source) {
        List<String> failed = new ArrayList<>();
        int loaded = 0;
        for (ConfigFile<?> file : ConfigFile.all()) {
            if (file.load()) {
                loaded++;
            } else {
                failed.add(file.modId());
            }
        }
        int count = loaded;
        // The fallback text is what players without the mod see.
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_core.reload", "Reloaded %s Slop configs", count),
                true);
        if (!failed.isEmpty()) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_core.reload.failed",
                            "Could not read: %s. See the server log.",
                            String.join(", ", failed)));
        }
        ConfigReload.EVENT.invoker().reloaded(source);
        return loaded;
    }
}
