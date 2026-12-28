package io.github.virtuouz.slop.core.api.combat;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

/**
 * When a player last exchanged a blow: was struck by a creature or another player, also into a
 * shield, or struck another player, a monster or something that is after them. Falling, burning and
 * hunting are no fight. Death and leaving the game end it. On the server.
 */
public final class InCombat {
    private static final ResourceLocation FIRST =
            ResourceLocation.fromNamespaceAndPath("slop_core", "in_combat");
    private static final AttachmentType<Integer> LAST =
            AttachmentRegistry.create(
                    ResourceLocation.fromNamespaceAndPath("slop_core", "last_blow"));

    private InCombat() {}

    /** Whether the last blow is at most this many ticks ago. */
    public static boolean within(ServerPlayer player, int ticks) {
        Integer last = player.getAttached(LAST);
        return last != null && player.server.getTickCount() - last <= ticks;
    }

    /** For the core only. */
    public static void register() {
        // Before everybody else who hears of the blow and may ask here.
        ServerLivingEntityEvents.AFTER_DAMAGE.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        ServerLivingEntityEvents.AFTER_DEATH.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                FIRST, (victim, source, base, taken, blocked) -> blow(victim, source));
        // The event above leaves out the blow that kills.
        ServerLivingEntityEvents.AFTER_DEATH.register(FIRST, InCombat::blow);
    }

    private static void blow(LivingEntity victim, DamageSource source) {
        Entity by = source.getEntity();
        if (!(by instanceof LivingEntity) || by == victim) {
            return;
        }
        if (victim instanceof ServerPlayer player) {
            note(player);
        }
        if (by instanceof ServerPlayer player
                && (victim instanceof ServerPlayer
                        || victim instanceof Enemy
                        || victim instanceof Mob mob && mob.getTarget() == player)) {
            note(player);
        }
    }

    private static void note(ServerPlayer player) {
        player.setAttached(LAST, player.server.getTickCount());
    }
}
