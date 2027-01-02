package io.github.virtuouz.slop.magic.impl.cast;

import static io.github.virtuouz.slop.magic.SlopMagic.id;
import static io.github.virtuouz.slop.magic.impl.cast.TrialOrnament.FIRST;

import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.impl.spell.Sight;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

public final class Prison {
    public static final ResourceLocation ID = id("trial_prison");

    private record Lock(ServerPlayer caster, int number, long until) {}

    private static final WeakHashMap<Mob, Lock> LOCKS = new WeakHashMap<>();

    private Prison() {}

    public static boolean holds(Entity e) {
        if (!(e instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return false;
        Lock lock = LOCKS.get(mob);
        return lock != null
                && mob.isAlive()
                && !mob.isRemoved()
                && level.getGameTime() < lock.until;
    }

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(
                (victim, source, amount) -> !holds(source.getEntity()));
        ServerTickEvents.END_SERVER_TICK.register(server ->
                LOCKS.entrySet()
                        .removeIf(entry -> {
                            Mob mob = entry.getKey();
                            Lock lock = entry.getValue();
                            boolean active = holds(mob);
                            if (active) mob.setDeltaMovement(Vec3.ZERO);
                            int left = active ? (int) (lock.until - mob.level().getGameTime()) : 0;
                            if (left % 8 == 0) draw(mob, lock, left);
                            return !active;
                        }));
    }

    static boolean cast(ServerPlayer player) {
        if (Cooldowns.left(player, ID) > 0) return false;
        var cast = StaffTrial.context(player);
        var target = Sight.firstBody(cast, FIRST.reach(), 0).hit();
        if (!(target instanceof Mob mob)
                || !(mob instanceof Enemy)
                || !Effects.mayHarm(player, mob)
                || Immovable.is(mob)
                || holds(mob)
                || mob.isPassenger()) return false;
        Lock lock =
                new Lock(player, SpellShape.next(), player.level().getGameTime() + FIRST.hold());
        LOCKS.put(mob, lock);
        mob.setDeltaMovement(Vec3.ZERO);
        Cooldowns.start(player, ID, FIRST.prisonRest());
        draw(mob, lock, FIRST.hold());
        return true;
    }

    private static void draw(Mob mob, Lock lock, int left) {
        if (mob.level() != lock.caster.level()) return;
        new SpellShape(
                        lock.number,
                        id("prison"),
                        mob.position(),
                        Vec3.ZERO,
                        mob.getId(),
                        mob.getBbWidth() * .76f + .25f,
                        mob.getBbHeight(),
                        1,
                        3,
                        FIRST.hold() - left,
                        left)
                .show(StaffTrial.context(lock.caster));
    }

    public static float critical(Entity target, float amount) {
        if (amount <= 0 || !holds(target)) return amount;
        ((ServerLevel) target.level())
                .sendParticles(
                        ParticleTypes.CRIT,
                        target.getX(),
                        target.getY(.6),
                        target.getZ(),
                        10,
                        .3,
                        .3,
                        .3,
                        .12);
        return amount * 1.5f;
    }
}
