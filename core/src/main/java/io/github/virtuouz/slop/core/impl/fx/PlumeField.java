package io.github.virtuouz.slop.core.impl.fx;

/**
 * One tongue of fire in pixels: narrow at its root, a belly, a point. Fire climbs it from the root
 * to the tip and lets go there. It is painted as three pictures: its heat (the rim and the red
 * around it), its dark body, and its light. Drawn in that order for all tongues of a wing, the heat
 * of one never shows on the body of another.
 */
public final class PlumeField {
    /** The widest the tongue gets, as a share of its picture. */
    private static final float BELLY = 0.4F;

    public final int wide;
    public final int high;
    // How deep inside the fire a pixel is, in pixels; below 0 so far outside.
    private final float[] deep;
    // How far along the tongue a pixel is, 0 at the root and 1 at the tip of the moment.
    private final float[] along;
    private final boolean[] leads;
    private final float[] middle;
    private final float[] half;
    private final float seed;
    private final float pace;
    private float climbed;
    private float churned;

    /**
     * @param seed tongues with different seeds burn differently
     */
    public PlumeField(int wide, int high, int seed) {
        this.wide = wide;
        this.high = high;
        this.seed = (seed & 0xffff) * 0.37F;
        // No two climb at the same pace.
        pace = 0.7F + 0.7F * Noise.at(this.seed, 4.4F);
        deep = new float[wide * high];
        along = new float[wide * high];
        leads = new boolean[wide * high];
        middle = new float[high];
        half = new float[high];
    }

    /**
     * Moves the fire on.
     *
     * @param speed how far it climbs, in lengths of the tongue
     * @param churn how fast its shape changes
     * @param grain how many swirls fit between root and tip
     * @param ragged 0 a calm tongue, 1 one torn to pieces
     */
    public void step(float speed, float churn, float grain, float ragged) {
        climbed += speed * pace;
        churned += churn;
        float up = climbed * grain;
        // It flares up and sinks.
        // Leave room for a spark to finish its flight and an empty texel at each edge.
        float reach = (1 - 1F / high) * (0.76F + 0.15F * Noise.at(churned * 2.3F + seed, 1.7F));
        float room = 0.5F - 1F / wide;
        for (int y = 0; y < high; y++) {
            float v = (y + 0.5F) / high;
            float a = v / reach;
            if (a >= 1) {
                half[y] = 0;
                continue;
            }
            // Swirls climb the tongue and bend it, the more the farther from the root.
            float swirl = Noise.at(v * grain * 1.4F - up * 1.4F + seed, churned + seed) - 0.5F;

            float body =
                    a < 0.42F
                            ? 0.5F + 0.5F * (float) Math.sin(a / 0.42F * Math.PI / 2)
                            : 1 - (float) Math.pow((a - 0.42F) / 0.58F, 2.1F);
            // Puffs climb along its sides.
            float puff = Noise.at(v * grain * 2.6F - up * 2.6F + seed * 1.7F, churned * 0.7F);
            half[y] = room * 2 * BELLY * body * (0.8F + 0.4F * puff * Math.min(1, a * 3));
            // A wide puff has less room to wander.
            middle[y] = 0.5F + swirl * Math.min(0.21F * a, 2 * (room - half[y]));
        }
        for (int y = 0; y < high; y++) {
            float v = (y + 0.5F) / high;
            float a = v / reach;
            for (int x = 0; x < wide; x++) {
                float u = (x + 0.5F) / wide;
                int i = x + y * wide;
                float d = half[y] > 0 ? (half[y] - Math.abs(u - middle[y])) * wide : -wide;
                if (d > -3 && ragged > 0 && a > 0.3F) {
                    // What climbs with the fire and bites pieces off it, most near the tip.
                    float torn =
                            Noise.at(u * 3.1F + seed, v * grain * 2.2F - up * 2.2F, churned * 1.5F);
                    d -= Math.max(0, torn - 0.52F) * ragged * (a - 0.3F) * wide * 1.6F;
                }
                deep[i] = d;
                along[i] = Math.min(a, 1.3F);
                leads[i] = u < middle[y] || half[y] <= 0 && u < 0.5F;
            }
        }
        // What let go of the tip: small flames that climb on and go out.
        spark(reach);
    }

