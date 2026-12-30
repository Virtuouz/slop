package io.github.virtuouz.slop.factions;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import io.github.virtuouz.slop.core.api.event.WorldEvents;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.core.api.poi.BossSlots;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

final class Deployment {
    static final ResourceLocation CAMP = SlopFactions.id("camp");
    static final ResourceLocation CLASH = SlopFactions.id("clash");
    private static final ResourceLocation ILLAGERS = SlopFactions.id("illagers");

    private Deployment() {}

    static void register() {
        ResourceManagerHelper.registerBuiltinResourcePack(
                SlopFactions.id("frontier"),
                FabricLoader.getInstance().getModContainer(SlopFactions.MOD_ID).orElseThrow(),
                Component.literal("Slop Factions camps and clashes"),
                ResourcePackActivationType.NORMAL);
        BossSlots.register(
                CAMP,
                slot -> {
                    if (!enabled(slot.level())) return BossSlots.Answer.DECLINED;
                    List<Mob> group = prepare(slot.level(), ILLAGERS, slot.pos(), false);
                    if (group.isEmpty()
                            || group.stream()
                                    .anyMatch(m -> !slot.room().isInside(m.blockPosition())))
                        return BossSlots.Answer.NOT_NOW;
                    group.forEach(Mob::setPersistenceRequired);
                    return place(slot.level(), group, slot.pos(), false)
                            ? BossSlots.Answer.FILLED
                            : BossSlots.Answer.NOT_NOW;
                });
        WorldEvents.STARTED.register((level, event, center, radius) -> {
            if (!event.equals(CLASH)
                    || !enabled(level)
                    || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos at = center.relative(dir, 32);
                if (!level.hasNearbyAlivePlayer(at.getX(), at.getY(), at.getZ(), 24)
                        && clash(level, at)) break;
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            var patrol =
                    literal("patrol")
                            .then(
                                    argument("squad", ResourceLocationArgument.id())
                                            .suggests((ctx, builder) ->
                                                    SharedSuggestionProvider.suggestResource(
                                                            SquadFiles.lines.keySet(), builder))
                                            .executes(ctx ->
                                                    patrol(
                                                            ctx.getSource(),
                                                            ResourceLocationArgument.getId(
                                                                    ctx, "squad"))));
            dispatcher.register(
                    literal("slop_factions")
                            .requires(source -> source.hasPermission(2))
                            .then(literal("strength").executes(ctx -> strength(ctx.getSource())))
                            .then(patrol)
                            .then(literal("clash").executes(ctx -> meeting(ctx.getSource()))));
        });
    }

    private static int strength(CommandSourceStack source) {
        var totals =
                Rosters.of(source.getLevel()).strength(BlockPos.containing(source.getPosition()));
        source.sendSuccess(
                () -> Component.literal("Squad members by faction in this region: " + totals),
                false);
        return totals.size();
    }

    private static int patrol(CommandSourceStack source, ResourceLocation squad) {
        var level = source.getLevel();
        var pos = BlockPos.containing(source.getPosition());
        if (enabled(level) && place(level, prepare(level, squad, pos, false), pos, true)) return 1;
        source.sendFailure(
                Component.literal(
                        "Couldn’t spawn the patrol. Check that Slop Factions is enabled, the difficulty isn’t Peaceful, the squad ID is valid and there’s room to spawn."));
        return 0;
    }

    private static int meeting(CommandSourceStack source) {
        if (enabled(source.getLevel())
                && clash(source.getLevel(), BlockPos.containing(source.getPosition()))) return 1;
        source.sendFailure(
                Component.literal(
                        "Couldn’t start a faction fight. Check that Slop Factions is enabled, the difficulty isn’t Peaceful and there’s enough open ground."));
        return 0;
    }

    private static boolean enabled(ServerLevel level) {
        return SlopFactions.CONFIG.get().enabled() && level.getDifficulty() != Difficulty.PEACEFUL;
    }

    static List<Mob> prepare(
            ServerLevel level, ResourceLocation id, BlockPos center, boolean surface) {
        var line = SquadFiles.lines.get(id);
        if (line == null) return List.of();
        List<Mob> group = new ArrayList<>();
        for (int i = 0; i <= line.followers().size(); i++) {
            var slot = i == 0 ? line.leader() : line.followers().get(i - 1);
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(slot.mob()).orElse(null);
            if (type == null || !(type.create(level) instanceof Mob mob)) return List.of();
            int n = (i + 4) % 9;
            BlockPos pos = center.offset(n % 3 - 1, 0, n / 3 - 1);
            if (!level.isPositionEntityTicking(pos) || !level.getWorldBorder().isWithinBounds(pos))
                return List.of();
            if (surface) {
                pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
                if (Math.abs(pos.getY() - center.getY()) > 4
                        || level.isCloseToVillage(pos, 2)
                        || !level.getBlockState(pos.below())
                                .is(net.minecraft.tags.BlockTags.ANIMALS_SPAWNABLE_ON))
                    return List.of();
            }
            mob.setPos(Vec3.atBottomCenterOf(pos));
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    || !level.noCollision(mob, mob.getBoundingBox())
                    || level.containsAnyLiquid(mob.getBoundingBox())
                    || group.stream()
                            .anyMatch(other ->
                                    other.getBoundingBox().intersects(mob.getBoundingBox())))
                return List.of();
            mob.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(pos),
                    MobSpawnType.STRUCTURE,
                    mob instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null);
            slot.occupation().ifPresent(job -> Occupations.give(mob, job));
            if (!line.side().equals(Sides.of(mob))) return List.of();
            group.add(mob);
        }
        return group;
    }

    static boolean place(
            ServerLevel level, List<Mob> group, @Nullable BlockPos home, boolean patrol) {
        if (group.isEmpty()) return false;
        var side = Sides.of(group.getFirst());
        if (side == null) return false;
        for (Mob mob : group) {
            if (!level.addFreshEntity(mob)
                    || level.getEntity(mob.getUUID()) != mob
                    || !side.equals(Sides.of(mob))) {
                group.forEach(Mob::discard);
                return false;
            }
        }
        Rosters.of(level).form(side, group, home, patrol);
        return true;
    }

    static boolean clash(ServerLevel level, BlockPos center) {
        var left = prepare(level, ILLAGERS, center.west(6), true);
        var right = prepare(level, SlopFactions.id("night"), center.east(6), true);
        if (left.isEmpty()
                || right.isEmpty()
                || !Sides.enemies(Sides.of(left.getFirst()), Sides.of(right.getFirst())))
            return false;
        if (!place(level, left, null, false)) return false;
        if (!place(level, right, null, false)) {
            left.forEach(Mob::discard);
            return false;
        }
        var pos = left.getFirst().blockPosition();
        level.playSound(null, pos, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4, 0.85f);
        for (var player : level.players()) {
            if (!pos.closerToCenterThan(player.position(), 80)) continue;
            for (int y = 2; y <= 10; y++)
                level.sendParticles(
                        player,
                        ParticleTypes.FLAME,
                        true,
                        pos.getX() + 0.5,
                        pos.getY() + y,
                        pos.getZ() + 0.5,
                        8,
                        0.35,
                        0.4,
                        0.35,
                        0.04);
            level.sendParticles(
                    player,
                    ParticleTypes.FIREWORK,
                    true,
                    pos.getX() + 0.5,
                    pos.getY() + 10,
                    pos.getZ() + 0.5,
                    90,
                    0.5,
                    0.5,
                    0.5,
                    0.25);
        }
        return true;
    }
}
