package io.github.virtuouz.slop.bosses.client.sky;

import io.github.virtuouz.slop.bosses.sky.SkyPane;
import io.github.virtuouz.slop.bosses.sky.SkyPattern;
import io.github.virtuouz.slop.bosses.sky.SkyTimes;
import java.util.BitSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** One break as this player sees it, and what is left of it at a moment. */
final class SkyView implements AutoCloseable {
    /** Where its ticks come from: the scene's clock, or this game's own. */
    @FunctionalInterface
    interface Clock {
        float ticks(float partialTick);
    }

    /** The longest a piece is on its way back, in ticks. */
    private static final float RETURN_TICKS = 50;

    /** The share of the closing in which the pieces return; the cracks go after it. */
    private static final float PIECES_BACK = 0.7F;

    final SkyPane pane;
    final ClientLevel level;
    private final Clock clock;

    /** Takes the place of the clock once its scene is over. */
    Clock clockOverride;

    final SkyPattern pattern;
    final SkyTextures textures;
    SkyTimes times = SkyTimes.NONE;

    /** In ticks of this game: since when it fades because its scene is over, or NaN. */
    float fadingSince = Float.NaN;

    // Ticks its scene's clock has stood since it broke. What falls goes on falling meanwhile.
    private int stood;
    private float lastNow = Float.NaN;

    // What the pane's pixels show.
    private final BitSet painted = new BitSet();
    private int paintedGrowth = -1;
    private boolean paintedSoft;
    private boolean paintedPlain;

    SkyView(SkyPane pane, ClientLevel level, Clock clock) {
        this.pane = pane;
        this.level = level;
        this.clock = clock;
        pattern = new SkyPattern(pane.seed(), pane.center().isPresent() ? 96 : 224);
        textures = new SkyTextures(pattern, pane.seed(), pane.color());
    }

    @Override
    public void close() {
        textures.close();
    }

    float now(float partialTick) {
        return (clockOverride != null ? clockOverride : clock).ticks(partialTick);
    }

    /** Each tick of this game. */
    void tick() {
        float now = now(0);
        if (now == lastNow && now >= times.broken()) {
            stood++;
        }
        lastNow = now;
    }

    /** As {@link #now}, for what falls and isn't on its way back. */
    float falling(float partialTick) {
        float now = now(partialTick);
        return Float.isNaN(times.close()) || now < times.close()
                ? now + stood + (now == lastNow ? partialTick : 0)
                : now;
    }

    boolean inSky() {
        return pane.center().isEmpty();
    }

    /** How far closing has come, 0 to 1. */
    float closing(float now) {
        if (Float.isNaN(times.close())) {
            return 0;
        }
        float ticks = Math.max(times.closeTicks(), SkyTimes.AT_ONCE_TICKS);
        return Mth.clamp((now - times.close()) / ticks, 0, 1);
    }

    private boolean atOnce() {
        return times.closeTicks() <= SkyTimes.AT_ONCE_TICKS;
    }

    /** How strongly the whole of it is drawn: less than 1 only as it vanishes. */
    float opacity(float now) {
        return atOnce() ? 1 - closing(now) : 1;
    }

    /**
     * How far the cracks have come from the middle. They jump ahead and stop, as glass does, unless
     * flashes are turned off.
     */
    float grown(float now, boolean soft) {
        if (Float.isNaN(times.crack()) || now < times.crack()) {
            return 0;
        }
        float t = (now - times.crack()) / SkyTimes.CRACK_TICKS;
        float share;
        if (soft) {
            share = (float) Mth.smoothstep(Mth.clamp(t / 2, 0, 1));
        } else if (t < 0.45F) {
            share = 0.34F * Math.min(1, t / 0.12F);
        } else if (t < 0.8F) {
            share = 0.34F + 0.3F * Math.min(1, (t - 0.45F) / 0.08F);
        } else {
            share = 0.64F + 0.36F * Math.min(1, (t - 0.8F) / 0.15F);
        }
        if (!atOnce()) {
            float healing = (closing(now) - PIECES_BACK) / (1 - PIECES_BACK);
            share = Math.min(share, 1 - Mth.clamp(healing, 0, 1));
        }
        return share * 1.45F;
    }

