package io.github.virtuouz.slop.mobaffixes.body;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.config.BodyRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/**
 * The Thousandfold Maw stands on stilts: her body hangs out of a sword's reach, and her legs can
 * always be hit. To strike, and in her weak state, she lowers herself. Her own box walks as before.
 */
public final class Stilts extends Body {
    private static final int LEGS = 8;
    private static final double BODY_SIZE = 2.5;
    private static final double LEG_WIDTH = 1;
    private static final double LEG_HEIGHT = 3.5;
    // She takes half a second to come down, less than any of her wind-ups.
    private static final float STEP = 0.1F;

    // 1 standing tall, 0 lowered.
    private float lift = 1;

    @Override
    protected boolean tick(Mob mob) {
        float want = Behaviors.isAttacking(mob) || Behaviors.isExposed(mob) ? 0 : 1;
        if (lift == want) {
            return false;
        }
        lift = Mth.approach(lift, want, STEP);
        return true;
    }

    @Override
    protected List<Slot> layout(Mob mob) {
        BodyRules rules = SlopMobAffixes.CONFIG.get().bodies();
        List<Slot> slots = new ArrayList<>(LEGS + 1);
        double up = Mth.lerp(lift, rules.stiltLoweredHeight(), rules.stiltBodyHeight());
        slots.add(new Slot(point(mob, 0, up, 0), BODY_SIZE, BODY_SIZE));
        for (int i = 0; i < LEGS; i++) {
            double angle = Math.PI * 2 * (i + 0.5) / LEGS;
            double out = rules.stiltLegSpread();
            slots.add(
                    new Slot(
                            point(mob, Math.sin(angle) * out, 0, Math.cos(angle) * out),
                            LEG_WIDTH,
                            LEG_HEIGHT));
        }
        return slots;
    }

    @Override
    protected float drop() {
        BodyRules rules = SlopMobAffixes.CONFIG.get().bodies();
        return (float) ((1 - lift) * (rules.stiltBodyHeight() - rules.stiltLoweredHeight()));
    }
}
