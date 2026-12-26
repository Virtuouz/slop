package io.github.virtuouz.slop.bosses.giant;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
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

    private static int run(
            CommandContext<CommandSourceStack> context, BiPredicate<Boss, GiantBehavior> what) {
        CommandSourceStack source = context.getSource();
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
        if (nearest == null) {
            source.sendFailure(Component.translatable("commands.slop_bosses.giant.none"));
            return 0;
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
