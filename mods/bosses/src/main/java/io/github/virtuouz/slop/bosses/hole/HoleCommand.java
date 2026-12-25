package io.github.virtuouz.slop.bosses.hole;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.CompoundTagArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** {@code /slop_bosses hole}, for operators: to look at a black hole. */
final class HoleCommand {
    // How the disk is turned to whoever opens it, unless they say.
    private static final float LEAN = 9;
    private static final float ROLL = 12;
    private static final Map<String, HoleLook> PRESETS =
            Map.of(
                    "doom", HoleLook.DOOM,
                    "doom_plain", HoleLook.DOOM_PLAIN,
                    "orange", HoleLook.ORANGE);

    private HoleCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Joins the mod's other command of this name.
        dispatcher.register(
                Commands.literal("slop_bosses")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                Commands.literal("hole")
                                        .then(open())
                                        .then(
                                                Commands.literal("close")
                                                        .executes(context ->
                                                                close(context.getSource())))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> open() {
        return Commands.literal("open")
                .then(
                        Commands.argument("pos", Vec3Argument.vec3())
                                .executes(context -> open(context, new CompoundTag()))
                                .then(
                                        Commands.argument("look", CompoundTagArgument.compoundTag())
                                                .executes(context ->
                                                        open(
                                                                context,
                                                                CompoundTagArgument.getCompoundTag(
                                                                        context, "look")))));
    }

    // Besides the look's own settings, "seconds" is how long it stays; left out, until closed.
    private static int open(CommandContext<CommandSourceStack> context, CompoundTag settings) {
        CommandSourceStack source = context.getSource();
        Vec3 at = Vec3Argument.getVec3(context, "pos");
        String preset = settings.getString("preset");
        HoleLook base = preset.isEmpty() ? HoleLook.DOOM : PRESETS.get(preset);
        if (base == null) {
            source.sendFailure(
                    Component.literal("No preset " + preset + ", there are " + PRESETS.keySet()));
            return 0;
        }
        // What is said goes over the preset.
        CompoundTag tag =
                (CompoundTag) HoleLook.CODEC.encodeStart(NbtOps.INSTANCE, base).getOrThrow();
        tag.merge(settings);
        DataResult<HoleLook> read = HoleLook.CODEC.parse(new Dynamic<>(NbtOps.INSTANCE, tag));
        if (read.error().isPresent()) {
            source.sendFailure(Component.literal(read.error().get().message()));
            return 0;
        }
        HoleLook look = read.getOrThrow();
        if (!settings.contains("tilt") && !settings.contains("heading")) {
            look = look.aimedAt(source.getPosition().add(0, 1.6, 0).subtract(at), LEAN, ROLL);
        }
        int ticks = (int) Math.round(Math.clamp(settings.getDouble("seconds"), 0, 3600) * 20);
        if (!source.getLevel().isLoaded(BlockPos.containing(at))
                || BlackHoles.open(source.getLevel(), at, look, ticks) == null) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.failed", "Could not summon it there"));
            return 0;
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.hole.open", "Opened a black hole"),
                true);
        return 1;
    }

    private static int close(CommandSourceStack source) {
        List<BlackHole> holes =
                StreamSupport.stream(source.getLevel().getAllEntities().spliterator(), false)
                        .filter(entity -> entity instanceof BlackHole hole && !hole.isCollapsing())
                        .map(BlackHole.class::cast)
                        .toList();
        holes.forEach(BlackHole::collapse);
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.hole.close",
                                "Black holes collapsing: %s",
                                holes.size()),
                true);
        return holes.size();
    }
}
