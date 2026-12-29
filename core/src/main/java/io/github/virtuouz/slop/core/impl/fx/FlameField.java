package io.github.virtuouz.slop.core.impl.fx;

/**
 * Fire as a picture that is worked out anew each time. Along one side lies the root, where the fire
 * is fed; it travels outward and is torn by a turbulence that drifts with it and changes meanwhile.
 * So tongues grow and lean, split, and let go of pieces that travel on and go out. Nothing repeats.
 *
 * <p>For every pixel it knows the heat: above 0 there is fire. Where fire ends there is a rim.
 */
public final class FlameField {
    /** What a picture is painted with. Colors as 0xRRGGBB. */
    public record Paint(
            int inside,
            int insideTip,
            float insideAlpha,
            int edge,
            int edgeHot,
            float glow,
            float seams) {}

    public final int wide;
    public final int high;
    private final float[] heat;
    // Which tongue the fire at a pixel belongs to.
    private final byte[] tongue;
    private final float seed;
    private float travelled;
    private float churned;
    // For each tongue and row: where its middle is and how wide it is, in shares of the length.
    private float[] middle = new float[0];
    private float[] width = new float[0];

    public FlameField(int wide, int high, int seed) {
        this.wide = wide;
        this.high = high;
        this.seed = (seed & 1023) * 3.17F;
        heat = new float[wide * high];
        tongue = new byte[wide * high];
        // Not all sheets start at the same moment of their turbulence.
        churned = (seed >> 10 & 255) * 0.41F;
    }

    /**
     * One step on.
     *
     * @param speed the share of the sheet the fire travels outward in this step
     * @param churn how much the fire changes meanwhile
     * @param grainAlong how many tongues stand side by side. With 1 the sheet is one flame: a great
     *     tongue in its middle that keeps clear of the sides, and small ones licking beside it
     * @param grainOut how many swirls fit between root and tip
     * @param ragged how much the turbulence tears off, 0 to 1
     * @param tongues how different their lengths are, 0 to 1
     * @param curl how far the tips are bent along the sheet, in widths of a tongue
     * @param fan for a sheet that spreads from a point: its inner radius as a share of its outer
     *     one, so that a tongue is as broad far out as near the root. 1 for a straight sheet
     * @param ends the share of the length over which the fire gets lower towards both ends, or 0
     */
    public void step(
            float speed,
            float churn,
            float grainAlong,
            float grainOut,
            float ragged,
            float tongues,
            float curl,
            float fan,
            float ends) {
        travelled += speed;
        churned += churn;
        float out = travelled * grainOut;
        int count = Math.clamp(Math.round(grainAlong), 1, 60);
        // Behind the great tongues stand smaller, quicker ones, so that no row of teeth shows.
        boolean single = count == 1;
        int small = single ? 2 : Math.max(1, count / 2);
        if (middle.length != (count + small) * high) {
            middle = new float[(count + small) * high];
            width = new float[(count + small) * high];
        }
        for (int i = 0; i < count + small; i++) {
            boolean great = i < count;
            int row = great ? count : small;
            int place = great ? i : i - count;
            float own = i * 7.31F + seed;
            float at = (place + 0.5F + 0.9F * (Noise.at(own, 3.3F) - 0.5F)) / row;
            if (single) {
                at = (great ? 0.5F : 0.3F + 0.4F * place) + 0.08F * (Noise.at(own, 3.3F) - 0.5F);
            }
            float end = 1;
            if (ends > 0) {
                float e = Math.clamp(Math.min(at, 1 - at) / ends, 0, 1);
                end = 0.2F + 0.8F * e * e * (3 - 2 * e);
            }
            // Long beside short, which changes slowly; and each flares up and sinks by itself.
            float flare = Noise.at(churned * (great ? 2.6F : 4.3F) + own, 1.7F);
            float reach =
                    (single ? 1 : 1 - tongues * Noise.at(at * count * 0.6F + seed, churned * 0.5F))
                            * (great ? 0.8F + 0.2F * flare : 0.3F + 0.45F * flare)
                            * end;
            float half = (great ? 0.8F + 0.5F * Noise.at(own, 9.1F) : 0.55F) / count;
            float lean = (Noise.at(churned * 1.1F + own, 5.9F) - 0.5F) * 5.5F / count;
            float bend = 3.2F / count;
            if (single) {
                half = great ? 0.34F : 0.2F;
                lean = (Noise.at(churned * 1.1F + own, 5.9F) - 0.5F) * (great ? 0.3F : 0.5F);
                bend = great ? 0.34F : 0.5F;
                curl = 0;
            }
            for (int y = 0; y < high; y++) {
                float v = (y + 0.5F) / high;
                float along = v / reach;
                int k = i * high + y;
                // On a fan the same share of the length is ever broader the farther out.
                float narrow = (fan + (1 - fan) * 0.5F) / (fan + (1 - fan) * v);
                if (along >= 1) {
                    width[k] = 0;
                    continue;
                }
                // Swirls travel up the tongue and bend it.
                float swirl =
                        Noise.at(v * grainOut * 1.6F - out * 1.6F + own, churned + own) - 0.5F;
                middle[k] =
                        at
                                + ((lean + curl / count) * v * v + swirl * bend * along)
                                        * Math.min(narrow, 2);
                // A belly above the root, a point at the tip.
                width[k] =
                        half
                                // A single flame stays broad for long and ends in a short point.
                                * (single
                                        ? (float) Math.pow(1 - along, 0.42F)
                                                * (0.85F + 0.8F * along * (1 - along))
                                        : (float) Math.pow(1 - along, 0.65F)
                                                * (0.7F + 1.5F * along * (1 - along)))
                                // Puffs roll outward along its sides.
                                * (0.72F
                                        + 0.56F
                                                * Noise.at(
                                                        v * grainOut * 3.1F
                                                                - out * 3.1F
                                                                + own * 1.7F,
                                                        churned * 0.7F + own))
                                * narrow;
            }
        }
        for (int y = 0; y < high; y++) {
            float v = (y + 0.5F) / high;
            float tear = ragged * (0.15F + 1.5F * v);
            // Near the root of a fan a tongue reaches over many of its neighbors.
            int near =
                    2 + (int) Math.min(count, 2 * (fan + (1 - fan) * 0.5F) / (fan + (1 - fan) * v));
            for (int x = 0; x < wide; x++) {
                float u = (x + 0.5F) / wide;
                float best = -1;
                int winner = 0;
                int cell = (int) (u * count);
                for (int i = Math.max(0, cell - near); i <= Math.min(count - 1, cell + near); i++) {
                    int k = i * high + y;
                    if (width[k] > 0) {
                        float h = 1 - Math.abs(u - middle[k]) / width[k];
                        if (h > best) {
                            best = h;
                            winner = i;
                        }
                    }
                }
                cell = (int) (u * small);
                for (int i = Math.max(0, cell - near); i <= Math.min(small - 1, cell + near); i++) {
                    int k = (count + i) * high + y;
                    if (width[k] > 0) {
                        float h = 1 - Math.abs(u - middle[k]) / width[k];
                        if (h > best) {
                            best = h;
                            winner = count + i;
                        }
                    }
                }
                if (best > 0 && tear > 0) {
                    // What drifts outward with the fire and bites pieces off it.
                    float torn =
                            Noise.at(
                                    u * (single ? 3.3F : count * 1.4F) + seed,
                                    v * grainOut * 2.6F - out * 2.6F,
                                    churned * 1.5F);
                    best -= Math.max(0, torn - 0.5F) * 5 * tear;
                }
                heat[x + y * wide] = best;
                // The small ones have no outline of their own inside the fire.
                tongue[x + y * wide] = (byte) (winner < count ? winner : -1);
            }
        }
    }

