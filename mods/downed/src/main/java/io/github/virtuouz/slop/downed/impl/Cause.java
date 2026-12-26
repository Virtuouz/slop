package io.github.virtuouz.slop.downed.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What brought somebody down, which is what they die of in the end. The game forgets who hit a
 * player after five seconds, and would then name nobody.
 */
final class Cause {
    /** What is left of it after a restart. */
    private record Saved(
            ResourceKey<DamageType> type,
            Optional<UUID> attacker,
            Optional<UUID> direct,
            Optional<Vec3> from,
            Optional<UUID> killer,
            Component message) {
        private static final Codec<Saved> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceKey.codec(Registries.DAMAGE_TYPE)
                                                .fieldOf("type")
                                                .forGetter(Saved::type),
                                        UUIDUtil.CODEC
                                                .optionalFieldOf("attacker")
                                                .forGetter(Saved::attacker),
                                        UUIDUtil.CODEC
                                                .optionalFieldOf("direct")
                                                .forGetter(Saved::direct),
                                        Vec3.CODEC.optionalFieldOf("from").forGetter(Saved::from),
                                        UUIDUtil.CODEC
                                                .optionalFieldOf("killer")
                                                .forGetter(Saved::killer),
                                        ComponentSerialization.CODEC
                                                .fieldOf("message")
                                                .forGetter(Saved::message))
                                .apply(i, Saved::new));
    }

    static final Codec<Cause> CODEC = Saved.CODEC.xmap(Cause::new, cause -> cause.saved);

    private final Saved saved;
    // Not after a restart.
    @Nullable private DamageSource source;
    @Nullable private LivingEntity killer;

    private Cause(Saved saved) {
        this.saved = saved;
    }

    /** As it is while the blow that would have killed them is still being dealt. */
    static Cause of(ServerPlayer player, DamageSource source) {
        LivingEntity killer = player.getKillCredit();
        Cause cause =
                new Cause(
                        new Saved(
                                source.typeHolder().unwrapKey().orElse(DamageTypes.GENERIC),
                                Optional.ofNullable(source.getEntity()).map(Entity::getUUID),
                                Optional.ofNullable(source.getDirectEntity()).map(Entity::getUUID),
                                Optional.ofNullable(source.sourcePositionRaw()),
                                Optional.ofNullable(killer).map(Entity::getUUID),
                                player.getCombatTracker().getDeathMessage()));
        cause.source = source;
        cause.killer = killer;
        return cause;
    }

    Component message() {
        return saved.message;
    }

    DamageSource source(ServerPlayer player) {
        if (source == null) {
            var types = player.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
            source =
                    types.getHolder(saved.type)
                            .map(type -> source(player.server, type))
                            // The mod it came from is gone.
                            .orElseGet(() -> player.damageSources().generic());
        }
        return source;
    }

    private DamageSource source(MinecraftServer server, Holder<DamageType> type) {
        Entity attacker = find(server, saved.attacker);
        // The game knows a place only for blows without an attacker, such as a bed's.
        return attacker == null && saved.from.isPresent()
                ? new DamageSource(type, saved.from.get())
                : new DamageSource(type, find(server, saved.direct), attacker);
    }

    /** The game asks the player who gets the credit, so this tells them again. */
    void credit(ServerPlayer player) {
        LivingEntity by = killer;
        if (by == null && find(player.server, saved.killer) instanceof LivingEntity found) {
            by = found;
        }
        if (by instanceof Player other) {
            // Somebody who came back is a new entity.
            Player now = player.server.getPlayerList().getPlayer(other.getUUID());
            player.setLastHurtByPlayer(now == null ? other : now);
        } else if (by != null) {
            player.setLastHurtByPlayer(null);
            player.setLastHurtByMob(by);
        }
    }

    @Nullable
    private static Entity find(MinecraftServer server, Optional<UUID> id) {
        if (id.isEmpty()) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity found = level.getEntity(id.get());
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
