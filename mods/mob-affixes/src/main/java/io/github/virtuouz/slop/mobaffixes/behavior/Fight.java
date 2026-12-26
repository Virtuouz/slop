package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.HitPauses;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.GroupRules;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A miniboss's fight as a group's: who takes part, what grows with their number, and what happens
 * when they are all gone. Unlike {@link Aggro}'s memory it lasts the whole fight and is saved, as a
 * boss that everyone leaves is soon unloaded.
 */
public final class Fight {
    private static final int SAVE_EVERY = 20;

    /**
     * @param dealt the health each player took from it, 0 for one it only hurt
     * @param seen when one of them was last there
     * @param health how many times its health counts for, which only grows during a fight
     * @param healed up to when a calm one has got its health back, or -1 while the fight is on
     */
    private record Record(Map<UUID, Float> dealt, long seen, double health, long healed) {
        private static final Codec<Record> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.FLOAT)
                                                .fieldOf("dealt")
                                                .forGetter(Record::dealt),
                                        Codec.LONG.fieldOf("seen").forGetter(Record::seen),
                                        Codec.DOUBLE.fieldOf("health").forGetter(Record::health),
                                        Codec.LONG.fieldOf("healed").forGetter(Record::healed))
                                .apply(i, Record::new));

        private static Record fresh(long now) {
            return new Record(Map.of(), now, 1, -1);
        }
    }

    private static final AttachmentType<Record> RECORD =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("fight"), Record.CODEC);

    private static final AttachmentType<HitPauses> PAUSES =
            AttachmentRegistry.create(SlopMobAffixes.id("hit_pauses"));

    /** The effects bosses gave a player, and in which dimension. */
    private record Given(ResourceKey<Level> where, Set<Holder<MobEffect>> effects) {}

    private static final AttachmentType<Given> GIVEN =
            AttachmentRegistry.create(SlopMobAffixes.id("boss_effects"));

    /** Other settings than the config's, for tests. */
    static @Nullable GroupRules testRules;

    private Fight() {}

    static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, damage, blocked) -> {
            if (!blocked
                    && victim instanceof ServerPlayer player
                    && source.getEntity() instanceof Mob mob
                    && isBoss(mob)) {
                add(mob, player.getUUID(), 0);
            }
        });
        // Looked for each tick: no event covers every way to change dimension.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Given given = player.getAttached(GIVEN);
                if (given != null && given.where != player.level().dimension()) {
                    release(player);
                }
            }
        });
        // Before the player is saved.
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> release(handler.player));
    }

    public static GroupRules rules() {
        GroupRules test = testRules;
        return test != null ? test : SlopMobAffixes.CONFIG.get().minibosses().group();
    }

    private static boolean isBoss(Mob mob) {
        return AffixedMobs.get(mob).tier().isMiniboss();
    }

    /** A mob is hit. On a boss nobody's blow is in the way of another's. */
    public static boolean hit(Mob mob, DamageSource source, BooleanSupplier hurt) {
        return mob.level().isClientSide || !isBoss(mob)
                ? hurt.getAsBoolean()
                : mob.getAttachedOrCreate(PAUSES, HitPauses::new).hurt(mob, source, hurt);
    }

    /** A player took this much health from a mob. */
    static void dealt(Mob mob, UUID player, float amount) {
        if (isBoss(mob)
                && ((ServerLevel) mob.level()).getServer().getPlayerList().getPlayer(player)
                        != null) {
            add(mob, player, amount);
        }
    }

    private static void add(Mob mob, UUID player, float amount) {
        long now = mob.level().getGameTime();
        Record record = mob.getAttachedOrElse(RECORD, Record.fresh(now));
        Map<UUID, Float> dealt = new HashMap<>(record.dealt);
        dealt.merge(player, amount, Float::sum);
        // Set first, as who is there decides the health.
        mob.setAttached(RECORD, new Record(Map.copyOf(dealt), now, record.health, -1));
        grow(mob);
    }

    /** More players have joined: its health counts for more. */
    private static void grow(Mob mob) {
        Record record = mob.getAttached(RECORD);
        double wanted = 1 + rules().health(CombatSignals.isActive()) / 100 * extra(mob);
        if (record != null && wanted > record.health) {
            mob.setAttached(RECORD, new Record(record.dealt, record.seen, wanted, record.healed));
        }
    }

    /** Everyone in the fight, there or not. */
    public static Set<UUID> fighters(Mob mob) {
        Record record = mob.getAttached(RECORD);
        return record == null ? Set.of() : Set.copyOf(record.dealt.keySet());
    }

    /** Those in the fight who are still there. */
    public static List<ServerPlayer> present(Mob mob) {
        Record record = mob.getAttached(RECORD);
        if (record == null) {
            return List.of();
        }
        List<ServerPlayer> present = new ArrayList<>();
        double range = rules().calmRange();
        for (UUID id : record.dealt.keySet()) {
            ServerPlayer player =
                    ((ServerLevel) mob.level()).getServer().getPlayerList().getPlayer(id);
            if (player != null && isThere(mob, player, range)) {
                present.add(player);
            }
        }
        return present;
    }

    private static boolean isThere(Mob mob, LivingEntity player, double range) {
        return player.level() == mob.level()
                && Effects.canAffect(player)
                && mob.distanceToSqr(player) <= range * range;
    }

    /** How many more than one have hurt it and are still there, up to the most that count. */
    static int extra(Mob mob) {
        Record record = mob.getAttached(RECORD);
        if (record == null) {
            return 0;
        }
        long players =
                present(mob).stream()
                        .filter(player -> record.dealt.get(player.getUUID()) > 0)
                        .count();
        return Math.clamp(players - 1, 0, rules().maxExtraPlayers());
    }

    /** How many times its health counts for. */
    public static double healthFactor(Mob mob) {
        Record record = mob.getAttached(RECORD);
        return record == null ? 1 : record.health;
    }

    /**
     * Health points to give it for a heal that isn't a share of its health, so that it is worth no
     * more where each health counts for more.
     */
    static float flatHeal(Mob mob, double amount) {
        return (float) (amount / healthFactor(mob));
    }

    /**
     * What to multiply a share of its health by that must be taken from it for something, such as
     * tearing a cocoon. Alone it is 1. It takes into account that each health may count for more.
     */
    static double threshold(Mob mob) {
        return (1 + rules().thresholdPerExtraPlayer() / 100 * extra(mob)) / healthFactor(mob);
    }

    /**
     * The share of the damage each player did, from 0 to 1. It is empty if nobody is known to have
     * done any.
     */
    public static Map<UUID, Float> shares(Mob mob) {
        Record record = mob.getAttached(RECORD);
        if (record == null) {
            return Map.of();
        }
        float total = (float) record.dealt.values().stream().mapToDouble(d -> d).sum();
        Map<UUID, Float> shares = new HashMap<>();
        if (total > 0) {
            record.dealt.forEach((player, dealt) -> shares.put(player, dealt / total));
        }
        return shares;
    }

    /** One tick of a boss: notices that everybody has gone, and lets it recover. */
    static void tick(Mob mob) {
        Record record = mob.getAttached(RECORD);
        if (record == null) {
            return;
        }
        long now = mob.level().getGameTime();
        if ((now + mob.getId()) % SAVE_EVERY != 0) {
            return;
        }
        GroupRules rules = rules();
        boolean fighting = !present(mob).isEmpty() || hunting(mob);
        if (record.healed >= 0) {
            if (fighting) {
                // They are back: it stays as far healed as it got.
                mob.setAttached(RECORD, new Record(record.dealt, now, record.health, -1));
            } else {
                recover(mob, record, now);
            }
        } else if (fighting) {
            mob.setAttached(RECORD, new Record(record.dealt, now, record.health, -1));
            grow(mob);
        } else {
            long calm = Math.round(rules.calmSeconds() * 20);
            if (calm > 0 && now - record.seen >= calm) {
                calm(mob);
                // Time it spent unloaded counts.
                Record ended = new Record(Map.of(), record.seen, 1, record.seen + calm);
                mob.setAttached(RECORD, ended);
                recover(mob, ended, now);
            }
        }
    }

    /** Its target is a player who is there, though they haven't traded blows lately. */
    private static boolean hunting(Mob mob) {
        LivingEntity target = mob.getTarget();
        return target instanceof ServerPlayer && isThere(mob, target, rules().calmRange());
    }

    private static void recover(Mob mob, Record record, long now) {
        double seconds = (now - record.healed) / 20.0;
        mob.heal((float) (mob.getMaxHealth() * rules().calmHealPercent() / 100 * seconds));
        if (mob.getHealth() >= mob.getMaxHealth()) {
            mob.removeAttached(RECORD);
        } else {
            mob.setAttached(RECORD, new Record(record.dealt, record.seen, record.health, now));
        }
    }

    /** The fight is over: what it called goes, and its moves are counted from the start. */
    private static void calm(Mob mob) {
        MoveSet.release(mob);
        Behaviors.forEach(
                mob,
                (behavior, values) -> {
                    if (behavior instanceof MoveSet set) {
                        set.calm(mob);
                    }
                });
        for (Mob called : Summons.of(mob)) {
            Fx.particles(
                    ((ServerLevel) called.level()),
                    ParticleTypes.POOF,
                    called.getX(),
                    called.getY(0.5),
                    called.getZ(),
                    12,
                    0.3,
                    0.4,
                    0.3,
                    0.02);
            called.discard();
        }
        Aggro.calm(mob);
    }

    /**
     * A mob gave a player an effect. A boss's is remembered, so that it can be taken back when they
     * leave. Death takes it by itself.
     */
    public static void given(ServerPlayer player, MobEffectInstance effect, Entity by) {
        if (by instanceof Mob mob && isBoss(mob) && !effect.getEffect().value().isBeneficial()) {
            Given given =
                    player.getAttachedOrCreate(
                            GIVEN,
                            () -> new Given(player.level().dimension(), new LinkedHashSet<>()));
            given.effects.add(effect.getEffect());
        }
    }

    private static void release(ServerPlayer player) {
        Given given = player.removeAttached(GIVEN);
        if (given != null) {
            given.effects.forEach(player::removeEffect);
        }
    }
}
