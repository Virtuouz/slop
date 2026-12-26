package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorBase;
import io.github.virtuouz.slop.armor.impl.ArmorRegistries;
import io.github.virtuouz.slop.armor.impl.ArmorRoll;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * For operators: {@code /sloparmor wear <shell> <rarity> [lining]} puts a full set on, {@code
 * /sloparmor assemble <cut> <material> <rarity> [lining]} four pieces that belong to no set, and
 * {@code /sloparmor refit lining <lining>} or {@code refit shell <cut>} changes the piece in the
 * main hand and takes the payment from the other. The setting {@code free_pieces} doesn't matter
 * here.
 */
final class ShellCommand {
    private static final String SHELL = "shell";
    private static final String RARITY = "rarity";
    private static final String LINING = "lining";
    private static final String CUT = "cut";
    private static final String MATERIAL = "material";

    private ShellCommand() {}

    static void register() {
        var lining =
                Commands.argument(LINING, ResourceLocationArgument.id())
                        .suggests((context, builder) ->
                                SharedSuggestionProvider.suggestResource(
                                        Refit.linings(context.getSource().registryAccess()),
                                        builder));
        var shell =
                Commands.argument(SHELL, ResourceLocationArgument.id())
                        .suggests((context, builder) ->
                                SharedSuggestionProvider.suggestResource(
                                        Shells.ids(
                                                context.getSource().registryAccess(),
                                                Shells.SHELLS),
                                        builder));
        var rarity =
                Commands.argument(RARITY, ResourceLocationArgument.id())
                        .suggests(ids(ArmorRegistries.RARITIES));
        var wear =
                Commands.literal("wear")
                        .then(
                                shell.then(
                                        rarity.executes(context -> wear(context, Optional.empty()))
                                                .then(
                                                        lining.executes(context ->
                                                                wear(
                                                                        context,
                                                                        Optional.of(
                                                                                id(
                                                                                        context,
                                                                                        LINING)))))));
        var refit =
                Commands.literal("refit")
                        .then(
                                Commands.literal(LINING)
                                        .then(
                                                Commands.argument(
                                                                LINING,
                                                                ResourceLocationArgument.id())
                                                        .suggests(lining.getSuggestionsProvider())
                                                        .executes(ShellCommand::lining)));
        var cut = Commands.argument(CUT, ResourceLocationArgument.id()).suggests(ids(Shells.CUTS));
        var material =
                Commands.argument(MATERIAL, ResourceLocationArgument.id())
                        .suggests(ids(Shells.MATERIALS));
        var assemble =
                Commands.literal("assemble")
                        .then(
                                cut.then(
                                        material.then(
                                                Commands.argument(
                                                                RARITY,
                                                                ResourceLocationArgument.id())
                                                        .suggests(ids(ArmorRegistries.RARITIES))
                                                        .executes(context ->
                                                                assemble(context, Optional.empty()))
                                                        .then(
                                                                Commands.argument(
                                                                                LINING,
                                                                                ResourceLocationArgument
                                                                                        .id())
                                                                        .suggests(
                                                                                ids(Shells.LININGS))
                                                                        .executes(context ->
                                                                                assemble(
                                                                                        context,
                                                                                        Optional.of(
                                                                                                id(
                                                                                                        context,
                                                                                                        LINING))))))));
        refit.then(
                Commands.literal(SHELL)
                        .then(
                                Commands.argument(CUT, ResourceLocationArgument.id())
                                        .suggests(ids(Shells.CUTS))
                                        .executes(ShellCommand::shell)));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                dispatcher.register(
                        Commands.literal("sloparmor")
                                .requires(
                                        source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(wear)
                                .then(assemble)
                                .then(refit)));
    }

    private static <T> SuggestionProvider<CommandSourceStack> ids(
            ResourceKey<Registry<Loaded<T>>> registry) {
        return (context, builder) ->
                SharedSuggestionProvider.suggestResource(
                        Shells.ids(context.getSource().registryAccess(), registry), builder);
    }

