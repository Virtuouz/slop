package io.github.virtuouz.slop.armor.impl.gem;

import io.github.virtuouz.slop.core.api.effect.Effects;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What a player sees and hears when a gem works, and what its texts share. */
final class GemSigns {
    private GemSigns() {}

    /** A line over the hotbar: {@code gem.<gem>.<key>}. */
    static void message(Player player, ResourceLocation gem, String key, Object... values) {
        player.displayClientMessage(Component.translatable(key(gem) + "." + key, values), true);
    }

    static void resting(ServerPlayer player, ResourceLocation gem, int until) {
        int left = until - player.server.getTickCount();
        message(player, gem, "resting", Math.max(1, (left + 19) / 20));
    }

    static String key(ResourceLocation gem) {
        return gem.toLanguageKey("gem");
    }

    static Component line(ResourceLocation gem, int line, Object... values) {
        return Component.translatable(key(gem) + "." + line, values);
    }

    static void sound(Entity at, SoundEvent sound, float volume, float pitch) {
        at.level()
                .playSound(
                        null,
                        at.getX(),
                        at.getY(),
                        at.getZ(),
                        sound,
                        SoundSource.PLAYERS,
                        volume,
                        pitch);
    }

    static DustParticleOptions dust(int color, float size) {
        return new DustParticleOptions(
                new Vector3f(
                        (color >> 16 & 0xFF) / 255F,
                        (color >> 8 & 0xFF) / 255F,
                        (color & 0xFF) / 255F),
                size);
    }

    /** Motes in the gem's color all over somebody. */
    static void around(ServerPlayer owner, Entity at, int color, int count) {
        Effects.cloud(
                owner.serverLevel(),
                dust(color, 1),
                at.position().add(0, at.getBbHeight() / 2, 0),
                count,
                new Vec3(at.getBbWidth() * 0.45, at.getBbHeight() * 0.25, at.getBbWidth() * 0.45),
                0);
    }

    /** Somebody or something struck: no fall, fire, hunger or poison, and nothing shared. */
    static boolean isHit(DamageSource source) {
        return source.getEntity() != null && !(source instanceof SharedVein.Shared);
    }

    static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    /** One decimal, and none for whole numbers. */
    static String text(double value) {
        double shown = Math.round(value * 10) / 10.0;
        return shown == Math.rint(shown) ? Long.toString((long) shown) : Double.toString(shown);
    }

    static String percent(double part) {
        return text(part * 100);
    }
}