    private void spark(float reach) {
        float life = climbed * 2.7F + Noise.at(seed, 0);
        float p = life - (float) Math.floor(life);
        int round = (int) Math.floor(life);
        // Start inside the live tip. Cross it while there's still enough
        // fire left for a few separate pixels, then dwindle to nothing.
        float at = reach * 0.89F + (0.99F - 1F / high - reach * 0.89F) * p;
        float size = 1 - p;
        int tip = (int) (reach * 0.89F * high);
        float drift = Noise.at(round * 3.3F + seed, 0) - 0.5F;
        float across = middle[tip] + drift * p * 0.32F;
        float radius = 0.035F * size;
        float broad = 0.11F * size;
        if (broad * wide < 0.55F) {
            return;
        }
        for (int y = Math.max(0, (int) ((at - radius) * high)); y < high; y++) {
            float dy = ((y + 0.5F) / high - at) / radius;
            if (dy > 1) {
                break;
            }
            // A drop with its point upward.
            float here = broad * (dy < 0 ? (float) Math.sqrt(Math.max(0, 1 - dy * dy)) : 1 - dy);
            for (int x = 0; x < wide; x++) {
                float d = (here - Math.abs((x + 0.5F) / wide - across)) * wide;
                int i = x + y * wide;
                if (d > deep[i]) {
                    deep[i] = d;
                    along[i] = 1;
                    leads[i] = (x + 0.5F) / wide < across;
                }
            }
        }
    }

    /** Whether there is fire at a pixel. */
    public boolean burns(int x, int y) {
        return x >= 0 && x < wide && y >= 0 && y < high && deep[x + y * wide] > 0;
    }

    /** How broad the hot rim is at a pixel, in pixels. */
    private static float rim(float a, boolean leads) {
        a = Math.min(a, 1);
        // Heat: broad at the root and where the fire leads, thin or gone behind and at the tip.
        return leads ? 1.15F + 0.8F * (float) Math.pow(1 - a, 0.8F) : Math.max(0, 0.85F - 0.8F * a);
    }

    /**
     * The colors of a tongue.
     *
     * @param inside the body
     * @param fold the folds in it, a dark red
     * @param edge the rim where it cools, and the red around the fire
     * @param edgeHot the rim where it is hottest
     * @param glow how much light it adds
     */
    public record Paint(int inside, int fold, int edge, int edgeHot, float glow) {}

    /**
     * Paints the three pictures, each {@code wide * high} pixels as 0xAARRGGBB.
     *
     * @param heat the rim and the red around the fire: drawn first
     * @param body what is dark: drawn over the heat of every tongue
     */
    public void paint(Paint paint, int[] heat, int[] body, int[] light) {
        for (int y = 0; y < high; y++) {
            float v = (y + 0.5F) / high;
            for (int x = 0; x < wide; x++) {
                int i = x + y * wide;
                float d = deep[i];
                float a = along[i];
                float rim = rim(a, leads[i]);
                float fade = 1 - 0.55F * Math.min(a, 1);
                float around = (leads[i] ? 3.6F : 1.6F) * fade;
                heat[i] = 0;
                body[i] = 0;
                light[i] = 0xff000000;
                if (d <= 0) {
                    if (-d < around) {
                        // A soft red where the air is hot.
                        float near = 1 + d / around;
                        heat[i] = Math.round(150 * near * near * fade) << 24 | paint.edge;
                        light[i] |= scale(paint.edge, 0.5F * near * near * paint.glow * fade);
                    }
                } else if (d < rim) {
                    // The line of the fire itself: hottest outside, and it glimmers as it cools.
                    float cool =
                            Math.clamp(a * 1.4F - 0.3F, 0, 1)
                                    * Noise.at(x * 0.4F + seed, y * 0.4F - climbed * high * 0.4F);
                    float in = d / rim;
                    int hot =
                            mix(
                                    paint.edgeHot,
                                    paint.edge,
                                    Math.clamp(a * 1.1F + in * 0.32F - 0.25F, 0, 1));
                    heat[i] = 0xff000000 | scale(hot, 1 - 0.6F * cool);
                    light[i] |= scale(hot, paint.glow * (1 - 0.6F * cool));
                } else {
                    // Dark, with slow folds that climb: darker, and a dark red where it turns.
                    float f = Noise.at(x * 0.3F + seed, v * 1.9F - climbed * 1.1F, churned * 0.4F);
                    float ridge = 1 - Math.abs(2 * f - 1);
                    float red = Math.clamp((ridge - 0.74F) / 0.2F, 0, 1);
                    float ember = Math.clamp(1 - (d - rim) / 3, 0, 1);
                    int color =
                            mix(
                                    scale(paint.inside, 0.55F + 0.9F * f),
                                    paint.fold,
                                    Math.max(red * (0.9F - 0.35F * a), 0.75F * ember * ember));
                    body[i] = 0xff000000 | color;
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
