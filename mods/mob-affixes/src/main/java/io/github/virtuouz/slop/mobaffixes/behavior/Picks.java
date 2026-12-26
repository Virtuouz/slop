package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.Pick;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Whom in a fight a move is aimed at. The mob's target, the main one, is {@link Aggro}'s choice: a
 * move may be aimed at another of the players in the fight. Alone, nothing here draws a random
 * number or changes anything, as there is only ever one to choose.
 */
public final class Picks {
    /** The most players a move is shared between. */
    static final int SPREAD_MOST = 3;

    // Around a player, for a move without a radius of its own.
    private static final double CLUSTER_RADIUS = 3;

    // Whom FARTHEST or OTHER last chose, so that it isn't them twice in a row.
    private static final AttachmentType<UUID> LAST =
            AttachmentRegistry.create(SlopMobAffixes.id("last_picked"));

    // Whom a called one was sent after.
    private static final AttachmentType<LivingEntity> PREY =
            AttachmentRegistry.create(SlopMobAffixes.id("sent_after"));

    private Picks() {}

    /** The setting of a move, or MAIN for one without. */
    static Pick of(Values values, String move) {
        Double pick =
                SlopMobAffixes.CONFIG.get().keyword(values.keyword()).values().get(move + "_picks");
        return pick == null ? Pick.MAIN : Pick.values()[pick.intValue()];
    }

    /** The players in the fight that the mob can see. */
    static List<LivingEntity> fighters(Mob mob) {
        List<LivingEntity> fighters = new ArrayList<>();
        for (Aggro.Fighter fighter : Aggro.fight(mob)) {
            if (fighter.canSee() && Effects.canAffect(fighter.player())) {
                fighters.add(fighter.player());
            }
        }
        return fighters;
    }

    /**
     * Those a move could be aimed at, the best first. All of them are equally good for OTHER, and
     * all of them are meant for ALL. If nobody fits, it is the main target, and if the move can't
     * reach that one either, nobody.
     *
     * @param fits whether the move can reach this one
     * @param mark above 0 for someone the boss has marked, the higher the more
     * @param markedFirst whether a marked one comes before the setting
     */
    static List<LivingEntity> candidates(
            Mob mob,
            LivingEntity main,
            Pick pick,
            List<LivingEntity> fighters,
            Predicate<LivingEntity> fits,
            ToDoubleFunction<LivingEntity> mark,
            boolean markedFirst,
            String move,
            Values values) {
        boolean mainFits = fits.test(main) && mob.hasLineOfSight(main);
        List<LivingEntity> players = new ArrayList<>(fighters.stream().filter(fits).toList());
        Comparator<LivingEntity> mainFirst = Comparator.comparingInt(foe -> foe == main ? 0 : 1);

        if (markedFirst || pick == Pick.MARKED) {
            List<LivingEntity> marked = new ArrayList<>(players);
            if (mainFits && !marked.contains(main)) {
                marked.add(main);
            }
            marked.removeIf(foe -> mark.applyAsDouble(foe) <= 0);
            marked.sort(
                    Comparator.comparingDouble(mark)
                            .reversed()
                            .thenComparing(mainFirst)
                            .thenComparingDouble(mob::distanceToSqr));
            if (!marked.isEmpty()) {
                return List.of(marked.getFirst());
            }
        }
        // Aimed at those who stand, if there are any. What is meant for all spares nobody.
        List<LivingEntity> standing = new ArrayList<>(Downed.standingFirst(players));
        switch (pick) {
            case FARTHEST -> {
                players = standing;
                players.sort(
                        Comparator.<LivingEntity>comparingDouble(mob::distanceToSqr).reversed());
                skipLast(mob, players);
            }
            case OTHER -> {
                players.remove(main);
                players = new ArrayList<>(Downed.standingFirst(players));
                skipLast(mob, players);
            }
            case CLUSTER -> {
                double radius = radius(move, values);
                List<LivingEntity> all = List.copyOf(players);
                players = standing;
                players.sort(
                        Comparator.<LivingEntity>comparingLong(spot ->
                                        all.stream()
                                                .filter(foe -> foe.closerThan(spot, radius))
                                                .count())
                                .reversed()
                                .thenComparing(mainFirst));
            }
            case ALL -> players.sort(mainFirst);
            case MAIN, MARKED -> players.clear();
        }
        if (!players.isEmpty()) {
            return players;
        }
        return mainFits ? List.of(main) : List.of();
    }

