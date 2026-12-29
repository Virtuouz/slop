package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Curve;
import io.github.virtuouz.slop.core.api.fx.FxKinds;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.api.fx.FxParams;

/** Heat released into the world. The four colors run from the hottest part to the last embers. */
public record FirePlan(
        float radius,
        float pixel,
        float burn,
        float carry,
        float drag,
        float rise,
        float swirl,
        boolean sparks,
        float smoke,
        Curve hot,
        Curve gold,
        Curve flame,
        Curve coal,
        Curve cover,
        Curve glow,
        Curve alpha)
        implements FxKinds.Plan {
    @Override
    public boolean covers() {
        return !cover.isPlain() || cover.at(name -> 0) > 0;
    }

    static FirePlan read(FxParams p) throws FxMistake {
        return new FirePlan(
                p.number("radius", .4F, .05F, 4),
                p.number("pixel", 0.05F, 0.01F, 1),
                p.number("burn", 12, 2, 40),
                p.number("carry", .08F, 0, 1),
                p.number("drag", .78F, 0, 1),
                p.number("rise", .16F, 0, 2),
                p.number("swirl", .045F, 0, 1),
                p.flag("sparks", true),
                p.number("smoke", .14F, 0, 1),
                p.color("hot", 0xfffef2),
                p.color("gold", 0xffce55),
                p.color("flame", 0xff540b),
                p.color("coal", 0x781411),
                p.curve("cover", 1),
                p.curve("glow", .65F),
                p.curve("alpha", 1));
    }
}
