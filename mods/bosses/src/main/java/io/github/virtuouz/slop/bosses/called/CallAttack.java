package io.github.virtuouz.slop.bosses.called;

import io.github.virtuouz.slop.bosses.attack.Attack;
import net.minecraft.world.phys.Vec3;

/**
 * The boss calls creatures into the fight. The attack is only the calling: what comes of it is a
 * {@link Call}, which goes on without it.
 */
final class CallAttack extends Attack<CallSettings> {
    CallAttack(Start<CallSettings> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        Calls calls = boss.followers().called();
        Call call = calls.prepare(settings);
        if (call == null) {
            return false;
        }
        boolean opens = settings.from() == CallSettings.From.PORTAL;
        Vec3 at = opens ? call.portalPlace() : null;
        if (opens && at == null) {
            return false;
        }
        int cast = ticks(settings.castSeconds());
        String animation = settings.animation();
        if (!animation.isEmpty() && cast > 0) {
            boss.play(animation, cast);
            own(() -> {
                if (boss.animation().equals(animation)) {
                    boss.stopAnimation();
                }
            });
        }
        at(
                cast,
                () -> {
                    calls.begin(call, at);
                    finish();
                });
        return true;
    }
}
