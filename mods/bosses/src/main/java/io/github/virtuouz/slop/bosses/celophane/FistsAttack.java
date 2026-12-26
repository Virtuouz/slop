package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.wound.WoundAttack;
import io.github.virtuouz.slop.bosses.wound.WoundLook;
import io.github.virtuouz.slop.bosses.wound.Wounds;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * She reaches into a Wound beside her as into a sleeve, and her fist comes down out of another one
 * over a player. One after the other, on each of them in turn, a little ahead of who runs. Their
 * rings never touch, so there is always a way out between them.
 *
 * <p>Her clips for it are {@code arm_in}, {@code arm_held} and {@code arm_out}.
 */
final class FistsAttack extends WoundAttack<FistsAttack.Numbers> {
    /**
     * @param wound how a Wound over a player looks, and how long it warns
     * @param sleeve the same of the one beside her
     * @param skins of the fist, by her form
     * @param fists how many for one player
     * @param fistsPerPlayer how many more for each further one
     * @param mostFists however many players there are
     * @param gapSeconds from one ring to the next
     * @param damage of one fist, before armor
     * @param staysSeconds how long it is stuck in the ground
     * @param letsGoAfter hits, after which it goes home sooner; 0 for never
     * @param apart free ground between two rings, in blocks
     * @param lead how far ahead of a running player: 1 is where they are when it strikes
     */
    record Numbers(
            ResourceLocation wound,
            ResourceLocation sleeve,
            Map<String, String> skins,
            int fists,
            int fistsPerPlayer,
            int mostFists,
            double gapSeconds,
            double damage,
            double staysSeconds,
            int letsGoAfter,
            double apart,
            double lead) {
        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "wound",
                                                        ResourceLocation.CODEC,
                                                        SlopBosses.id("fist"))
                                                .forGetter(Numbers::wound),
                                        Settings.setting(
                                                        "sleeve",
                                                        ResourceLocation.CODEC,
                                                        SlopBosses.id("sleeve"))
                                                .forGetter(Numbers::sleeve),
                                        Settings.setting(
                                                        "skins",
                                                        Wounds.SKINS_BY_FORM,
                                                        Map.of(Wounds.USUAL, Wounds.PORCELAIN))
                                                .forGetter(Numbers::skins),
                                        count("fists", 1, 3).forGetter(Numbers::fists),
                                        count("fists_per_player", 0, 1)
                                                .forGetter(Numbers::fistsPerPlayer),
                                        count("most_fists", 1, 12).forGetter(Numbers::mostFists),
                                        number("gap_seconds", 0.1, 10, 0.7)
                                                .forGetter(Numbers::gapSeconds),
                                        number("damage", 0, 1000, 40).forGetter(Numbers::damage),
                                        number("stays_seconds", 0.1, 30, 2)
                                                .forGetter(Numbers::staysSeconds),
                                        count("lets_go_after", 0, 4)
                                                .forGetter(Numbers::letsGoAfter),
                                        number("apart", 1, 16, 1.5).forGetter(Numbers::apart),
                                        number("lead", 0, 3, 0.5).forGetter(Numbers::lead))
                                .apply(i, Numbers::new));

        private static MapCodec<Integer> count(String name, int min, int usual) {
            return Settings.setting(name, Codec.intRange(min, 100), usual);
        }

        private static MapCodec<Double> number(String name, double min, double max, double usual) {
            return Settings.setting(name, Codec.doubleRange(min, max), usual);
        }

        /** How many come, for so many players. */
        int count(int players) {
            return Math.min(mostFists, fists + fistsPerPlayer * Math.max(0, players - 1));
        }
    }

    /** From its start until the first ring shows: by then her hand is on its way in. */
    static final int REACH = 20;

    private static final String IN = "arm_in_";
    private static final String HELD = "arm_held_";
    private static final String OUT = "arm_out_";
    private static final int CLIP = 52;
    // Of arm_out, when her hand has left the crack.
    private static final int LEAVES = 26;

    // A place this far from the wished one will still do, beside what the ring needs itself.
    private static final double FARTHEST = 6;

    /** Where her cracks are in the model, in blocks: to the left, up and to the front. */
    static final Vec3 LEFT_CRACK = new Vec3(9.12, 28.23, 2.48);

    static final Vec3 RIGHT_CRACK = new Vec3(-9.66, 27.95, 3.13);

    private String side = "";
    @Nullable private WoundLook look;
    @Nullable private AttackEffect sleeve;
    private int left;
    private int turn;
    // Whether her arm is in it: no longer once she cries out or takes it back.
    private boolean reaching;
    private boolean leaving;

    FistsAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        List<? extends LivingEntity> targets = targets();
        look = Wounds.look(settings.wound()).orElse(null);
        if (targets.isEmpty() || look == null) {
            return false;
        }
        Vec3 first = targets.getFirst().position().subtract(boss.position());
        // Through the crack on the other side, so that her arm never hides who is meant.
        Vec3 front = Vec3.directionFromRotation(0, boss.yBodyRot);
        boolean onLeft = first.x * front.z - first.z * front.x > 0;
        side = onLeft ? "right" : "left";
        boss.play(IN + side, CLIP);
        loop(HELD + side);
        reaching = true;
        openSleeve(front, onLeft ? RIGHT_CRACK : LEFT_CRACK);
        left = settings.count(targets.size());
        for (int i = 0; i < left; i++) {
            at(REACH + i * ticks(settings.gapSeconds()), this::next);
        }
        return true;
    }

    private void openSleeve(Vec3 front, Vec3 crack) {
        WoundLook small = Wounds.look(settings.sleeve()).orElse(null);
        if (small == null) {
            return;
        }
        float scale = boss.getScale();
        small = small.sized(scale);
        Vec3 at =
                boss.position()
                        .add(front.scale(crack.z * scale))
                        .add(
                                front.z * crack.x * scale,
                                crack.y * scale - small.height(),
                                -front.x * crack.x * scale);
        // It closes when she takes her arm out, however long that is.
        sleeve =
                Wounds.open(
                        level,
                        boss,
                        small,
                        at,
                        new Wounds.Spot(
                                boss.yBodyRot,
                                Wounds.skinOf(boss, settings.skins()),
                                false,
                                20 * 600,
                                0,
                                boss.getId()));
    }

    /** An operator who isn't in the fight can look at it too. */
    private List<? extends LivingEntity> targets() {
        return CelophaneFight.targets(boss, isOrdered() ? everyone() : List.of());
    }

    private void next() {
        left--;
        List<? extends LivingEntity> targets = targets();
        if (!reaching || targets.isEmpty()) {
            left = 0;
            return;
        }
        LivingEntity target = targets.get(turn++ % targets.size());
        Vec3 ahead =
                ((CelophaneFight) boss.behavior())
                        .lightning()
                        .heading(target.getUUID())
                        .scale(look.warnTicks() * settings.lead());
        double radius = look.ring().radius();
        Vec3 at =
                room(
                        target.position().add(ahead),
                        radius,
                        settings.apart(),
                        radius + settings.apart() + FARTHEST);
        if (at != null) {
            strike(
                    look,
                    at,
                    yawTo(at),
                    new Blow(
                            Wounds.skinOf(boss, settings.skins()),
                            side.equals("left"),
                            settings.damage(),
                            ticks(settings.staysSeconds()),
                            settings.letsGoAfter()));
        }
    }

    @Override
    protected void act() {
        if (reaching && !boss.animation().isEmpty() && !boss.animation().equals(IN + side)) {
            // Her cry at the change of phase. What is on its way strikes all the same.
            reaching = false;
            endLoop(HELD + side);
            closeSleeve();
            letGo();
        }
        if (left > 0 || !fists().isEmpty()) {
            return;
        }
        if (!reaching && !leaving) {
            finish();
        } else if (reaching && tick >= CLIP) {
            reaching = false;
            leaving = true;
            endLoop(HELD + side);
            boss.play(OUT + side, CLIP);
            at(tick + LEAVES, this::closeSleeve);
            at(tick + CLIP, this::finish);
        }
    }

    private void closeSleeve() {
        if (sleeve != null) {
            Wounds.letGo(sleeve);
        }
    }

    /** She stays as she is while her arm is in it. */
    @Override
    protected boolean turns() {
        return false;
    }

    @Override
    protected void ended(Ending ending) {
        super.ended(ending);
        if (sleeve != null && ending == Ending.UNLOADED) {
            sleeve.discard();
        }
        closeSleeve();
        if (ending != Ending.WHOLE
                && (boss.animation().equals(IN + side) || boss.animation().equals(OUT + side))) {
            boss.stopAnimation();
        }
    }
}
