package io.github.virtuouz.slop.bosses.morwenna;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.follower.Followers;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

/**
 * She stoops over a fallen cloak and draws it up; late in the fight, all of them. How long that
 * takes, and what breaks it off, is known by her {@link Followers}.
 */
final class ReviveAttack extends Attack<ReviveAttack.Numbers> {
    /** It has none of its own: they are those of her followers and her nuns. */
    record Numbers() {
        static final Codec<Numbers> CODEC = Codec.unit(Numbers::new);
    }

    // The stoop and the last heave, and the loop between them, which is begun anew as often as
    // needed.
    private static final int STOOP_TICKS = 12;
    private static final int HEAVE_TICKS = 6;
    private static final int LOOP_TICKS = 32;

    // They are up, and her hands are still coming down.
    private boolean raised;

    ReviveAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        Followers troop = boss.followers();
        if (!(MorwennaBehavior.late(boss) ? troop.reviveAll() : troop.revive())) {
            return false;
        }
        boss.play("revive_start", STOOP_TICKS);
        return true;
    }

    // Her followers remember by themselves whom she was raising.
    @Override
    protected boolean resume(CompoundTag tag) {
        return boss.followers().isReviving();
    }

    // Her followers break it off by themselves at the end of the tick, which she still spends on
    // it.
    @Override
    protected boolean survives(Ending ending) {
        return ending != Ending.WEAK || !raised;
    }

    @Override
    protected void act() {
        if (raised) {
            return;
        }
        Followers troop = boss.followers();
        List<Follower> cloaks = troop.reviving();
        if (!cloaks.isEmpty()) {
            MorwennaBehavior.turn(boss, cloaks.get(0).position(), 0, MorwennaBehavior.TURN);
        }
        if (boss.isWeak()) {
            return;
        }
        int left = troop.reviveLeft();
        if (left == HEAVE_TICKS) {
            boss.play("revive_end", 2 * HEAVE_TICKS);
        } else if (left > HEAVE_TICKS
                && tick >= STOOP_TICKS
                && (tick - STOOP_TICKS) % LOOP_TICKS == 0) {
            boss.play("revive", LOOP_TICKS);
        }
    }

    @Override
    protected void reviveEnded(boolean done) {
        if (!done) {
            breakOff();
        } else if (!raised) {
            raised = true;
            at(tick + HEAVE_TICKS + 1, this::finish);
        }
    }

    @Override
    protected void ended(Ending ending) {
        if (ending != Ending.WHOLE) {
            boss.stopAnimation();
        }
        if (ending == Ending.STOPPED) {
            boss.followers().stopReviving();
        }
    }
}
