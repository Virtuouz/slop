package io.github.virtuouz.slop.downed.impl;

import io.github.virtuouz.slop.core.api.body.BodyMoves;
import io.github.virtuouz.slop.core.api.body.BodyMoves.Move;
import io.github.virtuouz.slop.core.api.combat.MoveView;
import io.github.virtuouz.slop.downed.SlopDowned;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the bodies of those who are down and of their helpers do, for a mod that draws it. Worked
 * out from what a player's game is told anyway. Without such a mod nobody asks, and everybody has
 * the game's own poses. In common code so that tests can ask, but only players' games use it.
 */
public final class DownMoves {
    public static final ResourceLocation FALL = SlopDowned.id("fall");
    public static final ResourceLocation FALL_FROM_BEHIND = SlopDowned.id("fall_from_behind");
    public static final ResourceLocation CRAWL = SlopDowned.id("crawl");
    public static final ResourceLocation HELPED = SlopDowned.id("helped");
    public static final ResourceLocation HELP = SlopDowned.id("help");
    public static final ResourceLocation RISE = SlopDowned.id("rise");
    public static final ResourceLocation RISE_ALONE = SlopDowned.id("rise_alone");
    public static final ResourceLocation PULL = SlopDowned.id("pull");
    public static final ResourceLocation DIE = SlopDowned.id("die");

    /** How long falling and getting up take, in ticks. The files are drawn for that. */
    public static final int FALLS = 22;

    public static final int RISES = 26;

    private static final int RANK = 100;
    // Dead or up: the game hears of the one a moment after it hears that they aren't down any more.
    private static final int UNSURE = 3;
    // Whoever got up may go on at once, and then does. Before that they are still on the way.
    private static final int BUSY = 8;
    private static final double WALKS = 0.08;
    // Seconds that a message may be late for somebody who has just gone down.
    private static final float FRESH = 0.1F;
    // How much of the helping must be done for its end to be one, as far as this game knows.
    private static final double DONE = 0.75;

    private static final Map<UUID, Story> STORIES = new HashMap<>();

    /** One player's time on the ground. */
    private static final class Story {
        final long down;
        final boolean fresh;
        final boolean behind;
        SeenDown.Seen seen;
        long since;
        long up = -1;
        boolean pulled;
        // Whoever of the two has gone on with something else since.
        final Set<UUID> busy = new HashSet<>();

        Story(SeenDown.Seen seen, boolean behind) {
            this.seen = seen;
            this.down = seen.at();
            this.since = seen.at();
            this.fresh = seen.whole() - seen.left() < FRESH;
            this.behind = behind;
        }
    }

    private DownMoves() {}

    /** In a player's game. */
    public static void register(LongSupplier now) {
        BodyMoves.when(SlopDowned.id("down"), RANK, player -> of(player, now.getAsLong()));
    }

    public static void forget() {
        STORIES.clear();
    }

    /**
     * This game was told about somebody.
     *
     * @param player them, if they are in sight
     * @param seen what it was told, or null if they aren't down any more
     */
    public static void told(
            UUID id, @Nullable Player player, @Nullable SeenDown.Seen seen, long now) {
        Story story = STORIES.get(id);
        if (seen == null) {
            if (story != null && story.up < 0) {
                story.pulled = story.seen.paused() && done(story.seen, now) > DONE;
                story.up = now;
            }
            return;
        }
        if (story == null || story.up >= 0) {
            story = new Story(seen, player != null && fromBehind(player));
            STORIES.put(id, story);
        }
        if (story.seen.paused() != seen.paused()) {
            story.since = now;
        }
        story.seen = seen;
    }

    /** Where the blow came from that brought them down, as far as their game knows it. */
    private static boolean fromBehind(Player player) {
        var blow = player.getLastDamageSource();
        Vec3 from = blow == null ? null : blow.getSourcePosition();
        if (from == null) {
            return false;
        }
        Vec3 way = from.subtract(player.position());
        double yaw = Math.toRadians(player.yBodyRot);
        return -Math.sin(yaw) * way.x + Math.cos(yaw) * way.z < 0;
    }

