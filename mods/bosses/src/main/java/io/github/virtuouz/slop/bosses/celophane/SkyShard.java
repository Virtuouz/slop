package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.calling.Callee;
import io.github.virtuouz.slop.bosses.calling.Calling;
import io.github.virtuouz.slop.bosses.calling.CallingItem;
import io.github.virtuouz.slop.bosses.calling.Callings;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.ResetMode;
import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import io.github.virtuouz.slop.core.api.gate.Gates;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The shard of the sky, which calls her back. The End remembers how many are to be laid down by the
 * exit portal, and does it once that ground is loaded and nothing goes on there. One is laid
 *
 * <ul>
 *   <li>once in every world, when she has come by herself or a dragon was slain without her coming,
 *       as in a world that is older than the mod;
 *   <li>when the players lost the fight a shard began, or her visit was called off;
 *   <li>when one has fallen out of the world.
 * </ul>
 *
 * <p>When she dies, she leaves one where she stood.
 */
public final class SkyShard implements Callee {
    public static final ResourceLocation ID = SlopBosses.id("sky_shard");
    static final ResourceLocation BOSS = SlopBosses.id("celophane");

    private static CallingItem item;

    private SkyShard() {}

    static void register() {
        item =
                Registry.register(
                        BuiltInRegistries.ITEM,
                        ID,
                        new CallingItem(new Item.Properties().rarity(Rarity.EPIC)));
        Callings.register(BOSS, new SkyShard());
    }

    public static CallingItem item() {
        return item;
    }

    private static MutableComponent text(String key, Object... with) {
        return Component.translatable(item.getDescriptionId() + "." + key, with);
    }

    @Override
    public Optional<Component> refusal(ServerLevel level) {
        Gates.Answer gate =
                Gates.check(level.getServer(), Gates.spawnGate(Bosses.type("celophane")));
        if (!gate.open()) {
            return Optional.of(gate.hint().orElseGet(() -> text("closed")));
        }
        if (BeamClearStep.dragonAbout(level)) {
            return Optional.of(text("dragon"));
        }
        ArrivalSaved saved = ArrivalSaved.get(level);
        if (saved.state == CelophaneArrival.State.DUE
                || saved.state == CelophaneArrival.State.PLAYING) {
            return Optional.of(text("coming"));
        }
        boolean paused = BetweenLives.of(level).isPaused("celophane");
        // Also one that an operator has summoned, or that is still dying.
        if (saved.her != null && !paused
                || !level.getEntities(Bosses.type("celophane"), boss -> !boss.isRemoved())
                        .isEmpty()) {
            return Optional.of(text("here"));
        }
        if (paused) {
            // The same answer as if she had been defeated, or it would tell that she hasn't.
            return Optional.of(resting(ArrivalSettings.pauseTicks()));
        }
        if (ArenaReset.isRunning(level)) {
            return Optional.of(text("clearing"));
        }
        long left = restLeft(level, saved);
        if (left > 0) {
            return Optional.of(resting(left));
        }
        return Optional.empty();
    }

    private static Component resting(long ticks) {
        int minutes = (int) Math.max(1, (ticks + 1199) / 1200);
        return minutes == 1 ? text("resting.one") : text("resting.many", minutes);
    }

    /**
     * How long until she can be called again, in ticks. Only a fight that was won makes her rest.
     */
    private static long restLeft(ServerLevel level, ArrivalSaved saved) {
        if (saved.wonAt < 0) {
            return 0;
        }
        return saved.wonAt + ArrivalSettings.pauseTicks() - level.getGameTime();
    }

    @Override
    public List<Component> warning(ServerLevel level, ServerPlayer caller, Calling calling) {
        boolean clears = ArenaReset.mode() != ResetMode.OFF;
        return List.of(
                text("warning.who", caller.getDisplayName()).withStyle(ChatFormatting.GOLD),
                text(clears ? "warning.lost" : "warning.nothing_lost")
                        .withStyle(clears ? ChatFormatting.RED : ChatFormatting.GRAY),
                text("warning.light").withStyle(ChatFormatting.RED),
                text("warning.confirm", (int) Math.round(calling.confirmSeconds()))
                        .withStyle(ChatFormatting.GOLD));
    }

    @Override
    public void call(ServerLevel level, Calling calling, boolean spent) {
        ArrivalSaved saved = ArrivalSaved.get(level);
        ResourceLocation scene =
                saved.seen ? calling.scene() : calling.firstScene().orElse(calling.scene());
        if (CelophaneArrival.call(level, scene)) {
            saved.spent = spent;
            saved.setDirty();
            CelophaneArrival.start(level, saved);
            ShardFlight.start(level, new ItemStack(item));
        }
    }

