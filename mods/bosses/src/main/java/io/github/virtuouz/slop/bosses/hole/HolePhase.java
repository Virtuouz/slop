package io.github.virtuouz.slop.bosses.hole;

/**
 * What of a hole is there at a moment of its opening, its life or its collapse.
 *
 * @param sphere the size of the sphere, as a share of its own
 * @param disk how far out the disk reaches, as a share
 * @param glow how strong the disk and ring are
 * @param point the light that gathers where the hole opens
 * @param flare the short glow at the end
 * @param spin how far the disk has turned ahead of its usual pace, in seconds
 * @param dust how much of the dust is there
 */
public record HolePhase(
        float sphere, float disk, float glow, float point, float flare, float spin, float dust) {
    private static final HolePhase OVER = new HolePhase(0, 0, 0, 0, 0, 0, 0);

    /**
     * @param age ticks since it opened
     * @param closing ticks since it began to collapse, negative while it hasn't
     */
    public static HolePhase at(HoleLook look, float age, float closing) {
        float open = clamp(age / look.openTicks());
        // First light bends to a point, then the sphere opens in it, then the disk unfurls.
        float sphere = smooth(clamp((open - 0.4F) / 0.4F));
        float disk = smooth(clamp((open - 0.55F) / 0.45F));
        float glow = smooth(clamp((open - 0.45F) / 0.4F));
        float point = smooth(clamp(open / 0.4F)) * (1 - smooth(clamp((open - 0.45F) / 0.4F)));
        float dust = smooth(clamp(open / 0.15F));
        if (closing < 0) {
            return new HolePhase(sphere, disk, glow, point, 0, 0, dust);
        }
        float close = closing / look.closeTicks();
        if (close < 1) {
            float fall = close * close;
            // The disk goes first, then the sphere with it.
            return new HolePhase(
                    sphere * (1 - smooth(clamp((close - 0.45F) / 0.55F))),
                    disk * (1 - smooth(clamp(close / 0.85F))),
                    glow * (1 + 0.35F * fall) * (1 - smooth(clamp((close - 0.65F) / 0.35F))),
                    point * (1 - close),
                    smooth(clamp((close - 0.7F) / 0.3F)),
                    4 * fall,
                    dust * (1 - smooth(clamp((close - 0.6F) / 0.4F))));
        }
        float after = clamp((closing - look.closeTicks()) / HoleLook.GLOW_TICKS);
        return after >= 1 ? OVER : new HolePhase(0, 0, 0, 0, (1 - after) * (1 - after), 0, 0);
    }

    /** The sphere carries the disk with it. Losing a hand sends a shiver through both. */
    public HolePhase growing(float share, float sinceLoss) {
        float size = 0.45F + 0.55F * clamp(share);
        float light = glow;
        if (sinceLoss >= 0) {
            float shake = (float) (Math.exp(-sinceLoss / 7) * Math.cos(sinceLoss * 1.3));
            size *= 1 - 0.16F * smooth(clamp(sinceLoss / 10)) - 0.08F * shake;
            light *= 1 - 0.65F * Math.abs(shake);
        }
        return new HolePhase(sphere * size, disk, light, point, flare, spin, dust);
    }

    private static float clamp(float value) {
        return Math.clamp(value, 0, 1);
    }

    private static float smooth(float value) {
        return value * value * (3 - 2 * value);
    }
}