    private static ResourceLocation id(CommandContext<CommandSourceStack> context, String name) {
        return ResourceLocationArgument.getId(context, name);
    }

    private static int wear(
            CommandContext<CommandSourceStack> context, Optional<ResourceLocation> lining)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ResourceLocation shell = id(context, SHELL);
        if (Shells.shell(source.registryAccess(), shell).isEmpty()) {
            source.sendFailure(Component.translatable("refit.slop_armor.shell.unknown"));
            return 0;
        }
        if (lining.isPresent() && Shells.lining(source.registryAccess(), lining.get()).isEmpty()) {
            source.sendFailure(Component.translatable("refit.slop_armor.lining.unknown"));
            return 0;
        }
        return putOn(context, piece -> Shells.create(piece, shell, lining, ArmorBase.NETHERITE))
                ? 1
                : 0;
    }

    private static int assemble(
            CommandContext<CommandSourceStack> context, Optional<ResourceLocation> lining)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        var registries = source.registryAccess();
        Fit.Parts parts = new Fit.Parts(id(context, CUT), id(context, MATERIAL));
        Optional<String> unknown =
                Shells.cut(registries, parts.cut()).isEmpty()
                        ? Optional.of("cut")
                        : Shells.material(registries, parts.material()).isEmpty()
                                ? Optional.of("material")
                                : lining.filter(id -> Shells.lining(registries, id).isEmpty())
                                        .map(id -> "lining");
        if (unknown.isPresent()) {
            source.sendFailure(
                    Component.translatable("refit.slop_armor." + unknown.get() + ".unknown"));
            return 0;
        }
        if (!putOn(
                context,
                piece -> Shells.create(registries, piece, parts, lining, ArmorBase.NETHERITE))) {
            return 0;
        }
        source.sendSuccess(
                () ->
                        Component.translatable(
                                "commands.slop_armor.assemble",
                                player.getDisplayName(),
                                Refit.material(parts.material()),
                                Refit.cut(parts.cut())),
                true);
        return 1;
    }

    /** Puts all four on, of the rarity in the command. False if there is no such rarity. */
    private static boolean putOn(
            CommandContext<CommandSourceStack> context, Function<ShellArmor, ItemStack> making)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ResourceLocation rarity = id(context, RARITY);
        if (Loaded.get(source.registryAccess(), ArmorRegistries.RARITIES, rarity).isEmpty()) {
            source.sendFailure(Component.translatable("commands.slop_armor.rarity"));
            return false;
        }
        for (ShellArmor piece : Shells.PIECES) {
            ItemStack stack = making.apply(piece);
            ArmorBase base = ArmorBase.of(Armor.materialLevel(stack), 1);
            new ArmorRoll(
                            Optional.empty(),
                            Optional.of(rarity),
                            List.of(),
                            List.of(),
                            Optional.of(base))
                    .write(stack);
            player.setItemSlot(piece.getEquipmentSlot(), stack);
        }
        return true;
    }

    private static int shell(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        return pay(
                context,
                Refit.shell(
                        player.registryAccess(),
                        player.getMainHandItem(),
                        player.getOffhandItem(),
                        id(context, CUT)));
    }

    private static int lining(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        return pay(
                context,
                Refit.lining(
                        player.registryAccess(),
                        player.getMainHandItem(),
                        player.getOffhandItem(),
                        id(context, LINING)));
    }

    private static int pay(CommandContext<CommandSourceStack> context, Refit.Result result)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        switch (result) {
            case Refit.Refused refused -> {
                context.getSource().sendFailure(refused.why());
                return 0;
            }
            case Refit.Change change -> {
                player.getOffhandItem().shrink(change.cost());
                player.setItemSlot(EquipmentSlot.MAINHAND, change.item());
                context.getSource().sendSuccess(change::says, true);
                return 1;
            }
        }
    }
}
