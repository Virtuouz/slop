package io.github.virtuouz.slop.testbed;

import net.minecraft.world.phys.Vec3;

/** Camera-space short swings. Both ends come to rest at the vanilla grip. */
record DartCut(Vec3 grip, Vec3 tip) {
    static DartCut at(int blow, double time) {
        int i = blow - 1;
        double contact = DartMotion.CONTACT[i];
        double start = Math.max(DartMotion.SHORT_LINKS[i], contact - 3);
        double end = Math.min(DartMotion.SHORT_LINKS[i + 1], contact + 2);
        double t = Math.clamp((time - start) / (end - start), 0, 1);
        double reach = Math.pow(Math.sin(Math.PI * t), 2);
        double lift =
                switch (blow) {
                    case 1 -> .35 - .38 * t;
                    case 4 -> .10 + .22 * t;
                    case 2 -> .04 + .29 * t;
                    case 3 -> .13;
                    default -> .46 - .52 * t;
                };
        var grip = new Vec3(.46 - .49 * reach, -.37 + lift * reach, -.70 - .14 * reach);
        var tip = grip.add(-.20 - .29 * reach, -.23 + (.23 + lift) * reach, -.01 - .32 * reach);
        return new DartCut(grip, tip);
    }
}
