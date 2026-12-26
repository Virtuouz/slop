package io.github.virtuouz.slop.bosses.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.bosses.beam.BeamCommand;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import io.github.virtuouz.slop.bosses.entity.BossSummoning;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.lives.LivesFiles;
import java.util.Comparator;
import java.util.stream.StreamSupport;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/** {@code /slop_bosses}, for operators: to summon a boss and to look at what it can do. */
public final class BossCommand {
    private BossCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("slop_bosses")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(spawn())
                        .then(
                                Commands.literal("weak")
                                        .executes(context -> weak(context.getSource())))
                        .then(play())
                        .then(look())
                        .then(stage())
                        .then(bone("hide", true))
                        .then(bone("show", false))
                        .then(prop())
                        .then(lives())
                        .then(BeamCommand.node())
                        .then(FollowerCommand.followers())
                        .then(FollowerCommand.called())
                        .then(BulaCommand.node())
                        .then(AttackCommand.node())
                        .then(move()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> move() {
        return Commands.literal("move")
                .then(
                        Commands.argument("move", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        AttackCommand.names(
                                                context.getSource(), builder, AttackCommand.STOP))
                                .executes(context ->
                                        AttackCommand.move(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "move"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> spawn() {
        return Commands.literal("spawn")
                .then(
                        Commands.argument("boss", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(
                                                Bosses.kinds().stream().map(BossKind::name),
                                                builder))
                                .executes(context ->
                                        spawn(context, context.getSource().getPosition()))
                                .then(
                                        Commands.argument("pos", Vec3Argument.vec3())
                                                .executes(context ->
                                                        spawn(
                                                                context,
                                                                Vec3Argument.getVec3(
                                                                        context, "pos")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> play() {
        return Commands.literal("play")
                .then(
                        Commands.argument("animation", StringArgumentType.word())
                                .executes(context -> play(context, false))
                                .then(
                                        Commands.argument("loop", BoolArgumentType.bool())
                                                .executes(context ->
                                                        play(
                                                                context,
                                                                BoolArgumentType.getBool(
                                                                        context, "loop")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> look() {
        return Commands.literal("look")
                .then(
                        Commands.argument("look", StringArgumentType.word())
                                .executes(context ->
                                        look(
                                                context.getSource(),
                                                StringArgumentType.getString(context, "look"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> stage() {
        return Commands.literal("stage")
                .then(
                        Commands.argument("stage", IntegerArgumentType.integer(0, 16))
                                .executes(context -> {
                                    Boss boss = nearest(context.getSource());
                                    if (boss == null) {
                                        return 0;
                                    }
                                    boss.setStage(IntegerArgumentType.getInteger(context, "stage"));
                                    return 1;
                                }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> bone(String word, boolean hidden) {
        return Commands.literal(word)
                .then(
                        Commands.argument("bone", StringArgumentType.word())
                                .executes(context -> {
                                    Boss boss = nearest(context.getSource());
                                    if (boss == null) {
                                        return 0;
                                    }
                                    boss.hideBone(
                                            StringArgumentType.getString(context, "bone"), hidden);
                                    return 1;
                                }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> prop() {
        return Commands.literal("prop")
                .then(
                        Commands.argument("look", StringArgumentType.word())
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    Boss boss = nearest(source);
                                    String look = StringArgumentType.getString(context, "look");
                                    if (boss == null || !hasLook(source, boss, look)) {
                                        return 0;
                                    }
                                    BossProp prop =
                                            boss.addProp(
                                                    look, source.getPosition(), boss.getYRot());
                                    if (prop == null) {
                                        return 0;
                                    }
                                    // For looking at it; a fight removes its own.
                                    prop.removeAfter(20 * 30);
                                    return 1;
                                }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> lives() {
        return Commands.literal("lives")
                .then(
                        Commands.argument("file", ResourceLocationArgument.id())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggestResource(
                                                LivesFiles.all(), builder))
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    ResourceLocation file =
                                            ResourceLocationArgument.getId(context, "file");
                                    if (LivesFiles.get(file).isEmpty()) {
                                        source.sendFailure(
                                                Component.translatableWithFallback(
                                                        "commands.slop_bosses.unknown_lives",
                                                        "There is no file of lives called %s",
                                                        file.toString()));
                                        return 0;
                                    }
                                    Boss boss = nearest(source);
                                    if (boss == null) {
                                        return 0;
                                    }
                                    boss.useLives(file);
                                    return 1;
                                }));
    }

    private static boolean hasLook(CommandSourceStack source, Boss boss, String look) {
        if (boss.kind().looks().containsKey(look)) {
            return true;
        }
        source.sendFailure(
                Component.translatableWithFallback(
                        "commands.slop_bosses.unknown_look",
                        "%s has no look called %s",
                        boss.getDisplayName(),
                        look));
        return false;
    }

    private static int spawn(CommandContext<CommandSourceStack> context, Vec3 at) {
        CommandSourceStack source = context.getSource();
        String name = StringArgumentType.getString(context, "boss");
        EntityType<Boss> type = Bosses.type(name);
        if (type == null) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.unknown", "There is no boss called %s", name));
            return 0;
        }
        Boss boss =
                source.getLevel().isLoaded(BlockPos.containing(at))
                        ? BossSummoning.prepare(source.getLevel(), type, at, source.getRotation().y)
                        : null;
        if (boss == null) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.failed", "Could not summon it there"));
            return 0;
        }
        Component warning = BossSummoning.release(source.getLevel(), boss);
        if (warning != null) {
            source.sendSuccess(() -> warning, false);
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.spawned",
                                "Summoned %s",
                                boss.getDisplayName()),
                true);
        return 1;
    }

    /** The nearest boss, or null without a word. */
    static Boss nearestOrNull(CommandSourceStack source) {
        Vec3 at = source.getPosition();
        return StreamSupport.stream(source.getLevel().getAllEntities().spliterator(), false)
                .filter(entity -> entity instanceof Boss boss && boss.isAlive())
                .min(Comparator.comparingDouble((Entity e) -> e.distanceToSqr(at)))
                .map(Boss.class::cast)
                .orElse(null);
    }

    static Boss nearest(CommandSourceStack source) {
        Boss nearest = nearestOrNull(source);
        if (nearest == null) {
            source.sendFailure(
                    Component.translatableWithFallback(
                            "commands.slop_bosses.none", "No boss nearby"));
        }
        return nearest;
    }

    private static int weak(CommandSourceStack source) {
        Boss boss = nearest(source);
        if (boss == null || !boss.expose()) {
            return 0;
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.weak",
                                "%s is in its weak state",
                                boss.getDisplayName()),
                true);
        return 1;
    }

    private static int play(CommandContext<CommandSourceStack> context, boolean loop) {
        CommandSourceStack source = context.getSource();
        Boss boss = nearest(source);
        if (boss == null) {
            return 0;
        }
        String animation = StringArgumentType.getString(context, "animation");
        if (loop) {
            boss.loop(animation);
        } else {
            boss.loop("");
            boss.play(animation, 100);
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "commands.slop_bosses.playing",
                                "%s plays %s",
                                boss.getDisplayName(),
                                animation),
                true);
        return 1;
    }

    private static int look(CommandSourceStack source, String look) {
        Boss boss = nearest(source);
        if (boss == null) {
            return 0;
        }
        String wanted = look.equals("usual") ? "" : look;
        if (!hasLook(source, boss, wanted)) {
            return 0;
        }
        boss.setLook(wanted);
        return 1;
    }
}