    private static double done(SeenDown.Seen seen, long now) {
        return seen.takes() <= 0 ? 1 : seen.done() + (now - seen.at()) / 20.0 / seen.takes();
    }

    /** How much of their time is over, 0 to 1. */
    private static double gone(SeenDown.Seen seen, long now) {
        double since = seen.paused() ? 0 : (now - seen.at()) / 20.0;
        return seen.whole() <= 0 ? 0 : Math.clamp(1 - (seen.left() - since) / seen.whole(), 0, 1);
    }

    /** What this player's body does, or null if it has nothing to do with being down. */
    @Nullable
    public static Move of(Player player, long now) {
        if (STORIES.isEmpty()) {
            return null;
        }
        Story own = STORIES.get(player.getUUID());
        if (own != null) {
            Move move = down(player, own, now);
            if (move != null) {
                return move;
            }
            STORIES.remove(player.getUUID());
        }
        if (!player.isAlive()) {
            return null;
        }
        String name = player.getScoreboardName();
        for (var one : STORIES.entrySet()) {
            Story story = one.getValue();
            int place = story.seen.helpers().indexOf(name);
            Player other = place < 0 ? null : player.level().getPlayerByUUID(one.getKey());
            if (other == null || other == player) {
                continue;
            }
            if (story.up < 0) {
                return new Move(HELP, now - story.since, 0, other);
            }
            // One hand is enough. The others just get up.
            if (place == 0
                    && story.pulled
                    && rising(other, story, now)
                    && !goesOn(player, story, now)) {
                return new Move(PULL, now - story.up, 0, other);
            }
        }
        return null;
    }

    @Nullable
    private static Move down(Player player, Story story, long now) {
        double gone = gone(story.seen, now);
        if (story.up >= 0) {
            long up = now - story.up;
            if (player.isDeadOrDying()) {
                return new Move(DIE, up, 1, null);
            }
            if (!story.pulled && up < UNSURE) {
                return new Move(CRAWL, now - story.since, gone, null);
            }
            if (!rising(player, story, now)) {
                return null;
            }
            return story.pulled
                    ? new Move(RISE, up, 0, helper(player, story))
                    : new Move(RISE_ALONE, up - UNSURE, 0, null);
        }
        if (story.seen.paused()) {
            return new Move(HELPED, now - story.since, gone, helper(player, story));
        }
        if (story.fresh && now - story.down < FALLS) {
            return new Move(story.behind ? FALL_FROM_BEHIND : FALL, now - story.down);
        }
        return new Move(CRAWL, now - story.since, gone, null);
    }

    /** Whether somebody is on the way up, and does nothing else yet. */
    private static boolean rising(Player player, Story story, long now) {
        long up = now - story.up - (story.pulled ? 0 : UNSURE);
        // Under a low ceiling they go on crawling, as anybody would.
        return up < RISES
                && !(up > UNSURE && player.isVisuallySwimming())
                && !goesOn(player, story, now);
    }

    private static boolean goesOn(Player player, Story story, long now) {
        if (now - story.up < BUSY) {
            return false;
        }
        double x = player.getX() - player.xo;
        double z = player.getZ() - player.zo;
        if (player.swinging
                || player.isUsingItem()
                || MoveView.of(player).isPresent()
                || x * x + z * z > WALKS * WALKS) {
            story.busy.add(player.getUUID());
        }
        return story.busy.contains(player.getUUID());
    }

    @Nullable
    private static Player helper(Player player, Story story) {
        List<String> names = story.seen.helpers();
        for (String name : names) {
            for (Player other : player.level().players()) {
                if (other != player && other.getScoreboardName().equals(name)) {
                    return other;
                }
            }
        }
        return null;
    }
}