    /**
     * Where a piece is: not in the pane while {@code age} is not negative.
     *
     * @param age ticks of its fall, going down again while it returns
     * @param alpha how much of it is seen
     */
    record Falling(float age, float alpha) {}

    private static final Falling ATTACHED = new Falling(-1, 0);

    Falling piece(int id, float now) {
        SkyPattern.Piece piece = pattern.pieces().get(id);
        if (!piece.falls() || Float.isNaN(times.broken())) {
            return ATTACHED;
        }
        float release = times.broken() + piece.delay();
        float closed = Float.isNaN(times.close()) ? Float.MAX_VALUE : times.close();
        if (now < release || release >= closed) {
            return ATTACHED;
        }
        float age = now - release;
        float closing = closing(now);
        if (closing > 0 && !atOnce()) {
            // The outer ones return first.
            float far = Math.min(1, (float) Math.hypot(piece.u(), piece.v()) / 0.6F);
            float start = (1 - far) * (PIECES_BACK - 0.3F);
            float back = (closing - start) / 0.3F;
            if (back >= 1) {
                return ATTACHED;
            }
            if (back > 0) {
                float from = Math.min(RETURN_TICKS, closed - release);
                return new Falling(
                        from * (1 - (float) Mth.smoothstep(back)), Math.min(1, back * 2.5F));
            }
        }
        return new Falling(age, 1);
    }

    /** Repaints the pane if what it shows has changed. */
    void update(float now, boolean soft, boolean plain) {
        BitSet open = new BitSet();
        for (int i = 0; i < pattern.pieces().size(); i++) {
            if (piece(i, now).age() >= 0) {
                open.set(i);
            }
        }
        float grown = grown(now, soft);
        int growth = (int) (grown * pattern.size() / 2);
        if (growth != paintedGrowth
                || soft != paintedSoft
                || plain != paintedPlain
                || !open.equals(painted)) {
            paintedGrowth = growth;
            paintedSoft = soft;
            paintedPlain = plain;
            painted.clear();
            painted.or(open);
            textures.paint(open, grown, soft, plain);
        }
    }

    int leak(float now, boolean soft) {
        return textures.leak(painted, grown(now, soft)).getId();
    }

    boolean anyOpen() {
        return !painted.isEmpty();
    }

    boolean isOpen(int piece) {
        return piece >= 0 && painted.get(piece);
    }

    boolean isBlank() {
        return paintedGrowth <= 0 && painted.isEmpty();
    }

    /** The place of the pane in the world, seen from the camera. */
    static final class Frame {
        final Vector3f middle = new Vector3f();
        final Vector3f right = new Vector3f();
        final Vector3f up = new Vector3f();
        final Vector3f toward = new Vector3f();
        // In the sky: how far away it is drawn. In the air: 0.
        private final float radius;

        /** From the middle to the end of the longest cracks, in blocks of where it is drawn. */
        final float unit;

        Frame(SkyPane pane, Vector3f camera, float radius) {
            float yaw = pane.yaw() * Mth.DEG_TO_RAD;
            if (pane.center().isEmpty()) {
                float elevation = pane.elevation() * Mth.DEG_TO_RAD;
                Vector3f ahead =
                        new Vector3f(
                                -Mth.sin(yaw) * Mth.cos(elevation),
                                Mth.sin(elevation),
                                Mth.cos(yaw) * Mth.cos(elevation));
                // Across and upward as seen by someone looking at it, also straight up.
                right.set(-Mth.cos(yaw), 0, -Mth.sin(yaw));
                right.cross(ahead, up);
                ahead.negate(toward);
                ahead.mul(radius, middle);
                this.radius = radius;
                unit = radius * (float) Math.tan(pane.size() * Mth.DEG_TO_RAD);
            } else {
                toward.set(-Mth.sin(yaw), 0, Mth.cos(yaw));
                right.set(Mth.cos(yaw), 0, Mth.sin(yaw));
                up.set(0, 1, 0);
                middle.set(pane.center().orElseThrow().toVector3f()).sub(camera);
                this.radius = 0;
                unit = pane.size();
            }
        }

        /** The point of the pane at {@code u} across and {@code v} down. */
        Vector3f at(float u, float v, Vector3f into) {
            into.set(middle).fma(u * unit, right).fma(-v * unit, up);
            if (radius > 0) {
                into.normalize(radius);
            }
            return into;
        }
    }
}