    private static double radius(String move, Values values) {
        boolean has =
                SlopMobAffixes.CONFIG
                        .get()
                        .keyword(values.keyword())
                        .values()
                        .containsKey(move + "_radius");
        return has ? Math.max(CLUSTER_RADIUS, values.get(move + "_radius")) : CLUSTER_RADIUS;
    }

    private static void skipLast(Mob mob, List<LivingEntity> players) {
        UUID last = mob.getAttached(LAST);
        if (players.size() > 1) {
            players.removeIf(foe -> foe.getUUID().equals(last));
        }
    }

    /** The one of the candidates that the move goes to, or null for none. */
    static @Nullable LivingEntity draw(Mob mob, Pick pick, List<LivingEntity> candidates) {
        if (candidates.isEmpty()) {
            return null;
        }
        LivingEntity aim =
                pick == Pick.OTHER && candidates.size() > 1
                        ? candidates.get(mob.getRandom().nextInt(candidates.size()))
                        : candidates.getFirst();
        if (pick == Pick.FARTHEST || pick == Pick.OTHER) {
            mob.setAttached(LAST, aim.getUUID());
        }
        return aim;
    }

    /**
     * For a ranged lesser ability: now and then another player in the fight that it can reach,
     * instead of the mob's target.
     */
    static LivingEntity instead(
            Mob mob, LivingEntity main, Values values, Move move, Predicate<LivingEntity> fits) {
        String chance = move.name() + "_other_chance";
        if (!SlopMobAffixes.CONFIG.get().keyword(values.keyword()).values().containsKey(chance)) {
            return main;
        }
        List<LivingEntity> others = new ArrayList<>(fighters(mob));
        others.removeIf(foe -> foe == main || !fits.test(foe));
        if (others.isEmpty() || mob.getRandom().nextDouble() >= values.get(chance)) {
            return main;
        }
        others = new ArrayList<>(Downed.standingFirst(others));
        skipLast(mob, others);
        return draw(mob, Pick.OTHER, others);
    }

    /** The player in the fight nearest the mob, or else its target. */
    static LivingEntity nearest(Mob mob, LivingEntity main) {
        return Downed.standingFirst(fighters(mob)).stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr))
                .orElse(main);
    }

    /** Sends the called ones after one each of those a move is shared between. */
    static void share(Attack attack, List<? extends Mob> called) {
        List<LivingEntity> players = attack.shared();
        if (players.size() < 2) {
            return;
        }
        for (int i = 0; i < called.size(); i++) {
            LivingEntity prey = players.get(i % players.size());
            called.get(i).setAttached(PREY, prey);
            called.get(i).setTarget(prey);
        }
    }

    /**
     * What a called one's target becomes when this one is asked for. Its own goals, and a vex's
     * copy of its caller's target, would soon have them all after the same player again, and one
     * that sees less far than its caller would lose a distant player. Once a player hurts it, it is
     * like any other.
     */
    public static @Nullable LivingEntity kept(Mob mob, @Nullable LivingEntity requested) {
        LivingEntity prey = mob.getAttached(PREY);
        if (prey == null) {
            return requested;
        }
        boolean over =
                mob.getLastHurtByMob() instanceof Player
                        || prey.isRemoved()
                        || prey.level() != mob.level()
                        || !Effects.canAffect(prey);
        if (over) {
            mob.removeAttached(PREY);
            return requested;
        }
        return requested == null || requested instanceof Player ? prey : requested;
    }

    /** A short tone only they hear, to someone a move turns to who isn't the main target. */
    static void call(LivingEntity foe) {
        if (foe instanceof ServerPlayer player) {
            player.playNotifySound(
                    SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.HOSTILE, 1, 0.7F);
        }
    }
}
