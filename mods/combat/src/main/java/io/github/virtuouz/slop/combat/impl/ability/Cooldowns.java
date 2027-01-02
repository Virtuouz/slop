package io.github.virtuouz.slop.combat.impl.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.core.api.config.ConfigReload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * When each of a player's abilities is ready again, and the lock after the last one. Kept on the
 * player, so through swapping, leaving, dying and a restart. Times are the overworld's game time,
 * which {@code /time set} and sleeping don't change.
 */
public final class Cooldowns {
    private static final ResourceLocation COMET =
            ResourceLocation.parse("slop_combat:anchor_chain");

    /**
     * @param ready by ability, the game time at which it is ready
     * @param lockUntil the game time until which other kinds of weapon are shut
     * @param spared the kind of weapon that the lock leaves open
     */
    record Kept(
            Map<ResourceLocation, Long> ready, long lockUntil, Optional<ResourceLocation> spared) {
        static final Kept NONE = new Kept(Map.of(), 0, Optional.empty());

        static final Codec<Kept> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG)
                                                .optionalFieldOf("ready", Map.of())
                                                .forGetter(Kept::ready),
                                        Codec.LONG
                                                .optionalFieldOf("lock_until", 0L)
                                                .forGetter(Kept::lockUntil),
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("spared")
                                                .forGetter(Kept::spared))
                                .apply(i, Kept::new));

        Kept {
            ready = Map.copyOf(ready);
        }
    }

    private static AttachmentType<Kept> kept;

    private Cooldowns() {}

    public static void register() {
        kept =
                AttachmentRegistry.create(
                        ResourceLocation.fromNamespaceAndPath(
                                SlopCombat.MOD_ID, "ability_cooldowns"),
                        builder -> builder.persistent(Kept.CODEC).copyOnDeath());
        Grants.register();
        // Refresh the HUD even if a lock ends early on reload.
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> refresh(handler.player));
        ConfigReload.EVENT.register(source ->
                source.getServer().getPlayerList().getPlayers().forEach(Cooldowns::refresh));
        ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> tell(player));
    }

    private static void refresh(ServerPlayer player) {
        Kept was = of(player);
        if (lockTicks() == 0 && was.lockUntil() != 0) {
            player.setAttached(kept, new Kept(was.ready(), 0, Optional.empty()));
        }
        tell(player);
    }

    private static long now(ServerPlayer player) {
        return player.server.overworld().getGameTime();
    }

    private static Kept of(ServerPlayer player) {
        Kept now = player.getAttached(kept);
        return now == null ? Kept.NONE : now;
    }

    /**
     * Ticks until the ability is ready, 0 if it is. A stored time further ahead than its whole
     * cooldown, as in a world that was put back, counts as the whole cooldown from now.
     */
    public static int left(ServerPlayer player, ResourceLocation id, Ability ability) {
        if (ability.killWindow() > 0 && !Grants.active(player, id)) return 1;
        long first = Long.MAX_VALUE;
        for (int slot = 0; slot < ability.charges(); slot++) {
            first = Math.min(first, of(player).ready().getOrDefault(key(id, slot), 0L));
        }
        return (int) Math.clamp(first - now(player), 0L, (long) ability.cooldownTicks());
    }

    public static ResourceLocation key(ResourceLocation id, int slot) {
        return slot == 0 ? id : id.withSuffix("/charge_" + slot);
    }

    public static int available(ServerPlayer player, ResourceLocation id, Ability ability) {
        if (left(player, id, ability) != 0) return 0;
        int count = 0;
        for (int slot = 0; slot < ability.charges(); slot++) {
            if (of(player).ready().getOrDefault(key(id, slot), 0L) <= now(player)) count++;
        }
        return count;
    }

    /**
     * Ticks for which the lock still lasts, for whatever it shuts. Never longer than the setting.
     */
    public static int lock(ServerPlayer player) {
        return (int) Math.clamp(of(player).lockUntil() - now(player), 0L, (long) lockTicks());
    }

    /** Whether the abilities of this kind of weapon are shut after another one's. */
    public static boolean locked(ServerPlayer player, ResourceLocation kind) {
        return lock(player) > 0 && !of(player).spared().filter(kind::equals).isPresent();
    }

    private static int lockTicks() {
        CombatConfig settings = CombatConfig.get();
        return settings.lockAbilitiesOnSwap()
                ? (int) Math.round(settings.abilitySwapLock() * 20)
                : 0;
    }

    /** The ability began: its cooldown runs from now. */
    public static void spend(ServerPlayer player, ResourceLocation id, Ability ability) {
        Kept was = of(player);
        long now = now(player);
        Map<ResourceLocation, Long> ready = new HashMap<>();
        // What is over needs no place any more.
        was.ready()
                .forEach((other, time) -> {
                    if (time > now) {
                        ready.put(other, time);
                    }
                });
        if (ability.cooldownTicks() > 0) {
            long start = now;
            if (COMET.equals(id)) {
                // Queue behind the last spent charge, even if the first slot was reused.
                for (int slot = 0; slot < ability.charges(); slot++) {
                    start = Math.max(start, ready.getOrDefault(key(id, slot), now));
                }
            }
            for (int slot = 0; slot < ability.charges(); slot++) {
                if (ready.putIfAbsent(key(id, slot), start + ability.cooldownTicks()) == null)
                    break;
            }
        }
        if (ability.killWindow() > 0) Grants.clear(player);
        player.setAttached(kept, new Kept(ready, was.lockUntil(), was.spared()));
        tell(player);
    }

    /** An ability of this kind of weapon ended: the others are shut for a while. */
    public static void shut(ServerPlayer player, ResourceLocation kind) {
        int duration = lockTicks();
        if (duration == 0) return;
        Kept was = of(player);
        player.setAttached(kept, new Kept(was.ready(), now(player) + duration, Optional.of(kind)));
        tell(player);
    }

    /** Puts times as they were stored, such as from a world that was put back. */
    static void keep(ServerPlayer player, ResourceLocation id, long ready, long lockUntil) {
        Kept was = of(player);
        Map<ResourceLocation, Long> all = new HashMap<>(was.ready());
        all.put(id, ready);
        player.setAttached(kept, new Kept(all, lockUntil, Optional.empty()));
    }

    /** What the player's game hears. */
    static AbilityMessage message(ServerPlayer player) {
        Kept now = of(player);
        long time = now(player);
        List<AbilityMessage.Resting> resting = new ArrayList<>();
        now.ready()
                .forEach((id, ready) -> {
                    var base = id;
                    Ability ability = AbilityData.ability(player.registryAccess(), id).orElse(null);
                    if (ability == null && id.getPath().matches(".+/charge_[1-7]")) {
                        base = id.withPath(path -> path.substring(0, path.lastIndexOf('/')));
                        ability = AbilityData.ability(player.registryAccess(), base).orElse(null);
                    }
                    if (ability != null && ready > time && resting.size() < AbilityMessage.MOST) {
                        resting.add(
                                new AbilityMessage.Resting(
                                        id,
                                        (int)
                                                Math.min(
                                                        ready - time,
                                                        ability.cooldownTicks()
                                                                * (COMET.equals(base)
                                                                        ? ability.charges()
                                                                        : 1)),
                                        ability.cooldownTicks()));
                    }
                });
        return new AbilityMessage(resting, lock(player), now.spared());
    }

    static void tell(ServerPlayer player) {
        if (ServerPlayNetworking.canSend(player, AbilityMessage.TYPE)) {
            ServerPlayNetworking.send(player, message(player));
        }
    }
}
