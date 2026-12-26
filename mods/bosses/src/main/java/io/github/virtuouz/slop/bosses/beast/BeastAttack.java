package io.github.virtuouz.slop.bosses.beast;

import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.Pass;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What her attacks share: a blow with her blades, and going through a pool. */
abstract class BeastAttack<S> extends Attack<S> {
    /**
     * A blow hurts for so many ticks, while the slash is drawn. After that it is only seen. Short,
     * so that a roll through it is protected all the way.
     */
    static final int BLOW = 3;

    /** And is seen for so long. */
    private static final int LINGERS = 20;

    // As long as a pool may stay if nothing ends it.
    private static final int LONG = 20 * 60;

    final BeastBehavior hers;

    /** The pool she is in, or was last. */
    @Nullable AttackEffect pool;

    /** Where she last stood. If anything goes wrong under the ground, she is put back there. */
    Vec3 safe;

    BeastAttack(Start<S> start) {
        super(start);
        hers = BeastAttacks.of(boss);
        safe = boss.position();
    }

    @Override
    protected boolean turns() {
        return false;
    }

    /** Whom she hunts; if an operator in creative tries it, whoever is nearest. */
    @Nullable
    final LivingEntity target() {
        List<LivingEntity> prey = prey();
        return prey.isEmpty() ? null : prey.get(0);
    }

    // Blades

    /**
     * A blow along an arc, from this tick on.
     *
     * @param warn ticks before the blow in which its edge already lies on the ground
     */
    final void blow(Arc arc, int hit, int warn, double damage) {
        CompoundTag shape = arc.save(new CompoundTag());
        shape.putInt("warn", warn);
        shape.putInt("blow", BLOW);
        at(hit - warn, () -> show(BeastAttacks.SLASH, arc.at(), warn + LINGERS, shape));
        Pass once = new Pass();
        for (int i = 0; i < BLOW; i++) {
            double share = (i + 1.0) / BLOW;
            at(
                    hit + i,
                    () -> cut(arc, share, Arc.LOW, Arc.HIGH, once, BeastAttacks.SCYTHE, damage));
        }
        at(
                hit,
                () -> {
                    sound(arc.at(), SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F);
                    sound(arc.at(), SoundEvents.BLAZE_SHOOT, 1, 0.6F);
                });
    }

    /** Everyone in the part of an arc that the blade has passed. A wall is shelter. */
    final void cut(
            Arc arc,
            double share,
            double low,
            double high,
            Pass once,
            ResourceLocation type,
            double damage) {
        AABB box =
                new AABB(arc.at(), arc.at())
                        .inflate(arc.radius() + 1, 0, arc.radius() + 1)
                        .setMinY(arc.at().y + low)
                        .setMaxY(arc.at().y + high);
        for (LivingEntity one : victims(box)) {
            if (arc.touches(one.getBoundingBox(), share, low, high)
                    && Ground.clear(boss, arc.at(), one)
                    && once.hits(one, tick)
                    && hurt(one, type, damage, null)) {
                struck(one);
            }
        }
    }

    /** A blow of hers hurt someone. */
    void struck(LivingEntity one) {}

    /** Her scythes' hitboxes go along with a swipe that lands in this tick. */
    final void swing(int hit, boolean right) {
        String scythe = right ? "scythe_right" : "scythe_left";
        double out = right ? 1 : -1;
        at(hit - 7, () -> boss.movePart(scythe, new Vec3(2.7 * out, 2.4, 0.2), 0.6));
        at(hit - 1, () -> boss.movePart(scythe, new Vec3(0, 1, 2.9), 1.8));
        at(hit + 2, () -> boss.movePart(scythe, new Vec3(-1.7 * out, 0.8, 2.2), 1));
        at(hit + 9, () -> boss.resetPart(scythe, 0.4));
        own(() -> boss.resetPart(scythe, 0.4));
        lean(hit - 3, hit + 9);
    }

    /** She bends forward in a blow, and her head with her. */
    final void lean(int from, int to) {
        at(from, () -> boss.movePart("head", new Vec3(0, 3.3, 1.5), 0.4));
        at(to, () -> boss.resetPart("head", 0.3));
        own(() -> boss.resetPart("head", 0.3));
    }

    // Through the ground

    /**
     * She dives where she stands. In the tick after {@link BeastClips#DIVE_TICKS} she is gone.
     *
     * @param radius of the pool
     */
    final void dive(double radius) {
        safe = boss.position();
        BeastBehavior.halt(boss);
        play(BeastClips.DIVE);
        pool = show(BeastAttacks.POOL, boss.position(), LONG, poolShape(radius));
        sound(boss.position(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.5F, 0.6F);
        at(tick + BeastClips.DIVE_TICKS, this::sink);
    }

    static CompoundTag poolShape(double radius) {
        CompoundTag shape = new CompoundTag();
        shape.putDouble("pool", radius);
        shape.putInt("prey", -1);
        return shape;
    }

    private void sink() {
        boss.stopAnimation();
        boss.vanish(LONG);
        level.sendParticles(
                ParticleTypes.SQUID_INK,
                boss.getX(),
                boss.getY() + 0.2,
                boss.getZ(),
                16,
                0.8,
                0.1,
                0.8,
                0.05);
    }

    /** The pool goes there, and she under it. */
    final void drift(Vec3 to) {
        pool.setPos(to);
        boss.setDeltaMovement(Vec3.ZERO);
        boss.resetFallDistance();
        boss.setPos(to);
    }

    /** She comes back into the world there, and plays this from its start. */
    final void surface(Vec3 at, float yaw, Clip clip) {
        safe = at;
        BeastBehavior.face(boss, yaw);
        boss.jumpTo(at);
        boss.setDeltaMovement(Vec3.ZERO);
        boss.comeBack();
        play(clip);
        hers.freed();
    }

    /** This one, even if there is another by then. */
    final void closePool(int when) {
        AttackEffect own = pool;
        at(
                when,
                () -> {
                    own.stage(PoolStage.CLOSES);
                    own.endIn(PoolStage.CLOSE_TICKS);
                });
    }

    @Override
    protected boolean survives(Ending ending) {
        return ending == Ending.VANISHED;
    }

    @Override
    protected void ended(Ending ending) {
        if (ending != Ending.WHOLE && ending != Ending.UNLOADED && boss.isGone()) {
            boss.jumpTo(safe);
            boss.comeBack();
        }
    }

    // After a restart she comes up where she last stood. Before that, the attack is just dropped.
    @Override
    protected void save(CompoundTag tag) {
        tag.putBoolean("gone", boss.isGone());
        tag.putDouble("x", safe.x);
        tag.putDouble("y", safe.y);
        tag.putDouble("z", safe.z);
    }

    @Override
    protected boolean resume(CompoundTag tag) {
        if (!tag.getBoolean("gone")) {
            return false;
        }
        Vec3 there = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        surface(there, boss.getYRot(), BeastClips.RISE);
        at(BeastClips.RISE.ticks(), this::finish);
        return true;
    }
}
