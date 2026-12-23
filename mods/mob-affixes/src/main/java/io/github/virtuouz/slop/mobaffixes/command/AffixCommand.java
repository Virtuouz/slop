package io.github.virtuouz.slop.mobaffixes.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest.InvalidRequestException;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class AffixCommand {
    private static final double INSPECT_RANGE = 32;
    private static final SimpleCommandExceptionType NOT_ELIGIBLE =
            new SimpleCommandExceptionType(
                    text("spawn.not_eligible", "That entity can't have keywords"));
    private static final SimpleCommandExceptionType NO_TARGET =
            new SimpleCommandExceptionType(text("inspect.no_target", "Look at a mob first"));

    private AffixCommand() {}

    public static void register(
            CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext access) {
        dispatcher.register(
                Commands.literal("affix")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                                Commands.literal("spawn")
                                        .then(
                                                Commands.argument(
                                                                "entity",
                                                                ResourceArgument.resource(
                                                                        access,
                                                                        Registries.ENTITY_TYPE))
                                                        .suggests(
                                                                SuggestionProviders
                                                                        .SUMMONABLE_ENTITIES)
                                                        .then(
                                                                Commands.argument(
                                                                                "keywords",
                                                                                StringArgumentType
                                                                                        .greedyString())
                                                                        .suggests(
                                                                                (context,
                                                                                        builder) ->
                                                                                        suggest(
                                                                                                ResourceArgument
                                                                                                        .getSummonableEntityType(
                                                                                                                context,
                                                                                                                "entity"),
                                                                                                builder))
                                                                        .executes(context ->
                                                                                spawn(
                                                                                        context
                                                                                                .getSource(),
                                                                                        ResourceArgument
                                                                                                .getSummonableEntityType(
                                                                                                        context,
                                                                                                        "entity"),
                                                                                        StringArgumentType
                                                                                                .getString(
                                                                                                        context,
                                                                                                        "keywords"))))))
                        .then(
                                Commands.literal("inspect")
                                        .executes(context -> inspect(context.getSource())))
                        .then(
                                Commands.literal("reload")
                                        .executes(context -> reload(context.getSource()))));
    }

    private static CompletableFuture<Suggestions> suggest(
            Holder.Reference<EntityType<?>> type, SuggestionsBuilder builder) {
        int lastWord = builder.getRemaining().lastIndexOf(' ') + 1;
        return SharedSuggestionProvider.suggest(
                AffixRequest.suggestions(
                        type.key().location(), builder.getRemaining().substring(0, lastWord)),
                builder.createOffset(builder.getStart() + lastWord));
    }

    private static int spawn(
            CommandSourceStack source, Holder.Reference<EntityType<?>> type, String words)
            throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        ResourceLocation id = type.key().location();
        if (!(type.value().create(level) instanceof Mob mob) || !AffixedMobs.isEligible(mob)) {
            throw NOT_ELIGIBLE.create();
        }
        AffixRequest request;
        try {
            request = AffixRequest.parse(id, words);
        } catch (InvalidRequestException e) {
            throw new SimpleCommandExceptionType(Component.literal(e.getMessage())).create();
        }
        List<Keyword> keywords =
                request.keywords().isEmpty()
                        ? new AffixRoller(SlopMobAffixes.CONFIG.get(), level.getRandom())
                                .rollKeywords(request.tier(), id, false)
                        : request.keywords();

        Vec3 pos = source.getPosition();
        mob.moveTo(pos.x, pos.y, pos.z, source.getRotation().y, 0);
        mob.finalizeSpawn(
                level,
                level.getCurrentDifficultyAt(mob.blockPosition()),
                MobSpawnType.COMMAND,
                null);
        AffixedMobs.assign(mob, request.tier(), keywords, false);
        level.addFreshEntityWithPassengers(mob);
        source.sendSuccess(() -> text("spawn.success", "Spawned %s", mob.getDisplayName()), true);
        return 1;
    }

    private static int inspect(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Vec3 from = player.getEyePosition();
        HitResult block = player.pick(INSPECT_RANGE, 1, false);
        Vec3 to = block.getLocation();
        EntityHitResult hit =
                ProjectileUtil.getEntityHitResult(
                        player.level(),
                        player,
                        from,
                        to,
                        player.getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                        entity -> entity instanceof Mob);
        if (hit == null || !(hit.getEntity() instanceof Mob mob)) {
            throw NO_TARGET.create();
        }
        Component description = describe(mob);
        source.sendSuccess(() -> description, false);
        return 1;
    }

    public static Component describe(Mob mob) {
        MobAffixes affixes = AffixedMobs.get(mob);
        String keywords =
                affixes.keywords().isEmpty()
                        ? "none"
                        : affixes.keywords().stream()
                                .map(Keyword::id)
                                .collect(Collectors.joining(", "));
        return text(
                "inspect.result",
                "%s: tier %s, keywords %s, health %s/%s",
                mob.getDisplayName(),
                affixes.tier().getSerializedName(),
                keywords,
                Math.round(mob.getHealth()),
                Math.round(mob.getMaxHealth()));
    }

    private static int reload(CommandSourceStack source) {
        if (!SlopMobAffixes.CONFIG.load()) {
            source.sendFailure(
                    text(
                            "reload.failed",
                            "Could not read the config, so nothing changed. See the server log."));
            return 0;
        }
        source.sendSuccess(() -> text("reload.success", "Reloaded the mob affixes config"), true);
        return 1;
    }

    /** The fallback text is what players without the mod see. */
    private static MutableComponent text(String key, String fallback, Object... args) {
        return Component.translatableWithFallback(
                "commands." + SlopMobAffixes.MOD_ID + "." + key, fallback, args);
    }
}
