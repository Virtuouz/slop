package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/** Changing targets, reloading packs or unloading the mob mustn't refill its allowance. */
record Fight(int used, long next) {
    private static final Fight FRESH = new Fight(0, 0);
    private static final Codec<Fight> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Codec.INT.fieldOf("used").forGetter(Fight::used),
                                    Codec.LONG.fieldOf("next").forGetter(Fight::next))
                            .apply(i, Fight::new));

    static AttachmentType<Fight> counter(String name) {
        return AttachmentRegistry.create(
                SlopOccupations.id(name), builder -> builder.persistent(CODEC));
    }

    static Fight of(Mob mob, AttachmentType<Fight> counter) {
        return mob.getAttachedOrElse(counter, FRESH);
    }

    static boolean ready(Mob mob, AttachmentType<Fight> counter, int limit) {
        Fight fight = of(mob, counter);
        return fight.used < limit && mob.level().getGameTime() >= fight.next;
    }

    static void spend(Mob mob, AttachmentType<Fight> counter, int pause) {
        mob.setAttached(
                counter, new Fight(of(mob, counter).used + 1, mob.level().getGameTime() + pause));
    }

    static boolean fighting(Mob mob, Player player) {
        return mob.isAlive()
                && player != null
                && mob.getTarget() == player
                && mob.level() == player.level()
                && player.isAlive()
                && !player.isCreative()
                && !player.isSpectator()
                && !mob.isAlliedTo(player)
                && mob.canAttack(player);
    }

    static Runnable start(Mob mob, AttachmentType<Fight> counter, Goal action) {
        Runnable end = Goals.add(Goals.actions(mob), 1, action);
        Runnable forget =
                Goals.add(
                        Goals.actions(mob),
                        1,
                        new Goal() {
                            private int quiet;

                            @Override
                            public boolean canUse() {
                                return mob.hasAttached(counter);
                            }

                            @Override
                            public boolean requiresUpdateEveryTick() {
                                return true;
                            }

                            @Override
                            public void tick() {
                                if (mob.getTarget() != null) {
                                    quiet = 0;
                                } else if (++quiet >= 200
                                        && mob.level().getGameTime() >= of(mob, counter).next) {
                                    mob.removeAttached(counter);
                                    quiet = 0;
                                }
                            }
                        });
        return () -> {
            end.run();
            forget.run();
        };
    }
}
