package io.github.virtuouz.slop.bosses.client.giant;

import io.github.virtuouz.slop.bosses.giant.GiantMessages;
import io.github.virtuouz.slop.bosses.giant.GiantMotion;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The giant as this player's game knows her. */
final class ClientGiant {
    // Farther off than this she is put right at once.
    private static final float LOST = 20;

    final ClientLevel level;
    final Vec3 middle;
    GiantMotion motion;

    /** How far the shock of her fist reaches. */
    float shock;

    @Nullable GiantMark mark;
    private float behind;
    private float pace = 1;

    ClientGiant(ClientLevel level, GiantMessages.Moves message) {
        this.level = level;
        middle = message.middle();
        motion = message.motion();
        shock = message.shock();
    }

    /** A new move, or the same one told again. */
    void take(GiantMessages.Moves message) {
        GiantMotion next = message.motion();
        shock = message.shock();
        // Her breath goes on as it was seen, or she would twitch by what the message was late.
        float clock =
                Math.abs(next.clock() - motion.clock()) > LOST ? next.clock() : motion.clock();
        motion =
                new GiantMotion(
                        next.move(),
                        next.side(),
                        next.age(),
                        clock,
                        motion.hurtAge(),
                        next.from(),
                        next.speed(),
                        next.ends(),
                        next.floor(),
                        next.yaw(),
                        next.pitch());
        behind = 0;
        dropMark();
    }

    /** Its buffers have to be given back. */
    void dropMark() {
        if (mark != null) {
            mark.close();
            mark = null;
        }
    }

    void beat(GiantMessages.Beat beat) {
        behind = beat.age() - motion.age();
        if (Math.abs(behind) > LOST) {
            motion = motion.later(behind);
            behind = 0;
        }
    }

    void tick() {
        pace = GiantMotion.pace(behind);
        behind -= pace - 1;
        motion = motion.later(pace);
    }

    /** How she is between the last tick and the next. */
    float ahead(float partialTick) {
        return (partialTick - 1) * pace;
    }
}
