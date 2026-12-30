package io.github.virtuouz.slop.occupations.impl;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.skill.Alarm;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;

/** For operators: gives mobs an occupation, to try one out. */
public final class OccupationCommand {
    private OccupationCommand() {}

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext access) {
        dispatcher.register(
                literal("slop_occupation")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                literal("give")
                                        .then(
                                                targets()
                                                        .then(
                                                                occupation()
                                                                        .executes(
                                                                                OccupationCommand
                                                                                        ::give))))
                        .then(
                                literal("alarm")
                                        .then(
                                                targets()
                                                        .then(
                                                                argument(
                                                                                "lever",
                                                                                BlockPosArgument
                                                                                        .blockPos())
                                                                        .executes(
                                                                                OccupationCommand
                                                                                        ::alarm))))
                        .then(literal("take").then(targets().executes(OccupationCommand::take)))
                        .then(literal("show").then(targets().executes(OccupationCommand::show)))
                        .then(
                                literal("spawn")
                                        .then(
                                                argument(
                                                                "mob",
                                                                ResourceArgument.resource(
                                                                        access,
                                                                        Registries.ENTITY_TYPE))
                                                        .suggests(
                                                                SuggestionProviders
                                                                        .SUMMONABLE_ENTITIES)
                                                        .then(
                                                                occupation()
                                                                        .executes(
                                                                                OccupationCommand
                                                                                        ::spawn)))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ?> targets() {
        return argument("mobs", EntityArgument.entities());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> occupation() {
        return argument("occupation", ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(
                                OccupationFiles.all().keySet(), builder));
    }

    private static List<Mob> mobs(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        List<Mob> mobs =
                EntityArgument.getEntities(context, "mobs").stream()
                        .filter(Mob.class::isInstance)
                        .map(Mob.class::cast)
                        .toList();
        if (mobs.isEmpty()) {
            throw failure("Only mobs can have an occupation");
        }
        return mobs;
    }

    private static int give(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, "occupation");
        List<Mob> mobs = mobs(context);
        int given = 0;
        for (Mob mob : mobs) {
            given += Occupied.give(mob, id) ? 1 : 0;
        }
        if (given == 0) {
            throw failure(refusal(mobs.getFirst(), id));
        }
        return tell(context, given + " of " + mobs.size() + " mobs: " + id, given);
    }

    /** Why this mob can't have it. */
    private static String refusal(Mob mob, ResourceLocation id) {
        String name = mob.getName().getString();
        Optional<Occupation> occupation = OccupationFiles.get(id);
        if (!SlopOccupations.CONFIG.get().enabled()) {
            return "Occupations are disabled in settings";
        } else if (occupation.isEmpty()) {
            return "There is no occupation " + id;
        } else if (!occupation.get().suits(mob)) {
            return id + " isn't for " + name;
        }
        return name + " can't have an occupation: it is a baby, a boss or has a tier";
    }

    private static int alarm(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(context, "lever");
        int count = 0;
        for (Mob mob : mobs(context)) {
            if (mob.level() == context.getSource().getLevel() && Alarm.assign(mob, pos)) count++;
        }
        if (count == 0)
            throw failure("Select a scout within 32 blocks of an unpowered floor lever.");
        return tell(
                context, "Scouts assigned: " + count + ". Lever at " + pos.toShortString(), count);
    }

    private static int take(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        int taken = 0;
        for (Mob mob : mobs(context)) {
            if (Occupied.of(mob).isPresent()) {
                Occupied.take(mob);
                taken++;
            }
        }
        return tell(context, taken + " mobs had their role removed", taken);
    }

    private static int show(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        int found = 0;
        for (Mob mob : mobs(context)) {
            Optional<ResourceLocation> occupation = Occupied.of(mob);
            found += occupation.isPresent() ? 1 : 0;
            String text = occupation.map(ResourceLocation::toString).orElse("none");
            tell(context, mob.getName().getString() + ": " + text, 0);
        }
        return found;
    }

    private static int spawn(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        ResourceLocation id = ResourceLocationArgument.getId(context, "occupation");
        ServerLevel level = context.getSource().getLevel();
        BlockPos pos = BlockPos.containing(context.getSource().getPosition());
        Entity entity =
                ResourceArgument.getSummonableEntityType(context, "mob").value().create(level);
        if (!(entity instanceof Mob mob)) {
            throw failure("Only mobs can have an occupation");
        }
        mob.moveTo(context.getSource().getPosition());
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.COMMAND, null);
        mob.setBaby(false);
        if (!Occupied.give(mob, id)) {
            throw failure(refusal(mob, id));
        }
        level.addFreshEntityWithPassengers(mob);
        return tell(context, mob.getName().getString() + ": " + id, 1);
    }

    private static int tell(CommandContext<CommandSourceStack> context, String text, int result) {
        context.getSource().sendSuccess(() -> Component.literal(text), true);
        return result;
    }

    private static CommandSyntaxException failure(String text) {
        return new SimpleCommandExceptionType(Component.literal(text)).create();
    }
}
