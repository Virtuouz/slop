package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.ProjectileWeaponItem;

/** Fights hand to hand, for mobs that by themselves only shoot. Others can do it already. */
public record Melee() implements Skill {
    static final MapCodec<Melee> CODEC = MapCodec.unit(new Melee());

    /**
     * That of a pillager's crossbow, so everything else about it goes before and after as usual.
     */
    private static final int PRIORITY = 3;

    @Override
    public Type type() {
        return Type.MELEE;
    }

    @Override
    public Runnable start(Mob mob) {
        boolean knowsHow =
                mob instanceof AbstractPiglin
                        || Goals.actions(mob).getAvailableGoals().stream()
                                .anyMatch(goal -> goal.getGoal() instanceof MeleeAttackGoal);
        if (knowsHow || !(mob instanceof PathfinderMob walker)) {
            return () -> {};
        }
        return Goals.add(Goals.actions(mob), PRIORITY, new Attack(walker));
    }

    private static final class Attack extends MeleeAttackGoal {
        private Attack(PathfinderMob mob) {
            super(mob, 1, false);
        }

        @Override
        public boolean canUse() {
            return !(mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem)
                    && super.canUse();
        }
    }
}
