package io.github.virtuouz.slop.core.client.look;

import io.github.virtuouz.slop.core.api.look.MovingPicture;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.Util;
import net.minecraft.client.renderer.block.model.BakedQuad;

/**
 * The model of a {@link MovingPicture}. What always stands still is made once; the rest is made for
 * each moment when it is first seen, and forgotten when nobody has looked for a while.
 */
public final class MovingQuads {
    private static final int SWEEP_TICKS = 100;
    private static final long KEEP_MILLIS = 20_000;
    // Those that keep moments. Only the thread that draws touches them.
    private static final Set<MovingQuads> KEEPING = new HashSet<>();

    private final MovingPicture picture;
    private final Skin still;
    private final List<Skin> loops;
    private final boolean[] alwaysStill;
    private final List<BakedQuad> rest;
    private final Map<Integer, List<BakedQuad>> moments = new HashMap<>();
    private long seen;

    /**
     * @param still the skin of what stands still
     * @param loops one for each loop of the picture
     */
    public MovingQuads(MovingPicture picture, Skin still, List<Skin> loops) {
        if (loops.size() != picture.loops().size()) {
            throw new IllegalArgumentException("Every loop needs a skin");
        }
        this.picture = picture;
        this.still = still;
        this.loops = List.copyOf(loops);
        alwaysStill = picture.alwaysStill();
        rest = PixelMesh.of(picture.still(), pixel -> still, this::staysCovered);
    }

    /**
     * Still, and so are its neighbors: else its sides may show in one moment and not in another.
     */
    private boolean staysCovered(int pixel) {
        int size = picture.still().size();
        int x = pixel % size;
        return alwaysStill[pixel]
                && (x == 0 || alwaysStill[pixel - 1])
                && (x == size - 1 || alwaysStill[pixel + 1])
                && (pixel < size || alwaysStill[pixel - size])
                && (pixel >= size * (size - 1) || alwaysStill[pixel + size]);
    }

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (!KEEPING.isEmpty() && game.gui.getGuiTicks() % SWEEP_TICKS == 0) {
                long now = Util.getMillis();
                KEEPING.removeIf(quads -> quads.forget(now));
            }
        });
    }

    private boolean forget(long now) {
        if (now - seen < KEEP_MILLIS) {
            return false;
        }
        moments.clear();
        return true;
    }

    /** Everything at a time of the {@link LookClock}. */
    public List<BakedQuad> at(double now) {
        seen = Util.getMillis();
        KEEPING.add(this);
        return moments.computeIfAbsent(picture.number(now), this::build);
    }

    private List<BakedQuad> build(int number) {
        MovingPicture.Moment moment = picture.moment(number);
        int[] frames = picture.frames(number);
        List<Skin> skins = new ArrayList<>(List.of(still));
        for (int i = 0; i < frames.length; i++) {
            skins.add(loops.get(i).at(frames[i]));
        }
        int[] from = moment.from();
        return new Joined(
                rest,
                PixelMesh.of(
                        moment.picture(),
                        pixel -> skins.get(from[pixel]),
                        pixel -> !staysCovered(pixel)));
    }

    /** Two lists as one, so that no moment has a copy of what stands still. */
    private static final class Joined extends AbstractList<BakedQuad> implements RandomAccess {
        private final List<BakedQuad> first;
        private final List<BakedQuad> second;

        private Joined(List<BakedQuad> first, List<BakedQuad> second) {
            this.first = first;
            this.second = second;
        }

        @Override
        public BakedQuad get(int index) {
            int inSecond = index - first.size();
            return inSecond < 0 ? first.get(index) : second.get(inSecond);
        }

        @Override
        public int size() {
            return first.size() + second.size();
        }
    }
}
