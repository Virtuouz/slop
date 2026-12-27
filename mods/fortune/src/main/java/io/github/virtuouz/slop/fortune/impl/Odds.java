package io.github.virtuouz.slop.fortune.impl;

import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.fortune.SlopFortune;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;

/** Answers the core for a chest and for a mob. */
public final class Odds implements Fortune.Provider {
    /** Instead of the players', while a command tries something out. */
    private static OptionalDouble tried = OptionalDouble.empty();

    static <T> T with(double score, Supplier<T> what) {
        tried = OptionalDouble.of(score);
        try {
            return what.get();
        } finally {
            tried = OptionalDouble.empty();
        }
    }

    @Override
    public Optional<Fortune.Finds> finds(Fortune.Site site) {
        FortuneFiles.Loaded files = FortuneFiles.get();
        if (!SlopFortune.CONFIG.get().loot() || files.finds().steps().isEmpty()) {
            return Optional.empty();
        }
        OptionalDouble score = tried.isPresent() ? tried : score(site);
        if (score.isEmpty()) {
            return Optional.empty();
        }
        double room = site.table() == null ? 0 : files.rooms().getOrDefault(site.table(), 0.0);
        return Optional.of(
                new ChestFinds(score.getAsDouble() + room, files, site.level().registryAccess()));
    }

    private static OptionalDouble score(Fortune.Site site) {
        ServerPlayer opener = site.opener() instanceof ServerPlayer player ? player : null;
        Vec3 at = site.origin() != null ? site.origin() : opener != null ? opener.position() : null;
        if (at == null) {
            return OptionalDouble.empty();
        }
        List<ServerPlayer> group = Players.group(site.level(), at, opener);
        // Somebody may have put something on since the last look a moment ago.
        group.forEach(player -> Players.update(player, 0));
        return Players.average(group);
    }

    @Override
    public Optional<ToDoubleFunction<String>> tiers(
            ServerLevel level, BlockPos pos, MobSpawnType reason) {
        MobOdds odds = FortuneFiles.get().mobs();
        if (!SlopFortune.CONFIG.get().mobs() || !odds.spawns().contains(reason)) {
            return Optional.empty();
        }
        OptionalDouble score = Players.average(Players.group(level, Vec3.atCenterOf(pos), null));
        return score.isEmpty() ? Optional.empty() : Optional.of(odds.factors(score.getAsDouble()));
    }
}
