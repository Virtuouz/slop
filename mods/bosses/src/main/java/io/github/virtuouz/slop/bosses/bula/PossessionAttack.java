package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Cue;
import io.github.virtuouz.slop.bosses.possession.PossessionTypes;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Possession. He holds out a cross of wood, and from the first moment its strings show whom he is
 * after. If nothing solid is between that player and the cross when the warning ends, he has their
 * body for a while. Never someone who is alone.
 */
final class PossessionAttack extends BulaAttack<PossessionAttack.Numbers> {
    /**
     * @param seconds he keeps the body
     */
    record Numbers(double warnSeconds, double seconds) {
        static final Numbers USUAL = new Numbers(2.2, 8);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 1, 10, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        number("seconds", 1, 60, USUAL.seconds)
                                                .forGetter(Numbers::seconds))
                                .apply(i, Numbers::new));
    }

    // What its painter knows it by.
    static final int REACHES = 0;
    static final int BLOCKED = 1;
    static final int TAKEN = 2;
    static final int FADES = 10;

    /** Its moment is the last pull at the strings. */
    private static final Clip CLIP = Clip.of("bula", "possess");

    private ServerPlayer prey;
    private AttackEffect strings;
    private int hit;

    PossessionAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        if (everyone().size() < 2) {
            return false;
        }
        List<ServerPlayer> free =
                prey().stream()
                        .filter(ServerPlayer.class::isInstance)
                        .map(ServerPlayer.class::cast)
                        .filter(one -> !Possessions.isPossessed(one))
                        .toList();
        if (free.isEmpty()) {
            return false;
        }
        prey = free.get(0);
        int warn = ticks(settings.warnSeconds());
        hit = Math.max(warn, CLIP.moment());
        CompoundTag shape = new CompoundTag();
        shape.putInt("prey", prey.getId());
        shape.putInt("warn", hit);
        strings = show(BulaAttacks.STRINGS, prey.position(), hit + FADES, shape);
        Cue pull = cue(hit).clip(CLIP).hit(this::take);
        at(pull.clipEnd(), this::finish);
        sound(boss.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 4, 0.5F);
        sound(prey.position(), SoundEvents.TRIPWIRE_ATTACH, 2, 0.5F);
        return true;
    }

    @Override
    protected void act() {
        if (tick >= hit || !prey.isAlive() || prey.level() != level) {
            return;
        }
        strings.setPos(prey.getX(), prey.getY(), prey.getZ());
        int now = sees() ? REACHES : BLOCKED;
        if (strings.stage() != now) {
            strings.stage(now);
        }
    }

    private boolean sees() {
        ClipContext way =
                new ClipContext(
                        BulaAttacks.cross(boss, 1),
                        prey.getEyePosition(),
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        boss);
        return level.clip(way).getType() == HitResult.Type.MISS;
    }

    private void take() {
        boolean taken =
                prey.isAlive()
                        && prey.level() == level
                        && sees()
                        && Possessions.possess(
                                        prey,
                                        boss,
                                        PossessionTypes.get(PossessionTypes.DEFAULT)
                                                .withSeconds(settings.seconds()))
                                == Possessions.Result.POSSESSED;
        strings.stage(taken ? TAKEN : BLOCKED);
        sound(
                strings.position(),
                taken ? SoundEvents.EVOKER_CAST_SPELL : SoundEvents.TRIPWIRE_DETACH,
                3,
                0.6F);
    }
}
