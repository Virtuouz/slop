package io.github.virtuouz.slop.poi.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.datafixers.util.Pair;
import io.github.virtuouz.slop.poi.locate.ServerWait;
import net.minecraft.commands.arguments.ResourceOrTagKeyArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.LocateCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** {@code /locate structure} gives up on our places before it stops the server for long. */
@Mixin(LocateCommand.class)
abstract class LocateCommandMixin {
    @WrapOperation(
            method = "locateStructure",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/chunk/ChunkGenerator;findNearestMapStructure(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/HolderSet;Lnet/minecraft/core/BlockPos;IZ)Lcom/mojang/datafixers/util/Pair;"))
    private static Pair<BlockPos, Holder<Structure>> slopPoi$giveUp(
            ChunkGenerator generator,
            ServerLevel level,
            HolderSet<Structure> structures,
            BlockPos from,
            int rings,
            boolean skipKnown,
            Operation<Pair<BlockPos, Holder<Structure>>> search,
            @Local(argsOnly = true) ResourceOrTagKeyArgument.Result<Structure> wanted)
            throws CommandSyntaxException {
        try {
            return ServerWait.limited(
                    () -> search.call(generator, level, structures, from, rings, skipKnown));
        } catch (ServerWait.TooLong e) {
            throw new SimpleCommandExceptionType(
                            Component.literal(
                                    "Stopped, because the whole server waits for this search. To"
                                            + " go on without that: /slop_poi locate "
                                            + wanted.asPrintable()))
                    .create();
        }
    }
}
