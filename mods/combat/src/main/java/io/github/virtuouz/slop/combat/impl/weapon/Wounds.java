package io.github.virtuouz.slop.combat.impl.weapon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Already mitigated health losses. World time continues while the bearer is away. */
public final class Wounds {
    private Wounds() {}

    public record Entry(UUID source, float amount) {
        static final Codec<Entry> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        UUIDUtil.CODEC.fieldOf("source").forGetter(Entry::source),
                                        Codec.FLOAT.fieldOf("amount").forGetter(Entry::amount))
                                .apply(i, Entry::new));
    }

    public record View(long due, float debt, int links, long recovery) {
        static final View EMPTY = new View(0, 0, 0, 0);
        static final Codec<View> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.LONG.fieldOf("due").forGetter(View::due),
                                        Codec.FLOAT.fieldOf("debt").forGetter(View::debt),
                                        Codec.INT.fieldOf("links").forGetter(View::links),
                                        Codec.LONG.fieldOf("recovery").forGetter(View::recovery))
                                .apply(i, View::new));
    }

    private static final AttachmentType<List<Entry>> BOOK =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:wounds"),
                    b -> b.persistent(Entry.CODEC.listOf()));
    private static final AttachmentType<View> VIEW =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:wound_view"),
                    b ->
                            b.persistent(View.CODEC)
                                    .syncWith(
                                            StreamCodec.composite(
                                                    ByteBufCodecs.VAR_LONG,
                                                    View::due,
                                                    ByteBufCodecs.FLOAT,
                                                    View::debt,
                                                    ByteBufCodecs.VAR_INT,
                                                    View::links,
                                                    ByteBufCodecs.VAR_LONG,
                                                    View::recovery,
                                                    View::new),
                                            AttachmentSyncPredicate.all()));

    private record Ease(long start, float from, float to) {}

    private static final AttachmentType<Ease> LEAN =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:wound_lean"),
                    b ->
                            b.syncWith(
                                    StreamCodec.composite(
                                            ByteBufCodecs.VAR_LONG,
                                            Ease::start,
                                            ByteBufCodecs.FLOAT,
                                            Ease::from,
                                            ByteBufCodecs.FLOAT,
                                            Ease::to,
                                            Ease::new),
                                    AttachmentSyncPredicate.all()));

    public static float weight(LivingEntity body, double partial) {
        var e = body.getAttached(LEAN);
        if (e == null) return Math.clamp(view(body).debt / 8, 0, 1);
        double t = Math.clamp((body.level().getGameTime() - e.start + partial) / 2.7, 0, 1);
        return (float) (e.from + (e.to - e.from) * t * t * (3 - 2 * t));
    }

    public static float recoil(LivingEntity body, float partial) {
        var e = body.getAttached(LEAN);
        if (e == null || e.from >= e.to) return 0;
        return (float)
                Math.sin(
                        Math.PI
                                * Math.clamp(
                                        (body.level().getGameTime() - e.start + partial) / 3,
                                        0,
                                        1));
    }

    private static void publish(ServerPlayer body, View next) {
        if (next.debt != view(body).debt)
            body.setAttached(
                    LEAN,
                    new Ease(
                            body.level().getGameTime(),
                            weight(body, 0),
                            Math.clamp(next.debt / 8, 0, 1)));
        body.setAttached(VIEW, next);
    }

    /** Forward and down movement of the neck on a twelve pixel trunk. */
    public static net.minecraft.world.phys.Vec3 offset(float factor, double yaw) {
        double angle = Math.toRadians(13 * factor);
        double forward = .703125 * Math.sin(angle);
        return new net.minecraft.world.phys.Vec3(
                -forward * Math.sin(Math.toRadians(yaw)),
                -.07 * factor + .703125 * (Math.cos(angle) - 1),
                forward * Math.cos(Math.toRadians(yaw)));
    }

    public static io.github.virtuouz.slop.combat.impl.move.Footing sweep(
            LivingEntity body, io.github.virtuouz.slop.combat.impl.move.Footing f) {
        var a = f.from();
        var b = f.to();
        var u = offset(weight(body, -1), a.yaw());
        var v = offset(weight(body, 0), b.yaw());
        return new io.github.virtuouz.slop.combat.impl.move.Footing(
                f.tick(),
                a.at(a.feet().add(u)),
                b.at(b.feet().add(v)),
                f.ground(),
                f.begin(),
                f.end(),
                f.requested());
    }

    public static View view(LivingEntity body) {
        return body.getAttachedOrElse(VIEW, View.EMPTY);
    }

    private static long now(LivingEntity body) {
        return body.getServer().overworld().getGameTime();
    }

    public static boolean recovering(ServerPlayer player) {
        return view(player).recovery > now(player);
    }

    private record Payment(int ticks, float amount, int links) {}

    private static final java.util.Map<ServerPlayer, List<Payment>> pending =
            new java.util.IdentityHashMap<>();

    // Damage during a trade always sees the state before that tick's contacts.
    public static void contact(ServerPlayer owner, int ticks, float amount, int links) {
        pending.computeIfAbsent(owner, key -> new ArrayList<>())
                .add(new Payment(ticks, amount, links));
    }

    private static void pay(ServerPlayer owner) {
        var payments = pending.remove(owner);
        if (payments != null) for (var p : payments) renew(owner, p.ticks, p.amount, p.links);
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                server -> List.copyOf(pending.keySet()).forEach(Wounds::pay));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> pay(handler.player));
        ServerTickEvents.START_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) settle(player);
        });
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> settle(handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((body, source) -> clear(body));
    }

    public static void clear(LivingEntity body) {
        pending.remove(body);
        body.removeAttached(LEAN);
        body.removeAttached(BOOK);
        body.removeAttached(VIEW);
    }

    public static float split(ServerPlayer bearer, DamageSource source, float loss, float portion) {
        var state = view(bearer);
        if (state.due <= now(bearer)
                || !(loss > 0)
                || !(portion > 0 && portion <= 1)
                || !(source.getEntity() instanceof LivingEntity attacker)
                || attacker == bearer
                || bearer.isAlliedTo(attacker)) return loss;
        var entries = new ArrayList<>(bearer.getAttachedOrElse(BOOK, List.of()));
        float amount = loss * portion;
        entries.add(new Entry(attacker.getUUID(), amount));
        bearer.setAttached(BOOK, List.copyOf(entries));
        publish(bearer, new View(state.due, state.debt + amount, state.links, 0));
        return loss - amount;
    }

    public static void renew(ServerPlayer bearer, int duration, float payment, int links) {
        if (!bearer.isAlive()) return;
        settle(bearer);
        if (!bearer.isAlive() || recovering(bearer)) return;
        var left = new ArrayList<Entry>();
        float debt = 0;
        for (Entry e : bearer.getAttachedOrElse(BOOK, List.of())) {
            float paid = Math.min(payment, e.amount);
            payment -= paid;
            if (e.amount > paid) {
                left.add(new Entry(e.source, e.amount - paid));
                debt += e.amount - paid;
            }
        }
        bearer.setAttached(BOOK, List.copyOf(left));
        publish(bearer, new View(now(bearer) + duration, debt, links, 0));
    }

    private static void settle(ServerPlayer body) {
        var state = view(body);
        // Keep the end timestamp through the visual rise. Inputs reopen at recovery itself.
        if (state.recovery > 0 && now(body) < state.recovery + 4) return;
        if (state == View.EMPTY || state.due > now(body) || recovering(body)) return;
        var entries = body.getAttachedOrElse(BOOK, List.of());
        clear(body);
        if (entries.isEmpty() || !body.isAlive()) return;
        for (var e : entries) {
            var attacker = body.serverLevel().getEntity(e.source);
            DamageSource source =
                    attacker instanceof Player p
                            ? body.damageSources().playerAttack(p)
                            : attacker instanceof LivingEntity mob
                                    ? body.damageSources().mobAttack(mob)
                                    : body.damageSources().generic();
            body.getCombatTracker().recordDamage(source, e.amount);
            body.setHealth(body.getHealth() - e.amount);
            if (!body.isAlive()) {
                body.die(source);
                return;
            }
        }
        Engine.stop(body);
        body.setAttached(VIEW, new View(0, 0, 0, now(body) + 12));
    }
}
