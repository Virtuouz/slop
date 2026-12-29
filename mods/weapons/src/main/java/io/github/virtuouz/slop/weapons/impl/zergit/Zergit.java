package io.github.virtuouz.slop.weapons.impl.zergit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.WeaponKinds;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.effect.Foes;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Brood;
import io.github.virtuouz.slop.weapons.impl.data.Named;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** Only living hosts carry data. Absolute deadlines let decay continue through chunk unload. */
public final class Zergit {
    public static final ResourceLocation ID = ResourceLocation.parse("slop_weapons:zergit");
    private static final ResourceLocation OVERRUN = ResourceLocation.parse("slop_weapons:overrun");
    private static final ResourceLocation DAGGER = ResourceLocation.parse("slop_combat:dagger");
    private static final Set<LivingEntity> ACTIVE = new HashSet<>();
    private static final UUID HOST = new UUID(0, 693);
    private static AttachmentType<List<Nest>> nests;

    private Zergit() {}

    private record Nest(UUID giver, int count, long next, long weakUntil) {
        static final Codec<Nest> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        UUIDUtil.CODEC.fieldOf("giver").forGetter(Nest::giver),
                                        Codec.intRange(0, 10)
                                                .fieldOf("count")
                                                .forGetter(Nest::count),
                                        Codec.LONG.fieldOf("next").forGetter(Nest::next),
                                        Codec.LONG.fieldOf("weak_until").forGetter(Nest::weakUntil))
                                .apply(i, Nest::new));

        BiterMessage message(LivingEntity host, int from, int burst) {
            return new BiterMessage(host.getId(), giver, count, weakUntil > 0, from, burst);
        }
    }

    private record Plant() implements Action {
        @Override
        public ResourceLocation type() {
            return ResourceLocation.parse("slop_weapons:plant");
        }

        @Override
        public void run(EffectContext context) {
            var player = context.owner();
            if (context.damage() > 0 && held(player.getMainHandItem())) {
                context.target().ifPresent(host -> hit(player, host));
            }
        }
    }

    public static void register() {
        nests = AttachmentRegistry.createPersistent(ID, Nest.CODEC.listOf());
        Actions.register(new Plant().type(), MapCodec.unit(new Plant()));
        PayloadTypeRegistry.playS2C().register(BiterMessage.TYPE, BiterMessage.CODEC);
        // Combat presents the striking hand as main. Zergit's own effect also works without Combat.
        CombatSignals.HIT.register((attacker, host, damage, heavy, swing) -> {
            if (attacker instanceof ServerPlayer player
                    && damage > 0
                    && held(player.getOffhandItem())
                    && !held(player.getMainHandItem())
                    && dagger(player, player.getMainHandItem())) hit(player, host);
        });
        CombatSignals.ABILITY.register((player, id) -> {
            if (id.equals(OVERRUN) && held(player.getMainHandItem())) overrun(player);
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
            if (blocked
                    || taken <= 0
                    || !(victim instanceof ServerPlayer player)
                    || !player.isAlive()
                    || !source.is(DamageTypes.MOB_ATTACK)
                    || !(source.getDirectEntity() instanceof Mob mob)
                    || !mob.getTags().contains("slop_events.host")
                    || mob.getType() != net.minecraft.world.entity.EntityType.HUSK) return;
            rules(player)
                    .ifPresent(r -> {
                        var old = find(player, HOST);
                        long now = player.level().getGameTime();
                        int n = Math.min(old.count + 1, r.solo());
                        long until =
                                n == r.solo() && now >= old.weakUntil
                                        ? now + r.duration()
                                        : old.weakUntil;
                        save(player, new Nest(HOST, n, now + r.soloDelay(), until), r, 0, 0);
                    });
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> {
                    var player = handler.player;
                    for (var nest : all(player))
                        ServerPlayNetworking.send(player, nest.message(player, 0, 0));
                });
        ServerLivingEntityEvents.AFTER_DEATH.register((host, source) -> clear(host));
        CombatSignals.FELLED.register((host, source) -> clear(host));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof LivingEntity host && ACTIVE.remove(host)) slow(host, false, null);
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof LivingEntity host) restore(host);
        });
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            if (entity instanceof LivingEntity host) {
                for (var nest : all(host))
                    ServerPlayNetworking.send(viewer, nest.message(host, 0, 0));
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!ACTIVE.isEmpty()) for (var host : List.copyOf(ACTIVE)) tick(host, false);
        });
    }

    public static void restore(LivingEntity host) {
        if (host.hasAttached(nests)) {
            ACTIVE.add(host);
            tick(host, true);
        }
    }

    public static boolean held(ItemStack stack) {
        return stack.is(WeaponItems.DAGGER)
                && !Weapons.isBroken(stack)
                && Weapons.data(stack).named().filter(ID::equals).isPresent();
    }

    public static boolean dagger(LivingEntity player, ItemStack stack) {
        return !stack.isEmpty()
                && !Weapons.isBroken(stack)
                && (stack.is(WeaponItems.DAGGER)
                        || WeaponKinds.moveset(player.registryAccess(), stack)
                                .filter(DAGGER::equals)
                                .isPresent());
    }

    private static Optional<Brood> rules(LivingEntity host) {
        return WeaponRegistries.get(host.registryAccess(), WeaponRegistries.NAMED, ID)
                .flatMap(Named::biters);
    }

    private static List<Nest> all(LivingEntity host) {
        return host.getAttachedOrElse(nests, List.of());
    }

    private static Nest find(LivingEntity host, ServerPlayer player) {
        return find(host, player.getUUID());
    }

    public static int infection(ServerPlayer player) {
        return find(player, HOST).count;
    }

    private static Nest find(LivingEntity host, UUID owner) {
        for (var nest : all(host)) if (nest.giver.equals(owner)) return nest;
        return new Nest(owner, 0, 0, 0);
    }

    public static int count(LivingEntity host, ServerPlayer player) {
        return find(host, player).count;
    }

    private static void hit(ServerPlayer player, LivingEntity host) {
        if (!host.isAlive() || !Effects.mayHarm(player, host)) return;
        var rules = rules(host).orElse(null);
        if (rules == null) return;
        boolean pair = dagger(player, player.getOffhandItem());
        var old = find(host, player);
        int add =
                old.count == 0 && held(player.getMainHandItem()) && held(player.getOffhandItem())
                        ? rules.first()
                        : 1;
        plant(player, host, rules, pair, add, 0);
    }

    private static void plant(
            ServerPlayer player, LivingEntity host, Brood rules, boolean pair, int add, int from) {
        var old = find(host, player);
        long now = host.level().getGameTime();
        int cap = pair ? rules.paired() : rules.solo();
        int count = Math.min(cap, old.count + add);
        long until = old.weakUntil;
        if (count == cap && (old.count < cap || now >= until)) {
            until = now + rules.duration();
            if (host instanceof Mob mob && Effects.isBoss(host))
                Stagger.add(mob, player, rules.stagger());
            // A transfer cannot bounce back in the same blow.
            if (pair && from == 0) {
                var next =
                        Foes.near(
                                        player,
                                        host.level(),
                                        host.position(),
                                        rules.radius(),
                                        Optional.empty())
                                .stream()
                                .filter(other ->
                                        other != host
                                                && !player.isAlliedTo(other)
                                                && count(other, player) < cap)
                                .min(Comparator.comparingDouble(other -> host.distanceToSqr(other)))
                                .orElse(null);
                if (next != null) {
                    int moved = Math.min((int) (cap * rules.jump()), cap - count(next, player));
                    if (moved > 0) {
                        count -= moved;
                        plant(player, next, rules, true, moved, host.getId());
                    }
                }
            }
        }
        save(
                host,
                new Nest(
                        player.getUUID(),
                        count,
                        now + (pair ? rules.pairDelay() : rules.soloDelay()),
                        until),
                rules,
                from,
                0);
    }

    private static void overrun(ServerPlayer player) {
        var rules = rules(player).orElse(null);
        if (rules == null) return;
        for (var host : List.copyOf(ACTIVE)) {
            if (host.level() != player.level() || !host.isAlive() || !Effects.mayHarm(player, host))
                continue;
            var old = find(host, player);
            if (old.count == 0) continue;
            save(host, new Nest(old.giver, 0, 0, old.weakUntil), rules, 0, old.count);
            Effects.damage(player, host, (float) (old.count * rules.damage()));
        }
    }

    private static void tick(LivingEntity host, boolean loading) {
        if (!host.isAlive()) {
            clear(host);
            return;
        }
        long now = host.level().getGameTime();
        for (var old : all(host)) {
            if (!loading
                    && (old.count == 0 || now < old.next)
                    && (old.weakUntil == 0 || now < old.weakUntil)) continue;
            var rules = rules(host).orElse(null);
            if (rules == null) {
                clear(host);
                return;
            }
            int lost =
                    now < old.next
                            ? 0
                            : (int) Math.min(old.count, 1 + (now - old.next) / rules.interval());
            save(
                    host,
                    new Nest(
                            old.giver,
                            old.count - lost,
                            old.next + (long) lost * rules.interval(),
                            now < old.weakUntil ? old.weakUntil : 0),
                    rules,
                    0,
                    0);
        }
    }

    private static void save(LivingEntity host, Nest nest, Brood rules, int from, int burst) {
        var list = new ArrayList<>(all(host));
        list.removeIf(n -> n.giver.equals(nest.giver));
        if (nest.count > 0 || nest.weakUntil > 0) list.add(nest);
        if (list.isEmpty()) {
            host.removeAttached(nests);
            ACTIVE.remove(host);
        } else {
            host.setAttached(nests, List.copyOf(list));
            ACTIVE.add(host);
        }
        slow(host, weak(host), rules);
        send(host, nest.message(host, from, burst));
    }

    private static void send(LivingEntity host, BiterMessage message) {
        for (var viewer : PlayerLookup.tracking(host)) ServerPlayNetworking.send(viewer, message);
        if (host instanceof ServerPlayer player) ServerPlayNetworking.send(player, message);
    }

    private static void clear(LivingEntity host) {
        if (!ACTIVE.remove(host)) return;
        for (var old : all(host)) send(host, new Nest(old.giver, 0, 0, 0).message(host, 0, 0));
        host.removeAttached(nests);
        slow(host, false, null);
    }

    private static boolean weak(LivingEntity host) {
        for (var nest : all(host)) if (nest.weakUntil > host.level().getGameTime()) return true;
        return false;
    }

    private static void slow(LivingEntity host, boolean weak, Brood rules) {
        var speed = host.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (weak && !Effects.isBoss(host))
            speed.addOrUpdateTransientModifier(
                    new AttributeModifier(
                            ID, -rules.slow(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else speed.removeModifier(ID);
    }

    public static float outgoing(DamageSource source, float amount) {
        if (source.getEntity() instanceof LivingEntity host
                && !host.level().isClientSide()
                && ACTIVE.contains(host)
                && weak(host)
                && (source.is(DamageTypes.MOB_ATTACK)
                        || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
                        || source.is(DamageTypes.PLAYER_ATTACK)
                        || source.is(DamageTypeTags.IS_PROJECTILE))) {
            return rules(host).map(r -> (float) (amount * (1 - r.weakness()))).orElse(amount);
        }
        return amount;
    }
}
