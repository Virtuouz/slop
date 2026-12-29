package io.github.virtuouz.slop.combat.client.effect;

import io.github.virtuouz.slop.combat.client.mixin.VoiceAccessor;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.effect.Flinches;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Holds back the red flash and the cry of whoever a move's blow struck, until the blade is seen to
 * arrive. The player's own pain never waits: whoever is struck must know at once.
 */
public final class Pain {
    // A sound comes from where the victim is on the server, a little off from where it is here.
    private static final double BESIDE = 1.5;

    private static final Flinches FLINCHES = new Flinches();
    private static double now;

    private Pain() {}

    /**
     * How far this game's picture is, before anything of it is drawn.
     *
     * @return whether somebody just turned red
     */
    public static boolean show(double time) {
        now = time;
        return FLINCHES.show(time);
    }

    /** A blow of a move met somebody, and is seen to arrive then. */
    public static void met(int attacker, int victim, double at) {
        FLINCHES.met(attacker, victim, at);
    }

    /** Whether somebody's pain isn't shown yet. Until then a killed one doesn't fall either. */
    public static boolean waits(Entity victim) {
        return victim.level().isClientSide && FLINCHES.waits(victim.getId());
    }

    public static void clear() {
        FLINCHES.clear();
    }

    /** Whether the hurt is shown later. */
    public static boolean flash(ClientboundDamageEventPacket packet) {
        Minecraft game = Minecraft.getInstance();
        ClientLevel level = game.level;
        // Struck by hand: arrows, thorns and flames have times of their own.
        if (level == null
                || packet.sourceCauseId() != packet.sourceDirectId()
                || ClientRuns.of(packet.sourceCauseId()) == null) {
            return false;
        }
        Entity victim = level.getEntity(packet.entityId());
        if (!(victim instanceof LivingEntity) || victim == game.player) {
            return false;
        }
        FLINCHES.hold(
                packet.sourceCauseId(),
                victim.getId(),
                now,
                () -> {
                    if (!victim.isRemoved() && victim.level() == game.level) {
                        victim.handleDamageEvent(packet.getSource(level));
                    }
                });
        return true;
    }

    /** Whether the sound is a cry that is heard later. */
    public static boolean cry(ClientboundSoundPacket packet) {
        Minecraft game = Minecraft.getInstance();
        ClientLevel level = game.level;
        if (level == null) {
            return false;
        }
        SoundEvent sound = packet.getSound().value();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity victim
                    && FLINCHES.waits(victim.getId())
                    && victim.distanceToSqr(packet.getX(), packet.getY(), packet.getZ())
                            < BESIDE * BESIDE
                    && voice(victim, sound)) {
                return FLINCHES.with(
                        victim.getId(),
                        () ->
                                level.playSeededSound(
                                        game.player,
                                        packet.getX(),
                                        packet.getY(),
                                        packet.getZ(),
                                        packet.getSound(),
                                        packet.getSource(),
                                        packet.getVolume(),
                                        packet.getPitch(),
                                        packet.getSeed()));
            }
        }
        return false;
    }

    private static boolean voice(LivingEntity body, SoundEvent sound) {
        VoiceAccessor voice = (VoiceAccessor) body;
        return sound.equals(voice.slop_combat$deathSound())
                || sound.equals(voice.slop_combat$hurtSound(body.damageSources().generic()));
    }
}