    public float heat(int x, int y) {
        return heat[x + y * wide];
    }

    /** Whether there is fire at a pixel. Below the root there is, everywhere else outside not. */
    public boolean burns(int x, int y) {
        if (y < 0) {
            return true;
        }
        return x >= 0 && x < wide && y < high && heat[x + y * wide] > 0;
    }

    public boolean rim(int x, int y) {
        return burns(x, y)
                && !(burns(x - 1, y) && burns(x + 1, y) && burns(x, y - 1) && burns(x, y + 1));
    }

    private boolean seam(int x, int y) {
        int i = x + y * wide;
        if (tongue[i] < 0 || y * 6 < high) {
            return false;
        }
        return x + 1 < wide
                        && tongue[i + 1] >= 0
                        && tongue[i] != tongue[i + 1]
                        && heat[i] < heat[i + 1]
                || x > 0
                        && tongue[i - 1] >= 0
                        && tongue[i] != tongue[i - 1]
                        && heat[i] < heat[i - 1];
    }

    /**
     * Paints what covers and what is added as light, each {@code wide * high} pixels as 0xAARRGGBB.
     */
    public void paint(Paint paint, int[] cover, int[] light) {
        int bodyAlpha = Math.clamp(Math.round(paint.insideAlpha * 255), 0, 255);
        for (int y = 0; y < high; y++) {
            float v = (y + 0.5F) / high;
            int body = mix(paint.inside, paint.insideTip, v);
            int hot = mix(paint.edgeHot, paint.edge, Math.clamp(v * 1.6F, 0, 1));
            for (int x = 0; x < wide; x++) {
                int i = x + y * wide;
                float h = heat[i];
                if (h <= 0) {
                    cover[i] = 0;
                    // Light falls off outside the fire.
                    float near = Math.clamp(1 + h / 0.9F, 0, 1);
                    light[i] = 0xff000000 | scale(paint.edge, near * near * 0.55F * paint.glow);
                } else if (rim(x, y)) {
                    // The rim is brightest where the fire is young, and glimmers as it cools.
                    float cool =
                            Math.clamp(v * 1.5F - 0.45F, 0, 1)
                                    * Noise.at(
                                            x * 0.35F + seed, y * 0.35F - travelled * high * 0.35F);
                    int rim = scale(hot, 1 - 0.7F * cool);
                    cover[i] = 0xff000000 | rim;
                    light[i] = 0xff000000 | scale(rim, paint.glow);
                } else if (paint.seams > 0 && seam(x, y)) {
                    // Where one tongue lies over the next, a dull line of embers.
                    cover[i] =
                            0xff000000
                                    | mix(body, paint.edge, 0.42F * paint.seams * (1 - 0.6F * v));
                    light[i] = 0xff000000 | scale(paint.edge, 0.22F * paint.seams * paint.glow);
                } else {
                    // Just behind the rim the body still glimmers.
                    float ember = Math.clamp(1 - h / 0.3F, 0, 1);
                    cover[i] = bodyAlpha << 24 | mix(body, paint.edge, 0.3F * ember * ember);
                    light[i] = 0xff000000 | scale(paint.edge, 0.35F * ember * ember * paint.glow);
                }
            }
        }
    }

    private static int mix(int a, int b, float k) {
        int c = 0;
        for (int i = 0; i < 24; i += 8) {
            c |= Math.round((a >> i & 255) + ((b >> i & 255) - (a >> i & 255)) * k) << i;
        }
        return c;
    }

    private static int scale(int color, float k) {
        k = Math.clamp(k, 0, 1);
        return Math.round((color >> 16 & 255) * k) << 16
                | Math.round((color >> 8 & 255) * k) << 8
                | Math.round((color & 255) * k);
    }
}
