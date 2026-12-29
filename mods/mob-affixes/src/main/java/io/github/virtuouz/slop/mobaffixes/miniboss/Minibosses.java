package io.github.virtuouz.slop.mobaffixes.miniboss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.mobaffixes.Parts;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Fight;
import io.github.virtuouz.slop.mobaffixes.config.MinibossRules;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** Where minibosses may appear, the warning when one does, and their boss bars. */
public final class Minibosses {
    private static final int BAR_UPDATE_TICKS = 5;

    /** A place where a miniboss appeared, which stays closed to others for a while. */
    private record Appearance(BlockPos pos, long until) {
        private static final Codec<Appearance> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        BlockPos.CODEC.fieldOf("pos").forGetter(Appearance::pos),
                                        Codec.LONG.fieldOf("until").forGetter(Appearance::until))
                                .apply(i, Appearance::new));
    }

    private static final AttachmentType<List<Appearance>> RECENT =
            AttachmentRegistry.createPersistent(
                    SlopMobAffixes.id("recent_minibosses"), Appearance.CODEC.listOf());
    private static final AttachmentType<Boolean> ANNOUNCED =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("announced"), Codec.BOOL);
    private static final Map<Mob, ServerBossEvent> BARS = new HashMap<>();

    private Minibosses() {}

    public static void register() {
        Progress.register();
        Rewards.register();
        BossMemory.register();
        KillLog.register();
        BossStagger.register();
        GearSource.strongMobs(mob ->
                mob instanceof Mob affixed
                        && AffixedMobs.get(affixed).tier().compareTo(Tier.DIAMOND) >= 0);
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                load(level, mob);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && BARS.containsKey(mob)) {
                BARS.remove(mob).removeAllPlayers();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BARS.clear());
        BossFights.from(Minibosses::tell);
        ServerTickEvents.END_WORLD_TICK.register(Parts.BOSS_BARS.world(Minibosses::updateBars));
    }

    private static void tell(ServerLevel level, Consumer<BossFights.Running> fights) {
        for (Mob mob : BARS.keySet()) {
            if (mob.level() == level && mob.isAlive()) {
                List<ServerPlayer> fighting = Fight.present(mob);
                if (!fighting.isEmpty()) {
                    fights.accept(
                            new BossFights.Running(
                                    mob.position(), Fight.rules().calmRange(), fighting));
                }
            }
        }
    }

    /** Gives a miniboss in the world its boss bar, and announces a new one. */
    public static void load(ServerLevel level, Mob mob) {
        if (!AffixedMobs.get(mob).tier().isMiniboss()) {
            return;
        }
        AffixedMobs.refreshTitle(mob);
        BARS.put(mob, createBar(mob));
        if (!mob.hasAttached(ANNOUNCED)) {
            appear(level, mob);
        }
    }

    /** Its boss bar, or null if it has none. */
    public static @Nullable ServerBossEvent bossBar(Mob mob) {
        return BARS.get(mob);
    }

    /** Whether the rules let a miniboss spawn here now. */
    public static boolean canSpawn(ServerLevel level, BlockPos pos) {
        MinibossRules rules = SlopMobAffixes.CONFIG.get().minibosses();
        ServerLevel overworld = level.getServer().overworld();
        if (level == overworld
                && within(pos, overworld.getSharedSpawnPos(), rules.worldSpawnDistance())) {
            return false;
        }
        for (Mob other : AffixedMobs.waiting()) {
            if (other.level() == level && within(pos, other.blockPosition(), rules.spacing())) {
                return false;
            }
        }
        for (Mob other : BARS.keySet()) {
            if (other.level() == level
                    && other.isAlive()
                    && within(pos, other.blockPosition(), rules.spacing())) {
                return false;
            }
        }
        return level.getAttachedOrElse(RECENT, List.of()).stream()
                .noneMatch(appearance ->
                        appearance.until > level.getGameTime()
                                && within(pos, appearance.pos, rules.spacing()));
    }

    /** Ignores height, so one in a cave below still counts as close. */
    private static boolean within(BlockPos a, BlockPos b, double distance) {
        double x = a.getX() - b.getX();
        double z = a.getZ() - b.getZ();
        return x * x + z * z < distance * distance;
    }

    /** For a miniboss that turned into another mob, which isn't a new one. */
    public static void skipAnnouncement(Mob mob) {
        mob.setAttached(ANNOUNCED, true);
    }

    private static void appear(ServerLevel level, Mob mob) {
        skipAnnouncement(mob);
        MinibossRules rules = SlopMobAffixes.CONFIG.get().minibosses();
        List<Appearance> recent = new ArrayList<>(level.getAttachedOrElse(RECENT, List.of()));
        recent.removeIf(appearance -> appearance.until <= level.getGameTime());
        recent.add(
                new Appearance(
                        mob.blockPosition(),
                        level.getGameTime() + Math.round(rules.areaCooldown() * 60 * 20)));
        level.setAttached(RECENT, List.copyOf(recent));

        if (!rules.announce()) {
            return;
        }
        Component message =
                Component.translatableWithFallback(
                        "message.slop_mob_affixes.miniboss",
                        "%s has appeared nearby!",
                        mob.getDisplayName());
        for (ServerPlayer player : level.players()) {
            if (player.distanceTo(mob) <= rules.announceRange()) {
                player.sendSystemMessage(message);
                player.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6F, 1.2F);
            }
        }
    }

    /** White while it is in its weak state, else its tier's color. */
    public static BossEvent.BossBarColor barColor(Mob mob) {
        if (Behaviors.isExposed(mob)) {
            return BossEvent.BossBarColor.WHITE;
        }
        return AffixedMobs.get(mob).tier() == Tier.NETHER_STAR
                ? BossEvent.BossBarColor.PURPLE
                : BossEvent.BossBarColor.RED;
    }

    /** For tests. */
    static ServerBossEvent bar(Mob mob) {
        return BARS.get(mob);
    }

    private static ServerBossEvent createBar(Mob mob) {
        return new ServerBossEvent(
                mob.getDisplayName(), barColor(mob), BossEvent.BossBarOverlay.PROGRESS);
    }

    private static void updateBars(ServerLevel level) {
        if (BARS.isEmpty() || level.getGameTime() % BAR_UPDATE_TICKS != 0) {
            return;
        }
        double range = SlopMobAffixes.CONFIG.get().minibosses().bossBarRange();
        BARS.forEach((mob, bar) -> {
            if (mob.level() != level) {
                return;
            }
            bar.setName(mob.getDisplayName());
            bar.setColor(barColor(mob));
            bar.setProgress(Math.clamp(mob.getHealth() / mob.getMaxHealth(), 0F, 1F));
            // Those in the fight see it from wherever they fight.
            List<ServerPlayer> fighting = Fight.present(mob);
            for (ServerPlayer player : level.players()) {
                if (mob.isAlive()
                        && (player.distanceTo(mob) <= range || fighting.contains(player))) {
                    bar.addPlayer(player);
                } else {
                    bar.removePlayer(player);
                }
            }
            // Players who left this dimension.
            List.copyOf(bar.getPlayers()).stream()
                    .filter(player -> player.level() != level || player.isRemoved())
                    .forEach(bar::removePlayer);
        });
    }
}
