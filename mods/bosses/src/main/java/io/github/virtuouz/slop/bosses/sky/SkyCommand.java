package io.github.virtuouz.slop.bosses.sky;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /slop_bosses sky}, for trying it out: {@code crack} and {@code break} where one looks,
 * {@code air} a small one a few blocks ahead, {@code close} and {@code clear} all of them.
 */
final class SkyCommand {
    private static final double RADIUS = 256;

    private SkyCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("slop_bosses")
                        .then(
                                literal("sky")
                                        .requires(source -> source.hasPermission(2))
                                        .then(
                                                literal("crack")
                                                        .executes(c ->
                                                                blow(c.getSource(), false, false)))
                                        .then(
                                                literal("break")
                                                        .executes(c ->
                                                                blow(c.getSource(), true, false)))
                                        .then(
                                                literal("air")
                                                        .executes(c ->
                                                                blow(c.getSource(), true, true)))
                                        .then(
                                                literal("close")
                                                        .executes(c -> close(c.getSource(), 6))
                                                        .then(
                                                                argument(
                                                                                "seconds",
                                                                                DoubleArgumentType
                                                                                        .doubleArg(
                                                                                                0))
                                                                        .executes(c ->
                                                                                close(
                                                                                        c
                                                                                                .getSource(),
                                                                                        DoubleArgumentType
                                                                                                .getDouble(
                                                                                                        c,
                                                                                                        "seconds")))))
                                        .then(
                                                literal("clear")
                                                        .executes(c -> clear(c.getSource())))));
    }

    private static int blow(CommandSourceStack source, boolean open, boolean air) {
        var level = source.getLevel();
        Vec3 at = source.getPosition();
        float yaw = source.getRotation().y;
        float pitch = source.getRotation().x;
        // Breaking goes on with what was cracked; otherwise a new one.
        SkyBreak target =
                open && !air
                        ? SkyBreaks.in(level).stream()
                                .filter(b -> b.pane().center().isEmpty())
                                .filter(b -> Float.isNaN(b.times().broken()))
                                .findFirst()
                                .orElse(null)
                        : null;
        if (target == null) {
            SkyPane pane;
            long seed = level.random.nextLong();
            if (air) {
                Vec3 ahead = Vec3.directionFromRotation(0, yaw).scale(6);
                pane = SkyPane.inAir(at.add(ahead).add(0, 2, 0), yaw + 180, 2, seed);
            } else {
                pane = SkyPane.inSky(yaw, Mth.clamp(-pitch, 25, 75), 52, seed);
            }
            target = SkyBreaks.open(level, pane, at, RADIUS);
        }
        if (open) {
            target.breakOpen();
        } else {
            target.crack();
        }
        source.sendSuccess(() -> Component.literal(open ? "Broken" : "Cracked"), false);
        return 1;
    }

    private static int close(CommandSourceStack source, double seconds) {
        var breaks = SkyBreaks.in(source.getLevel());
        breaks.forEach(b -> b.close((int) Math.round(seconds * 20)));
        source.sendSuccess(() -> Component.literal("Closing " + breaks.size()), false);
        return breaks.size();
    }

    private static int clear(CommandSourceStack source) {
        var breaks = SkyBreaks.in(source.getLevel());
        breaks.forEach(SkyBreak::remove);
        source.sendSuccess(() -> Component.literal("Removed " + breaks.size()), false);
        return breaks.size();
    }
}
