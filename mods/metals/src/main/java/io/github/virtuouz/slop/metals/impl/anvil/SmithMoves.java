package io.github.virtuouz.slop.metals.impl.anvil;

import io.github.virtuouz.slop.core.api.body.BodyMoves;
import io.github.virtuouz.slop.core.api.body.BodyMoves.Move;
import io.github.virtuouz.slop.metals.SlopMetals;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * What the body of somebody at an anvil does, for a mod that draws it. Worked out from the metal
 * itself, so sparks and sound come as the hammer lands. In common code so that tests can ask, but
 * only players' games use it.
 */
public final class SmithMoves {
    /** The hammer goes up again and waits there for the beat. */
    public static final ResourceLocation RAISE = SlopMetals.id("hammer_raise");

    /** The same after a miss, off which it bounces to the side. */
    public static final ResourceLocation BOUNCE = SlopMetals.id("hammer_bounce");

    /** It falls, and stays down until the next one of these. */
    public static final ResourceLocation STRIKE = SlopMetals.id("hammer_strike");

    // As far as anybody works metal.
    private static final double FAR = 6;

    private SmithMoves() {}

    /** In a player's game. */
    public static void register() {
        BodyMoves.when(SlopMetals.id("hammering"), 0, SmithMoves::of);
    }

    /** The metal this player works, or null. */
    @Nullable
    public static Workpiece piece(Player player) {
        AABB near = player.getBoundingBox().inflate(FAR);
        for (Workpiece piece : player.level().getEntitiesOfClass(Workpiece.class, near)) {
            if (piece.isSmith(player)) {
                return piece;
            }
        }
        return null;
    }

    /** Whether the hammer is in their hand: until it has rested on the finished piece. */
    public static boolean hammers(Player player) {
        return of(player) != null;
    }

    @Nullable
    static Move of(Player player) {
        Workpiece piece = player.isAlive() ? piece(player) : null;
        if (piece == null) {
            return null;
        }
        int falling = piece.falling();
        if (falling >= 0) {
            return new Move(STRIKE, falling);
        }
        double finished = piece.sinceFinished(0);
        if (finished >= 0) {
            // The hammer rests on the finished piece, and goes down with it.
            return finished < Workpiece.COOLS / 2.0
                    ? new Move(STRIKE, Rhythm.STRIKE + finished)
                    : null;
        }
        return new Move(piece.landedWell() ? RAISE : BOUNCE, piece.sinceLanding(0));
    }
}
