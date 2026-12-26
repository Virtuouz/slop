package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.effect.Foes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Where a thrown ender pearl lands, the enemies around are drawn together. Never bosses or players.
 *
 * @param blocks how far it reaches
 * @param seconds how long it draws
 */
public record LittleDoom(List<Double> blocks, List<Double> seconds) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("draw_together");
    static final MapCodec<LittleDoom> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("blocks", 1, 32)
                                            .fieldOf("blocks")
                                            .forGetter(LittleDoom::blocks),
                                    TrimRules.steps("seconds", 0.1, 10)
                                            .fieldOf("seconds")
                                            .forGetter(LittleDoom::seconds))
                            .apply(i, LittleDoom::new));

    // Closer they would only shake.
    private static final double THERE = 1;
    private static final double FASTEST = 0.6;
    private static final DustParticleOptions NIGHT =
            new DustParticleOptions(new Vector3f(0.42F, 0.20F, 0.78F), 1.1F);
    private static final DustParticleOptions GOLD =
            new DustParticleOptions(new Vector3f(0.95F, 0.76F, 0.32F), 0.7F);
    private static final DustParticleOptions CORE =
            new DustParticleOptions(new Vector3f(0.03F, 0.01F, 0.06F), 2.2F);

    private record Pull(
            ServerPlayer owner, ServerLevel level, Vec3 at, double blocks, int from, int until) {}

    private static final List<Pull> PULLS = new ArrayList<>();

    static void register() {
        TrimRules.register(ID, CODEC);
        ServerTickEvents.END_SERVER_TICK.register(WornTrims.PERF.server(LittleDoom::tick));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PULLS.clear());
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, value(step), RuleText.number(seconds, step));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.number(blocks, step));
    }

    /** A pearl of this player lands here. */
    public static void land(ServerPlayer player, ServerLevel level, Vec3 at) {
        Trims.rule(player, LittleDoom.class)
                .ifPresent(active -> {
                    int now = level.getServer().getTickCount();
                    int step = active.step();
                    // One at a time, or two would tear at the same mobs.
                    PULLS.removeIf(pull -> pull.owner == player);
                    PULLS.add(
                            new Pull(
                                    player,
                                    level,
                                    at,
                                    active.rule().blocks.get(step - 1),
                                    now,
                                    now
                                            + (int)
                                                    Math.round(
                                                            active.rule().seconds.get(step - 1)
                                                                    * 20)));
                    level.playSound(
                            null,
                            at.x,
                            at.y,
                            at.z,
                            SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                            SoundSource.PLAYERS,
                            0.7F,
                            0.6F);
                });
    }

    private static void tick(MinecraftServer server) {
        if (PULLS.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        PULLS.removeIf(
                pull -> now >= pull.until || pull.owner.hasDisconnected() || !pull.owner.isAlive());
        for (Pull pull : PULLS) {
            for (LivingEntity foe :
                    Foes.near(pull.owner, pull.level, pull.at, pull.blocks, Optional.empty())) {
                draw(pull, foe);
            }
            show(pull, now - pull.from);
        }
    }

    private static void draw(Pull pull, LivingEntity foe) {
        if (foe instanceof Player
                || foe.isPassenger()
                || io.github.virtuouz.slop.core.api.gear.effect.Effects.isBoss(foe)) {
            return;
        }
        double gives = 1 - foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        Vec3 way = pull.at.subtract(foe.position());
        if (!foe.isNoGravity()) {
            way = way.multiply(1, 0, 1);
        }
        double far = way.length();
        if (gives <= 0) {
            return;
        }
        Vec3 now = foe.getDeltaMovement();
        Vec3 to =
                far <= THERE
                        ? Vec3.ZERO
                        : way.scale(Math.min(FASTEST, (far - THERE) * 0.5) / far * gives);
        foe.setDeltaMovement(to.x, foe.isNoGravity() ? to.y : now.y, to.z);
        foe.hasImpulse = true;
    }

    /** Rings that close, faster and faster, around something black. */
    private static void show(Pull pull, int age) {
        Vec3 middle = pull.at.add(0, 0.9, 0);
        Effects.cloud(pull.level, CORE, middle, 3, new Vec3(0.12, 0.12, 0.12), 0);
        for (int i = 0; i < 2; i++) {
            double part = 1 - (age / 12.0 + i * 0.5) % 1;
            Effects.ring(
                    pull.level,
                    i == 0 ? NIGHT : GOLD,
                    pull.at.add(0, 0.15 + 0.75 * (1 - part), 0),
                    Math.max(0.4, pull.blocks * part * part),
                    age * 0.35 + i,
                    (int) (8 + pull.blocks * 3 * part));
        }
        if (age % 3 == 0) {
            Effects.cloud(
                    pull.level,
                    ParticleTypes.REVERSE_PORTAL,
                    middle,
                    6,
                    new Vec3(0.3, 0.3, 0.3),
                    0.02);
        }
    }
}