    @Override
    public boolean fellOut(MinecraftServer server, int count) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null || Callings.of(BOSS).isEmpty()) {
            return false;
        }
        owe(ArrivalSaved.get(end), count);
        return true;
    }

    private static void owe(ArrivalSaved saved, int count) {
        saved.owed += count;
        saved.setDirty();
    }

    // Her visits

    /** Her scene or her fight has ended without her death: what was used for it comes back. */
    static void lost(ArrivalSaved saved) {
        saved.her = null;
        if (saved.spent) {
            saved.spent = false;
            owe(saved, 1);
        }
        saved.setDirty();
    }

    /**
     * She was defeated. Any of her leaves a shard, and one who came by herself or was called rests.
     */
    static void died(Boss boss) {
        ServerLevel level = (ServerLevel) boss.level();
        if (isVisitor(boss)) {
            ArrivalSaved saved = ArrivalSaved.get(level);
            saved.her = null;
            saved.spent = false;
            saved.wonAt = level.getGameTime();
            saved.setDirty();
        }
        // One for all, whoever fought, and also if the game rules let mobs drop nothing.
        boss.leave(new ItemStack(item));
    }

    /** Whether she is the one who came to the End's island, and not one of an operator's. */
    static boolean isVisitor(Boss boss) {
        return boss.level() instanceof ServerLevel level
                && !boss.hasFallen()
                && isVisit(level, boss.fightId());
    }

    /** The same by {@link Boss#fightId}, also while she has no body. */
    static boolean isVisit(ServerLevel level, UUID fight) {
        return level.dimension() == Level.END && fight.equals(ArrivalSaved.get(level).her);
    }

    // Laying it down

    /** Once a second. */
    static void tick(ServerLevel end, ArrivalSaved saved) {
        if (saved.state == CelophaneArrival.State.DUE
                || saved.state == CelophaneArrival.State.PLAYING
                || saved.clearing) {
            return;
        }
        if (saved.her != null) {
            missing(end, saved);
        }
        var fight = end.getDragonFight();
        if (!saved.given && (saved.seen || fight != null && fight.hasPreviouslyKilledDragon())) {
            saved.given = true;
            owe(saved, 1);
        }
        // It would fall into the void, or lie where the ground is about to grow.
        if (saved.owed > 0 && !IslandBreaks.isOpen(end)) {
            Callings.of(BOSS).ifPresent(calling -> lay(end, saved, calling));
        }
    }

    /** Whatever took her away without a word, her place is loaded and she isn't there any more. */
    private static void missing(ServerLevel end, ArrivalSaved saved) {
        if (BetweenLives.of(end).isPaused(saved.her)) {
            return;
        }
        List<? extends Boss> bodies =
                end.getEntities(
                        EntityTypeTest.forClass(Boss.class),
                        boss -> !boss.isRemoved() && isVisitor(boss));
        if (!bodies.isEmpty()) {
            // Another body may stand elsewhere.
            BlockPos place = bodies.getFirst().blockPosition();
            if (!place.equals(saved.herPlace)) {
                saved.herPlace = place;
                saved.setDirty();
            }
        } else if (saved.herPlace != null && end.isPositionEntityTicking(saved.herPlace)) {
            lost(saved);
        }
    }

    private static void lay(ServerLevel end, ArrivalSaved saved, Calling calling) {
        BlockPos column = new BlockPos(calling.liesAt().x(), 0, calling.liesAt().z());
        if (end.players().isEmpty() || !end.isPositionEntityTicking(column)) {
            return;
        }
        int top = end.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
        if (top <= end.getMinBuildHeight()) {
            // Not into the void it may have come from.
            top = 64;
        }
        double x = column.getX() + 0.5;
        double z = column.getZ() + 0.5;
        for (; saved.owed > 0; saved.owed--) {
            ItemEntity shard =
                    new ItemEntity(end, x, top + 0.5, z, new ItemStack(calling.item()), 0, 0.2, 0);
            shard.setDefaultPickUpDelay();
            end.addFreshEntity(shard);
        }
        saved.setDirty();
        end.playSound(
                null, x, top, z, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.AMBIENT, 3, 0.6F);
        Component told = text("lies").withStyle(ChatFormatting.GOLD);
        for (ServerPlayer player : end.players()) {
            if (Math.hypot(player.getX() - x, player.getZ() - z) <= calling.warnedWithin()) {
                player.sendSystemMessage(told);
            }
        }
    }
}
