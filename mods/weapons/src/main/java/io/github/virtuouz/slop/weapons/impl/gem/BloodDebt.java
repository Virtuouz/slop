package io.github.virtuouz.slop.weapons.impl.gem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import io.github.virtuouz.slop.weapons.mixin.LivingEntityAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Damage is held back, the owner's hits pay it off, and what is left then hits at once.
 *
 * <p>The debt belongs to the player and is saved with them, so it runs on whatever they hold and
 * waits while they are away. Only death ends it unpaid: it isn't copied to the respawned player.
 *
 * @param seconds how long damage is held
 * @param repaid the part of a hit's damage that pays debt off
 */
public record BloodDebt(double seconds, double repaid) implements GemBehavior {
    static final ResourceLocation ID = GemTypes.id("blood_debt");
    static final MapCodec<BloodDebt> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 0.05, 60)
                                            .fieldOf("seconds")
                                            .forGetter(BloodDebt::seconds),
                                    DataCodecs.number("repaid", 0, 10)
                                            .fieldOf("repaid")
                                            .forGetter(BloodDebt::repaid))
                            .apply(i, BloodDebt::new));

    /** Also the type of the bill itself, so that it isn't held a second time. */
    public static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, ID);

    private static final TagKey<DamageType> NOT_HELD =
            TagKey.create(Registries.DAMAGE_TYPE, GemTypes.id("not_held"));

    /** Damage not yet taken, and the ticks until it is. */
    public record Debt(float amount, int ticks) {
        static final Codec<Debt> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.FLOAT.fieldOf("amount").forGetter(Debt::amount),
                                        Codec.INT.fieldOf("ticks").forGetter(Debt::ticks))
                                .apply(i, Debt::new));
    }

    // Oldest first.
    private static AttachmentType<List<Debt>> debts;

    static void register() {
        debts = AttachmentRegistry.createPersistent(ID, Debt.CODEC.listOf());
    }

    /** All the player owes. */
    public static float owed(ServerPlayer player) {
        return (float)
                player.getAttachedOrElse(debts, List.<Debt>of()).stream()
                        .mapToDouble(Debt::amount)
                        .sum();
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public List<Component> describe() {
        return List.of(
                Component.translatable("gem.slop_weapons.blood_debt.1", text(seconds)),
                Component.translatable("gem.slop_weapons.blood_debt.2", text(repaid * 100)),
                Component.translatable("gem.slop_weapons.blood_debt.3"));
    }

    @Override
    public float damaged(GemContext gem, DamageSource source, float amount) {
        // The void and /kill, and the bill.
        if (!(amount > 0) || source.is(NOT_HELD)) {
            return amount;
        }
        ServerPlayer player = gem.owner();
        List<Debt> owed = new ArrayList<>(player.getAttachedOrElse(debts, List.<Debt>of()));
        int ticks = Math.max(1, (int) Math.round(seconds * 20));
        int last = owed.size() - 1;
        if (last >= 0 && owed.get(last).ticks() == ticks) {
            owed.set(last, new Debt(owed.get(last).amount() + amount, ticks));
        } else {
            owed.add(new Debt(amount, ticks));
        }
        player.setAttached(debts, List.copyOf(owed));
        GemParticles.around(player, GemParticles.DEBT_DRIP, 8);
        show(player, owed);
        return 0;
    }

    @Override
    public void hit(GemContext gem, LivingEntity target, float damage) {
        ServerPlayer player = gem.owner();
        List<Debt> owed = player.getAttached(debts);
        float paid = (float) (damage * repaid);
        if (owed == null || !(paid > 0)) {
            return;
        }
        List<Debt> left = new ArrayList<>();
        for (Debt debt : owed) {
            float part = Math.min(paid, debt.amount());
            paid -= part;
            // What is left of a float subtraction is no debt.
            if (debt.amount() - part > 0.001F) {
                left.add(new Debt(debt.amount() - part, debt.ticks()));
            }
        }
        store(player, left);
        GemParticles.around(player, GemParticles.DEBT_PAID, 3);
        sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.6F);
        if (left.isEmpty()) {
            message(player, Component.translatable("gem.slop_weapons.blood_debt.paid"));
        } else {
            show(player, left);
        }
    }

    static void tick(ServerPlayer player) {
        List<Debt> owed = player.getAttached(debts);
        if (owed == null || !player.isAlive()) {
            return;
        }
        // Creative mode, which only an operator can give, and then nothing hurts.
        if (player.getAbilities().invulnerable && !player.isSpectator()) {
            store(player, List.of());
            return;
        }
        List<Debt> waiting = new ArrayList<>();
        float due = 0;
        for (Debt debt : owed) {
            int ticks = Math.max(0, debt.ticks() - 1);
            if (ticks > 0) {
                waiting.add(new Debt(debt.amount(), ticks));
            } else {
                due += debt.amount();
            }
        }
        store(player, waiting);
        if (due > 0 && !collect(player, due)) {
            // Just joined, between worlds or rolling: it is asked for again.
            List<Debt> again = new ArrayList<>(player.getAttachedOrElse(debts, List.<Debt>of()));
            again.add(0, new Debt(due, 0));
            store(player, again);
        } else if (due == 0 && !waiting.isEmpty()) {
            if (player.tickCount % 10 == 0) {
                show(player, waiting);
                GemParticles.around(player, GemParticles.DEBT_DRIP, 2);
            }
        }
    }

    private static boolean collect(ServerPlayer player, float amount) {
        if (player.isChangingDimension() || player.isSpectator()) {
            return false;
        }
        DamageSource source = player.damageSources().source(DAMAGE);
        LivingEntityAccessor access = (LivingEntityAccessor) player;
        int protection = player.invulnerableTime;
        float lastHurt = access.slopWeapons$lastHurt();
        if (!player.hurt(source, amount)) {
            return false;
        }
        // The bill is no shield against what hits next.
        player.invulnerableTime = protection;
        access.slopWeapons$setLastHurt(lastHurt);
        GemParticles.around(player, GemParticles.DEBT_DRIP, 24);
        sound(player, SoundEvents.WITHER_HURT, 0.6F, 0.6F);
        return true;
    }

    private static void store(ServerPlayer player, List<Debt> owed) {
        if (owed.isEmpty()) {
            player.removeAttached(debts);
        } else {
            player.setAttached(debts, List.copyOf(owed));
        }
    }

    private static void show(ServerPlayer player, List<Debt> owed) {
        double sum = owed.stream().mapToDouble(Debt::amount).sum();
        int ticks = owed.stream().mapToInt(Debt::ticks).min().orElse(0);
        message(
                player,
                Component.translatable(
                        "gem.slop_weapons.blood_debt.owed",
                        String.format(Locale.ROOT, "%.1f", sum),
                        Mth.ceil(ticks / 20.0F)));
    }

    private static void message(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    private static void sound(
            ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        player.level()
                .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        sound,
                        SoundSource.PLAYERS,
                        volume,
                        pitch);
    }

    static String text(double value) {
        double shown = Math.round(value * 10) / 10.0;
        return shown == Math.rint(shown) ? Long.toString((long) shown) : Double.toString(shown);
    }
}
