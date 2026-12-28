package io.github.virtuouz.slop.core.api.fortune;

import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.impl.Guard;
import io.github.virtuouz.slop.core.impl.fortune.SpawnReasons;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How good finds are and how strong the mobs that appear, if a mod lets that follow the players.
 * Without one everything is as it is by itself. Asked on the server thread.
 */
public final class Fortune {
    /**
     * A chest or its like whose loot is being made.
     *
     * @param origin where it is, or null if nobody says
     * @param opener who opens it, or null, such as for a hopper
     * @param table the loot table, or null if it has no name
     */
    public record Site(
            ServerLevel level,
            @Nullable Vec3 origin,
            @Nullable Entity opener,
            @Nullable ResourceLocation table) {}

    /** The finds of one chest. */
    public interface Finds {
        /**
         * What is found instead of this item, with its roll. Must leave alone what is no gear. Not
         * asked for gear that was rolled already.
         */
        ItemStack find(ItemStack stack, RandomSource random);

        /**
         * The score of gear that a loot table has made for it.
         *
         * @param asked what the table asks for, if it does; the answer stays within
         */
        ScoreRange score(Optional<ScoreRange> asked, RandomSource random);
    }

    /** For the mod that decides about both. */
    public interface Provider {
        /** Empty for loot as it is without this mod. */
        Optional<Finds> finds(Site site);

        /**
         * A factor on the chance of each tier of mobs, by its name such as {@code nether_star}, or
         * empty for the usual chances.
         */
        Optional<ToDoubleFunction<String>> tiers(
                ServerLevel level, BlockPos pos, MobSpawnType reason);
    }

    /** For the mod that has tiers of mobs, so that others can try its dice. */
    @FunctionalInterface
    public interface Dice {
        /** One tier's name with these factors, everything unlocked. */
        String roll(ToDoubleFunction<String> factors, RandomSource random);
    }

    private static volatile @Nullable Provider provider;
    private static volatile @Nullable Dice dice;

    private Fortune() {}

    /** Null takes it away again. */
    public static void provide(@Nullable Provider fortune) {
        provider = fortune;
    }

    public static void provideDice(Dice tiers) {
        dice = tiers;
    }

    /** Empty without a mod that has tiers. */
    public static Optional<Dice> dice() {
        return Optional.ofNullable(dice);
    }

    /** Whether anybody decides. */
    public static boolean isProvided() {
        return provider != null;
    }

    public static Optional<Finds> finds(Site site) {
        Provider asked = provider;
        return asked == null
                ? Optional.empty()
                : Guard.get(asked, () -> asked.finds(site), Optional.empty());
    }

    /**
     * How a mob that is coming into the world does so. It is forgotten once the mob is there, so
     * ask as it appears. Empty if nobody said.
     */
    public static Optional<MobSpawnType> spawnReason(Mob mob) {
        return Optional.ofNullable(SpawnReasons.of(mob));
    }

    /**
     * For a mod that places mobs without the game's way of saying how, before it adds them to the
     * world.
     */
    public static void spawnedBy(Mob mob, MobSpawnType reason) {
        SpawnReasons.set(mob, reason);
    }

    /**
     * What a mob's tiers are multiplied with as it appears. Empty for the usual chances, also if
     * nobody knows how it came into the world.
     */
    public static Optional<ToDoubleFunction<String>> tiers(ServerLevel level, Mob mob) {
        Provider asked = provider;
        MobSpawnType reason = SpawnReasons.of(mob);
        return asked == null || reason == null
                ? Optional.empty()
                : Guard.get(
                        asked,
                        () -> asked.tiers(level, mob.blockPosition(), reason),
                        Optional.empty());
    }
}
