package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.fight.Fight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Bula's fight: which attack comes when. He goes through all he knows in a random order before one
 * comes again, so that nobody waits long for the one they can use. The attacks themselves are
 * {@link Attack}s.
 */
public final class BulaFight {
    private static final int FIRST_PAUSE = 40;
    // By phase, from the end of one attack to the next.
    private static final int[] PAUSES = {50, 40, 24};
    // An operator who isn't in the fight can still watch an attack from this near.
    private static final double WATCHED_FROM = 64;

    private final List<Attack> running = new ArrayList<>();
    private final List<Pages.Page> left = new ArrayList<>();
    private int pause = FIRST_PAUSE;
    private boolean cleaned;
    @Nullable private BulaConfig testConfig;

    BulaConfig config() {
        return testConfig != null ? testConfig : BossConfig.get().bula();
    }

    /** Other numbers than the config's, for this one. For tests. */
    public void setConfig(@Nullable BulaConfig config) {
        testConfig = config;
    }

    /** The names for the command. */
    public static List<String> names() {
        return Pages.ALL.stream().map(Pages.Page::name).toList();
    }

    /** Starts one now, beside whatever goes on, but never more than two at once. */
    public boolean cast(Boss boss, String name) {
        Pages.Page page = Pages.of(name);
        if (page == null || !free(boss) || running.size() > 1) {
            return false;
        }
        start(boss, page);
        return true;
    }

    public boolean isCasting() {
        return !running.isEmpty();
    }

    /** Whether he hangs where he is. */
    public boolean still() {
        return running.stream().anyMatch(Attack::still);
    }

    /** Where whoever he attacks is. */
    @Nullable
    public Vec3 watched(Boss boss) {
        return prey(boss).stream().findFirst().map(LivingEntity::position).orElse(null);
    }

    public boolean turns() {
        return running.stream().allMatch(Attack::turns);
    }

    private static boolean free(Boss boss) {
        return boss.isAlive() && !boss.isArriving() && !boss.isWeak() && !boss.isGone();
    }

    public void tick(Boss boss) {
        Parts.BULA.enter();
        try {
            if (!cleaned) {
                // A restart breaks an attack off. What it did to him was saved.
                cleaned = true;
                clean(boss);
            }
            if (!free(boss)) {
                stop(boss);
                return;
            }
            for (Attack attack : List.copyOf(running)) {
                attack.tick++;
                attack.act();
                if (attack.isDone()) {
                    running.remove(attack);
                    end(boss, attack, true);
                }
            }
            if (!running.isEmpty() && boss.getTarget() == null) {
                prey(boss).stream()
                        .findFirst()
                        .ifPresent(one -> boss.getLookControl().setLookAt(one, 10, 40));
            }
            if (!boss.isNoAi()) {
                choose(boss);
            }
        } finally {
            Parts.BULA.exit();
        }
    }

    private void choose(Boss boss) {
        if (!running.isEmpty() || boss.getTarget() == null || --pause > 0) {
            return;
        }
        if (left.isEmpty()) {
            Pages.ALL.stream().filter(Pages.Page::drawn).forEach(left::add);
        }
        start(boss, left.remove(boss.getRandom().nextInt(left.size())));
    }

    private void start(Boss boss, Pages.Page page) {
        Attack attack = page.attack().apply(this, boss);
        running.add(attack);
        if (attack.instrument() != null) {
            Bula.wake(boss, attack.instrument());
        }
        attack.begin();
    }

    private void end(Boss boss, Attack attack, boolean whole) {
        attack.end(whole);
        if (attack.instrument() != null
                && running.stream().noneMatch(one -> one.instrument() == attack.instrument())) {
            Bula.sleep(boss, attack.instrument());
        }
        pause = PAUSES[Math.min(boss.phase(), PAUSES.length - 1)];
    }

    /** Breaks off whatever goes on. */
    public void stop(Boss boss) {
        if (running.isEmpty()) {
            return;
        }
        List<Attack> broken = List.copyOf(running);
        running.clear();
        broken.forEach(attack -> end(boss, attack, false));
        boss.loop("");
        if (!boss.isDeadOrDying() && !boss.isWeak()) {
            boss.stopAnimation();
        }
    }

    /** He gave up, or a new fight begins. */
    public void reset(Boss boss) {
        stop(boss);
        clean(boss);
        left.clear();
        pause = FIRST_PAUSE;
    }

    private static void clean(Boss boss) {
        boss.loop("");
        Bula.sleepAll(boss);
    }

    /**
     * Whom his attacks go for, his target first. If nobody is in the fight, as when an operator in
     * creative tries an attack, whoever is nearest.
     */
    List<LivingEntity> prey(Boss boss) {
        LivingEntity target = boss.getTarget();
        List<LivingEntity> prey =
                new ArrayList<>(
                        boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL));
        prey.sort(
                Comparator.<LivingEntity>comparingInt(one -> one == target ? 0 : 1)
                        .thenComparingDouble(boss::distanceToSqr));
        if (prey.isEmpty()) {
            Player near = boss.level().getNearestPlayer(boss, WATCHED_FROM);
            if (near != null) {
                prey.add(near);
            }
        }
        return prey;
    }
}
