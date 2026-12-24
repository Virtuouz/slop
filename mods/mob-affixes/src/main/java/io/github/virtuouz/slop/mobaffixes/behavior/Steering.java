package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Mob;

/**
 * Keeps a mob's goals from choosing anything, so that whoever holds it can steer it with its
 * navigation, move control and look control. For bosses in a weak state, and for mobs they command.
 * It lets go by itself unless it is held every tick, so a lost holder leaves nobody frozen.
 */
public final class Steering {
    private static final AttachmentType<Long> UNTIL =
            AttachmentRegistry.create(SlopMobAffixes.id("steered_until"));

    private Steering() {}

    static void register() {
        // Loading the class registers the attachment.
    }

    static void hold(Mob mob) {
        mob.setAttached(UNTIL, mob.level().getGameTime() + 2);
    }

    public static boolean isHeld(Mob mob) {
        Long until = mob.getAttached(UNTIL);
        return until != null && until >= mob.level().getGameTime();
    }
}
