package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.config.GroupRules;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Lets tests change the group settings, and see what a group's fight has made of a boss. */
public final class TestFight {
    private TestFight() {}

    /** The defaults, but with these. */
    public static void rules(double health, double reward) {
        Fight.testRules = new GroupRules(health, 0, 4, 60, reward, 30, 64, 5);
    }

    public static void configRules() {
        Fight.testRules = null;
    }

    public static int extra(Mob mob) {
        return Fight.extra(mob);
    }

    public static double threshold(Mob mob) {
        return Fight.threshold(mob);
    }

    /** A grave of the zombie boss here. */
    public static Grave grave(Vec3 at) {
        return new Grave(new GravelordMoves.Grave(at, 0, 1));
    }

    public static final class Grave {
        private final GravelordMoves.Grave grave;

        private Grave(GravelordMoves.Grave grave) {
            this.grave = grave;
        }

        /** One tick. False once it is gone. */
        public boolean tick(ServerLevel level, Keyword title) {
            return grave.tick(level, new Values(title));
        }

        public Object sealer() {
            return grave.sealer();
        }
    }

    public static void flatHeal(Mob mob, double amount) {
        mob.heal(Fight.flatHeal(mob, amount));
    }
}
