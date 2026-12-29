package io.github.virtuouz.slop.bosses.giant;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** {@code /slop_bosses giant}, for operators: each of her moves by itself. */
final class GiantCommand {
    private GiantCommand() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            var giant = Commands.literal("giant");
            // Where it is called is the middle of the island.
            giant.then(Commands.literal("rise").executes(GiantCommand::rise));
            giant.then(
                    just(
                            "rest",
                            (boss, giants) -> {
                                giants.rest(boss);
                                return true;
                            }));
            giant.then(
                    just(
                            "hurt",
                            (boss, giants) -> {
                                giants.wince(boss);
                                return true;
                            }));
            giant.then(
                    just(
                            "away",
                            (boss, giants) -> {
                                boss.discard();
                                return true;
                            }));
            for (GiantMove move : new GiantMove[] {GiantMove.WEAK, GiantMove.DEATH}) {
                giant.then(just(move.id(), (boss, giants) -> giants.perform(boss, move, 0)));
            }
            for (GiantMove move :
                    new GiantMove[] {GiantMove.RAISE, GiantMove.SLAM, GiantMove.SWEEP}) {
                giant.then(
                        Commands.literal(move.id())
                                .then(just("east", (boss, giants) -> giants.perform(boss, move, 0)))
                                .then(
                                        just(
                                                "west",
                                                (boss, giants) -> giants.perform(boss, move, 1))));
            }
            giant.then(Commands.literal(GiantMove.SHATTER.id()).executes(GiantCommand::shatter));
            dispatcher.register(
                    Commands.literal("slop_bosses")
                            .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                            .then(giant));
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> just(
            String name, BiPredicate<Boss, GiantBehavior> what) {
        return Commands.literal(name).executes(context -> run(context, what));
    }

    private static int rise(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        Boss boss = Bosses.type("celophane").create(level);
        boss.moveTo(at.x, at.y, at.z, 180, 0);
        boss.finalizeSpawn(
                level,
                level.getCurrentDifficultyAt(BlockPos.containing(at)),
                MobSpawnType.COMMAND,
                null);
        boss.changeForm(GiantBehavior.FORM, null);
        GiantBehavior.hold(level, at);
        level.addFreshEntity(boss);
        return done(source);
    }

    /** Unlike her other moves it says what is in its way. */
    private static int shatter(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Boss boss = nearest(source);
        if (boss == null) {
            return none(source);
        }
        Optional<String> refused = ((GiantBehavior) boss.behavior()).shatter(boss);
        if (refused.isPresent()) {
            source.sendFailure(
                    Component.translatable("commands.slop_bosses.island.refused", refused.get()));
            return 0;
        }
        return done(source);
    }

    private static int none(CommandSourceStack source) {
        source.sendFailure(Component.translatable("commands.slop_bosses.giant.none"));
        return 0;
    }

    @Nullable
    private static Boss nearest(CommandSourceStack source) {
        Boss nearest = null;
        for (Boss boss :
                source.getLevel()
                        .getEntities(
                                EntityTypeTest.forClass(Boss.class),
                                found -> found.behavior() instanceof GiantBehavior)) {
            if (nearest == null
                    || boss.distanceToSqr(source.getPosition())
                            < nearest.distanceToSqr(source.getPosition())) {
                nearest = boss;
            }
        }
        return nearest;
    }

    private static int run(
            CommandContext<CommandSourceStack> context, BiPredicate<Boss, GiantBehavior> what) {
        CommandSourceStack source = context.getSource();
        Boss nearest = nearest(source);
        if (nearest == null) {
            return none(source);
        }
        if (!what.test(nearest, (GiantBehavior) nearest.behavior())) {
            source.sendFailure(Component.translatable("commands.slop_bosses.giant.busy"));
            return 0;
        }
        return done(source);
    }

    private static int done(CommandSourceStack source) {
        source.sendSuccess(() -> Component.translatable("commands.slop_bosses.doom.done"), false);
        return 1;
    }
}
