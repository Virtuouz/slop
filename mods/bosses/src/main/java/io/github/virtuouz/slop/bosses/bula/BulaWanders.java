package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.config.WanderSettings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.core.api.biome.BiomeLife;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/** Very rarely Bula comes into the Overworld by himself, far enough off to be seen first. */
public final class BulaWanders {
    /** It is drawn once a minute. */
    private static final int EVERY = 1200;

    private static final double MINUTES = 60;
    private static final int TRIES = 8;
    private static final double SPREAD = 24;
    private static final int DAY = 24_000;

    private BulaWanders() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(
                Scenes.BEFORE,
                level -> {
                    if (level.dimension() == Level.OVERWORLD && level.getGameTime() % EVERY == 0) {
                        WanderSettings settings = BossConfig.get().bula();
                        if (comes(settings.hoursBetween(), level.getRandom().nextDouble())) {
                            appear(level, settings, level.getRandom());
                        }
                    }
                });
    }

    /**
     * @param drawn from 0 to 1
     */
    public static boolean comes(double hoursBetween, double drawn) {
        return hoursBetween > 0 && drawn < 1 / (hoursBetween * MINUTES);
    }

    /** He comes near one of the players, if there is a place. Never a second one. */
    @Nullable
    public static Boss appear(ServerLevel level, WanderSettings settings, RandomSource random) {
        List<ServerPlayer> players =
                level.players().stream()
                        .filter(player -> !player.isSpectator() && player.isAlive())
                        .toList();
        if (players.isEmpty()
                || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                || !level.getEntities(Bosses.type("bula"), boss -> true).isEmpty()
                || BetweenLives.of(level).isPaused("bula")) {
            return null;
        }
        return appear(level, settings, random, players.get(random.nextInt(players.size())));
    }

    @Nullable
    public static Boss appear(
            ServerLevel level, WanderSettings settings, RandomSource random, ServerPlayer player) {
        List<BlockPos> sites = new ArrayList<>();
        for (int attempt = 0; attempt < TRIES; attempt++) {
            double turn = random.nextDouble() * Math.PI * 2;
            double far = settings.nearest() + random.nextDouble() * SPREAD;
            BlockPos at =
                    BlockPos.containing(
                            player.getX() + Math.cos(turn) * far,
                            0,
                            player.getZ() + Math.sin(turn) * far);
            if (!level.isPositionEntityTicking(at) || !level.getWorldBorder().isWithinBounds(at)) {
                continue;
            }
            sites.add(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at));
        }
        if (sites.isEmpty()) {
            return null;
        }
        BlockPos ground =
                choose(
                        sites,
                        pos ->
                                BiomeLife.prefers(
                                        level, pos, EntityType.getKey(Bosses.type("bula"))),
                        random);
        Boss boss = Bosses.type("bula").create(level);
        boss.moveTo(ground, random.nextFloat() * 360, 0);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), MobSpawnType.EVENT, null);
        if (boss.behavior() instanceof Bula bula) {
            bula.leaveAt(level.getGameTime() + (long) (settings.daysHeStays() * DAY));
        }
        level.addFreshEntity(boss);
        return boss;
    }

    /** One ticket for every possible site, three where the land names him. */
    static BlockPos choose(
            List<BlockPos> sites, Predicate<BlockPos> preferred, RandomSource random) {
        List<BlockPos> tickets = new ArrayList<>(sites);
        for (BlockPos site : sites) {
            if (preferred.test(site)) {
                tickets.add(site);
                tickets.add(site);
            }
        }
        return tickets.size() == sites.size()
                ? sites.getFirst()
                : tickets.get(random.nextInt(tickets.size()));
    }
}
