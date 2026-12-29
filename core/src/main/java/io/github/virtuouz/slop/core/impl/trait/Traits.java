package io.github.virtuouz.slop.core.impl.trait;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.OneBlow;
import io.github.virtuouz.slop.core.api.combat.RollChange;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.impl.gear.EffectEngine;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Plays the traits of metals, on the server. What a player builds up is theirs until death, until
 * they leave or change the piece, and is never saved.
 */
public final class Traits {
    /** A blow of a trait's own. Armor, enchantments and bosses treat it as any other blow. */
    static final ResourceKey<DamageType> BLOW =
            ResourceKey.create(
                    Registries.DAMAGE_TYPE,
                    ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "trait_blow"));

    /** So long without a hit is a rest. */
    static final int REST = 60;

    /** A shadow repeats nothing older than this. */
    private static final int REMEMBERED = 100;

    private static final double RELEASE_REACH = 8;
    private static final int LOOK_AGAIN = 20;

    /** Others hear of changes at most every so many ticks. */
    private static final int TELL = 5;

    private static final double TINY = 1e-6;

    private static final Perf.Part PERF = Perf.part(SlopCore.MOD_ID, "metal traits");
    private static final Map<UUID, Body> PLAYERS = new HashMap<>();

    /** Whether this world has any trait. If not, nothing here does anything. */
    private static boolean any;

    /** Whose attack is being done right now. */
    @Nullable private static Body attacking;

    private Traits() {}

    /** A blow that hurt somebody. */
    private record Last(ServerLevel level, long at, float damage, Vec3 place, Vec3 look) {}

    private static final class Body {
        final ServerPlayer player;
        final ItemStack[] seen = new ItemStack[6];
        final Worn weapon = new Worn();
        final Worn armor = new Worn();
        int slot = -1;
        long lookAgain;
        long lastHit;
        // The last blow's factor, the same for all it strikes.
        @Nullable private Object blow;
        private boolean blowOff;
        private double factor = 1;
        // What the last attack did before armor, to whom and when.
        private float amount;
        @Nullable private Entity met;
        private long metAt;
        // The last blow that the traits have counted.
        @Nullable private Object counted;
        @Nullable private Last last;
        final Map<UUID, Long> foes = new HashMap<>();
        List<TraitMessage.Shown> shown = List.of();
        final Map<Worn.Active, TraitMessage.Event> news = new HashMap<>();
        long toldAt;

        Body(ServerPlayer player, long now) {
            this.player = player;
            lastHit = now;
        }

        List<Worn> all() {
            return List.of(weapon, armor);
        }
    }

    public static void register() {
        Metals.register();
        PayloadTypeRegistry.playS2C().register(TraitMessage.TYPE, TraitMessage.CODEC);
        RollChange.provide(Traits::roll);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            any = Metals.any(server.registryAccess());
            Metals.report(server.registryAccess());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            any = false;
            PLAYERS.clear();
            Shadows.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(PERF.server(Traits::tick));
        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> PLAYERS.remove(handler.player.getUUID()));
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            Body body = any ? PLAYERS.get(entity.getUUID()) : null;
            if (body != null && body.player == entity && !body.shown.isEmpty()) {
                send(viewer, new TraitMessage(entity.getId(), body.shown));
            }
        });
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            if (attacker instanceof ServerPlayer player) {
                Volley.weapon(player)
                        .ifPresentOrElse(
                                weapon -> shotHit(player, weapon, target),
                                () -> hit(player, target, damage, heavy));
            }
        });
        CombatSignals.ROLL.register(
                (player, start, direction) -> happens(player, TraitEvent.ROLL, 1, null, start));
        CombatSignals.COMBO.register((player, last, full) ->
                happens(
                        player,
                        full ? TraitEvent.FULL_COMBO : TraitEvent.BROKEN_COMBO,
                        1,
                        last,
                        player.position()));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, damage) -> {
            Body body = attacking;
            if (body != null && source.getDirectEntity() == body.player) {
                body.amount = damage;
                body.met = entity;
                body.metAt = now(body.player);
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer player
                    && taken > 0
                    && source.getEntity() != null
                    && source.getEntity() != player) {
                happens(player, TraitEvent.HURT, 1, null, player.position());
            }
        });
    }

    private static long now(ServerPlayer player) {
        return player.server.getTickCount();
    }

    /** Null if this player has no trait at work. */
    @Nullable
    private static Body active(ServerPlayer player) {
        if (!any) {
            return null;
        }
        Body body = PLAYERS.get(player.getUUID());
        if (body == null || body.player != player || Downed.is(player)) {
            return null;
        }
        // A weapon taken up in this tick counts at once, or its price could be dodged.
        look(body, now(player));
        long now = now(player);
        return body.weapon.idle(now) && body.armor.idle(now) ? null : body;
    }

    private static double healthLost(ServerPlayer player) {
        return Math.clamp(1 - player.getHealth() / player.getMaxHealth(), 0, 1);
    }

    // What the hands and the body carry

    /** What a side is made of. Equal as long as it is the same piece in the same place. */
    private record Weapon(
            int slot,
            Item main,
            Item off,
            Map<ResourceLocation, Double> mainMetals,
            Map<ResourceLocation, Double> offMetals) {}

    private static void look(Body body, long now) {
        Inventory inventory = body.player.getInventory();
        ItemStack[] seen = body.seen;
        ItemStack main = inventory.items.get(inventory.selected);
        ItemStack off = inventory.offhand.getFirst();
        // The stacks themselves: this is asked for everybody, every tick.
        if (now < body.lookAgain
                && body.slot == inventory.selected
                && seen[0] == main
                && seen[1] == off
                && seen[2] == inventory.armor.get(0)
                && seen[3] == inventory.armor.get(1)
                && seen[4] == inventory.armor.get(2)
                && seen[5] == inventory.armor.get(3)) {
            return;
        }
        body.lookAgain = now + LOOK_AGAIN;
        body.slot = inventory.selected;
        seen[0] = main;
        seen[1] = off;
        for (int i = 0; i < 4; i++) {
            seen[i + 2] = inventory.armor.get(i);
        }
        var registries = body.player.registryAccess();
        boolean engine = CombatSignals.isActive();
        double lost = healthLost(body.player);
        boolean pair = DualWield.paired(body.player);
        Map<ResourceLocation, Double> mainMetals = held(main, registries);
        Map<ResourceLocation, Double> offMetals = pair ? held(off, registries) : null;
        body.weapon.change(
                new Weapon(
                        inventory.selected,
                        main.getItem(),
                        pair ? off.getItem() : null,
                        mainMetals,
                        offMetals),
                mainMetals,
                offMetals,
                1,
                id -> Metals.trait(registries, id),
                trait -> trait.weapon().rule(engine),
                lost,
                now);
        Map<ResourceLocation, Double> worn = new HashMap<>();
        for (ItemStack piece : inventory.armor) {
            Metals.of(piece, registries).forEach((id, share) -> worn.merge(id, share, Double::sum));
        }
        body.armor.change(
                worn,
                worn,
                null,
                0.25,
                id -> Metals.trait(registries, id),
                trait -> trait.armor().rule(engine),
                lost,
                now);
    }

    private static Map<ResourceLocation, Double> held(
            ItemStack stack, net.minecraft.core.HolderLookup.Provider registries) {
        // Armor in the hand is no weapon.
        return stack.getItem() instanceof ArmorItem ? Map.of() : Metals.of(stack, registries);
    }

    // What the traits change

    /** Does a player's attack on somebody, with the damage that their traits make of it. */
    public static boolean attack(ServerPlayer player, float damage, Attack attack) {
        Body body = active(player);
        if (body == null) {
            return attack.hurt(damage);
        }
        Body before = attacking;
        attacking = body;
        try {
            return attack.hurt((float) (damage * factor(body)));
        } finally {
            attacking = before;
        }
    }

    /**
     * What the traits make of a shot's damage. Settled as it is let go, so the arrow keeps it.
     *
     * @param weapon the stack itself. One that isn't in the main hand has no trait
     */
    public static double shot(ServerPlayer player, ItemStack weapon) {
        Body body = active(player);
        if (body == null) {
            return 1;
        }
        long now = now(player);
        double lost = healthLost(player);
        double dealt = body.armor.sum(lost, now).dealt();
        if (weapon == player.getMainHandItem()) {
            dealt += body.weapon.sum(false, lost, now).dealt();
        }
        return Limits.dealt(dealt);
    }

    @FunctionalInterface
    public interface Attack {
        boolean hurt(float damage);
    }

    private static boolean strikesWithOff(ServerPlayer player) {
        ItemStack off = player.getInventory().offhand.getFirst();
        return !off.isEmpty() && DualWield.striking(player).filter(s -> s == off).isPresent();
    }

    /** Equal for all hits of one blow. */
    private static Object blow(ServerPlayer player) {
        Object now = OneBlow.now();
        return now == null ? (Object) now(player) : now;
    }

    private static double factor(Body body) {
        Object blow = blow(body.player);
        boolean off = strikesWithOff(body.player);
        if (!blow.equals(body.blow) || off != body.blowOff) {
            long now = now(body.player);
            double lost = healthLost(body.player);
            body.blow = blow;
            body.blowOff = off;
            body.factor =
                    Limits.dealt(
                            body.weapon.sum(off, lost, now).dealt()
                                    + body.armor.sum(lost, now).dealt());
        }
        return body.factor;
    }

    private static Worn.Sum sum(Body body) {
        long now = now(body.player);
        double lost = healthLost(body.player);
        return body.weapon.sum(lost, now).plus(body.armor.sum(lost, now));
    }

    public static float taken(ServerPlayer player, DamageSource source, float damage) {
        Body body = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? null : active(player);
        return body == null ? damage : (float) (damage * Limits.taken(sum(body).taken()));
    }

    public static float healed(ServerPlayer player, float health) {
        Body body = active(player);
        return body == null ? health : (float) (health * Limits.healing(sum(body).healing()));
    }

    private static RollChange roll(ServerPlayer player) {
        Body body = active(player);
        if (body == null) {
            return RollChange.NONE;
        }
        long now = now(player);
        double more = body.weapon.moreRolls(now) + body.armor.moreRolls(now);
        return new RollChange(Limits.rollCost(sum(body).rollCost()), more >= 1 - TINY);
    }

    // What the traits react to

    /** A hit without the combat engine. */
    public static void vanillaHit(ServerPlayer player, LivingEntity target, float damage) {
        if (!CombatSignals.isActive()) {
            hit(player, target, damage, false);
        }
    }

    private static void hit(ServerPlayer player, LivingEntity target, float damage, boolean heavy) {
        Body body = active(player);
        if (body == null) {
            return;
        }
        long now = now(player);
        Object blow = blow(player);
        boolean off = strikesWithOff(player);
        // A hit that was no attack, such as of another mod, counts as what it took.
        float amount = body.met == target && body.metAt == now ? body.amount : damage;
        double whole = amount / factor(body);
        for (Worn worn : body.all()) {
            for (Worn.Active metal : worn.metals()) {
                // A heavy attack is in no combo, so what it kept would add to the next one.
                if (!heavy && worn.gains(now) && metal.rule.store().isPresent()) {
                    Rule.Store store = metal.rule.store().get();
                    double share = worn == body.weapon ? metal.of(off) : metal.share;
                    if (share > 0) {
                        metal.state.keep(store, blow, whole * store.part() * share, whole);
                    }
                }
            }
        }
        body.foes.put(target.getUUID(), now);
        body.lastHit = now;
        // One blow through a crowd is one hit.
        if (!blow.equals(body.counted)) {
            body.counted = blow;
            body.last =
                    new Last(
                            player.serverLevel(),
                            now,
                            amount,
                            player.position(),
                            player.getLookAngle());
            happens(body, TraitEvent.HIT, HitShare.of(player), target, player.position());
        }
    }

    /**
     * A volley's first arrow that hurt somebody. It is a hit like others, but as shots are in no
     * combo, nothing is stored of it and no shadow repeats it.
     */
    private static void shotHit(ServerPlayer player, ItemStack shot, LivingEntity target) {
        Body body = active(player);
        if (body == null) {
            return;
        }
        long now = now(player);
        body.foes.put(target.getUUID(), now);
        body.lastHit = now;
        // The bow may have been put away since, and another weapon gains nothing by it.
        ItemStack main = player.getMainHandItem();
        var registries = player.registryAccess();
        boolean still =
                main.is(shot.getItem()) && held(main, registries).equals(held(shot, registries));
        happens(
                body,
                still ? body.all() : List.of(body.armor),
                TraitEvent.HIT,
                1,
                target,
                player.position());
    }

    private static void happens(
            ServerPlayer player,
            TraitEvent event,
            double counts,
            @Nullable LivingEntity target,
            Vec3 place) {
        Body body = active(player);
        if (body != null) {
            happens(body, event, counts, target, place);
        }
    }

    private static void happens(
            Body body, TraitEvent event, double counts, @Nullable LivingEntity target, Vec3 place) {
        happens(body, body.all(), event, counts, target, place);
    }

    private static void happens(
            Body body,
            List<Worn> sides,
            TraitEvent event,
            double counts,
            @Nullable LivingEntity target,
            Vec3 place) {
        long now = now(body.player);
        boolean repeated = false;
        for (Worn worn : sides) {
            if (!worn.gains(now)) {
                continue;
            }
            for (Worn.Active metal : worn.metals()) {
                Rule rule = metal.rule;
                double level = metal.state.level(rule, now);
                double stored = metal.state.stored();
                if (rule.shadow().filter(shadow -> shadow.on() == event).isPresent()
                        && (rule.charge().isEmpty() || level >= 1 - TINY)) {
                    repeated |= shadow(body, metal, rule.shadow().get(), place, now);
                }
                if (stored > 0 && rule.store().filter(s -> s.on() == event).isPresent()) {
                    release(body, target, metal, metal.state.release(rule.store().get()));
                    body.news.put(metal, TraitMessage.Event.RELEASED);
                    stored = 0;
                }
                metal.state.on(rule, event, counts, now);
                boolean emptied =
                        rule.charge().filter(c -> c.lost().contains(event)).isPresent()
                                && level > 0;
                if (emptied || stored > 0 && metal.state.stored() == 0) {
                    lost(body, metal);
                }
            }
        }
        if (repeated) {
            // Each blow is repeated once.
            body.last = null;
        }
    }

    private static void lost(Body body, Worn.Active metal) {
        body.news.put(metal, TraitMessage.Event.LOST);
        ServerPlayer player = body.player;
        player.serverLevel()
                .playSound(
                        null,
                        player.getX(),
                        player.getY() + 1,
                        player.getZ(),
                        SoundEvents.AMETHYST_CLUSTER_BREAK,
                        SoundSource.PLAYERS,
                        0.5F,
                        0.6F);
    }

    private static boolean shadow(
            Body body, Worn.Active metal, Rule.Shadow shadow, Vec3 place, long now) {
        Last last = body.last;
        if (last == null
                || last.level != body.player.serverLevel()
                || now - last.at > REMEMBERED
                || metal.share <= 0) {
            return false;
        }
        Shadows.leave(
                body.player,
                place,
                last.look,
                last.damage * shadow.damage() * metal.share,
                metal.trait.color().getValue(),
                target -> foe(body, target),
                now + Math.round(shadow.seconds() * 20));
        return true;
    }

    /** Whom a trait may strike by itself: enemies, and whoever the player fights anyway. */
    private static boolean foe(Body body, LivingEntity target) {
        return target instanceof Enemy || body.foes.containsKey(target.getUUID());
    }

    /** Onto whom the combo hit last, or else the nearest that the player fights. */
    private static void release(
            Body body, @Nullable LivingEntity last, Worn.Active metal, double damage) {
        ServerPlayer player = body.player;
        LivingEntity target = last;
        if (target == null || !inReach(player, target)) {
            target = null;
            for (UUID id : body.foes.keySet()) {
                Entity foe = player.serverLevel().getEntity(id);
                if (foe instanceof LivingEntity living
                        && inReach(player, living)
                        && (target == null
                                || player.distanceToSqr(living) < player.distanceToSqr(target))) {
                    target = living;
                }
            }
        }
        if (target == null) {
            return;
        }
        int color = metal.trait.color().getValue();
        double height = target.getBbHeight();
        double wide = target.getBbWidth() / 2 + 0.2;
        for (int i = 0; i < 20; i++) {
            double turn = Math.PI * 2 * i / 20;
            player.serverLevel()
                    .sendParticles(
                            Shadows.dust(color, 1.1F),
                            target.getX() + Math.cos(turn) * wide,
                            target.getY() + height * 0.55,
                            target.getZ() + Math.sin(turn) * wide,
                            0,
                            Math.cos(turn),
                            0.25,
                            Math.sin(turn),
                            0.35);
        }
        player.serverLevel()
                .playSound(
                        null,
                        target.getX(),
                        target.getY() + height / 2,
                        target.getZ(),
                        SoundEvents.AMETHYST_BLOCK_RESONATE,
                        SoundSource.PLAYERS,
                        1.2F,
                        0.6F);
        blow(player, target, (float) damage);
    }

    private static boolean inReach(ServerPlayer player, LivingEntity target) {
        return target.isAlive()
                && target.level() == player.level()
                && target.distanceToSqr(player) <= RELEASE_REACH * RELEASE_REACH;
    }

    /** A trait's own blow. It is no hit, for traits as for effects. */
    static void blow(ServerPlayer player, LivingEntity target, float damage) {
        EffectEngine.damage(player, target, damage, BLOW);
    }

    // Every tick

    private static void tick(MinecraftServer server) {
        if (any) {
            tick(server.getPlayerList().getPlayers(), server.getTickCount());
        }
    }

    private static void tick(List<ServerPlayer> players, long now) {
        for (ServerPlayer player : players) {
            Body body = PLAYERS.get(player.getUUID());
            if (body == null || body.player != player) {
                body = new Body(player, now);
                PLAYERS.put(player.getUUID(), body);
            }
            if (!player.isAlive() || Downed.is(player)) {
                if (!body.shown.isEmpty()) {
                    tell(body, List.of());
                }
                // Nothing of it is there when they get up again.
                PLAYERS.put(player.getUUID(), new Body(player, now));
                continue;
            }
            look(body, now);
            if (!body.weapon.idle(now) || !body.armor.idle(now)) {
                if (now > body.lastHit && (now - body.lastHit) % REST == 0) {
                    happens(body, TraitEvent.REST, 1, null, player.position());
                }
                if (!body.foes.isEmpty() && now % LOOK_AGAIN == 0) {
                    body.foes.values().removeIf(at -> now - at > REMEMBERED);
                }
            }
            if (now - body.toldAt >= TELL) {
                show(body, now);
            }
        }
        Shadows.tick(now);
    }

    private static void show(Body body, long now) {
        if (body.news.isEmpty()
                && body.shown.isEmpty()
                && calm(body.weapon, now)
                && calm(body.armor, now)) {
            return;
        }
        List<TraitMessage.Shown> next = new ArrayList<>();
        boolean news = false;
        for (Worn worn : body.all()) {
            for (Worn.Active metal : worn.metals()) {
                boolean stores = metal.rule.store().isPresent();
                double level =
                        stores
                                ? metal.state.filled(metal.rule.store().get())
                                : metal.state.level(metal.rule, now);
                int steps = (int) Math.ceil(level * TraitMessage.MOST - TINY);
                TraitMessage.Event event = body.news.getOrDefault(metal, TraitMessage.Event.NONE);
                news |= event != TraitMessage.Event.NONE;
                if (steps > 0 || event != TraitMessage.Event.NONE) {
                    next.add(
                            new TraitMessage.Shown(
                                    metal.trait.color().getValue(),
                                    worn == body.weapon,
                                    stores,
                                    Math.clamp(steps, 0, TraitMessage.MOST),
                                    event));
                }
            }
        }
        body.news.clear();
        List<TraitMessage.Shown> calm =
                next.stream()
                        .map(TraitMessage.Shown::calm)
                        .filter(shown -> shown.level() > 0)
                        .toList();
        if (news || !calm.equals(body.shown)) {
            tell(body, next);
            body.shown = calm;
            body.toldAt = now;
        }
    }

    private static boolean calm(Worn worn, long now) {
        for (Worn.Active metal : worn.metals()) {
            if (metal.state.level(metal.rule, now) > 0 || metal.state.stored() > 0) {
                return false;
            }
        }
        return true;
    }

    private static void tell(Body body, List<TraitMessage.Shown> traits) {
        TraitMessage message = new TraitMessage(body.player.getId(), traits);
        send(body.player, message);
        PlayerLookup.tracking(body.player).forEach(viewer -> send(viewer, message));
    }

    private static void send(ServerPlayer viewer, TraitMessage message) {
        if (ServerPlayNetworking.canSend(viewer, TraitMessage.TYPE)) {
            ServerPlayNetworking.send(viewer, message);
        }
    }

    /** What everybody sees of a player's traits, for tests. */
    public static List<TraitMessage.Shown> shown(ServerPlayer player) {
        Body body = PLAYERS.get(player.getUUID());
        return body == null || body.player != player ? List.of() : body.shown;
    }
}
