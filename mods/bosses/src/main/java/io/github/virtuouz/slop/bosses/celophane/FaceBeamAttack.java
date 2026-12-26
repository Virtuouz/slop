package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.beam.BeamHandle;
import io.github.virtuouz.slop.bosses.beam.BeamPath;
import io.github.virtuouz.slop.bosses.beam.BeamPhase;
import io.github.virtuouz.slop.bosses.beam.BeamSource;
import io.github.virtuouz.slop.bosses.beam.GreatBeams;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Her face opens for a great beam. It comes during {@link DoomCast} and ends with it. */
final class FaceBeamAttack extends Attack<FaceBeamAttack.Numbers> {
    /**
     * @param beam which of the {@code slop_beam} files, with its times and its width
     * @param spares it keeps this far from whoever is in the grasp, beyond its own radius
     */
    record Numbers(ResourceLocation beam, double spares) {
        private static final Numbers USUAL = new Numbers(SlopBosses.id("doom"), 1);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting("beam", ResourceLocation.CODEC, USUAL.beam)
                                                .forGetter(Numbers::beam),
                                        Settings.setting(
                                                        "spares",
                                                        Codec.doubleRange(0, 64),
                                                        USUAL.spares)
                                                .forGetter(Numbers::spares))
                                .apply(i, Numbers::new));
    }

    private final CelophaneFight hers = (CelophaneFight) boss.behavior();
    private final DoomCast doom = hers.doom().attack();
    @Nullable private BeamHandle beam;
    private Vec3 aim = Vec3.ZERO;
    private boolean firing;

    FaceBeamAttack(Start<Numbers> start) {
        super(start);
    }

    @Nullable
    BeamHandle beam() {
        return beam;
    }

    @Override
    protected boolean begin() {
        List<ServerPlayer> open =
                doom == null || doom.state != DoomFight.State.CASTING ? List.of() : inTheOpen();
        if (open.isEmpty()) {
            return false;
        }
        aim = open.get(boss.getRandom().nextInt(open.size())).position();
        Optional<BeamHandle> fired =
                GreatBeams.fire(
                        level,
                        settings.beam(),
                        BeamSource.of(boss, "head", Vec3.ZERO),
                        BeamPath.at(aim),
                        boss);
        if (fired.isEmpty()) {
            return false;
        }
        beam = fired.get();
        hers.doom().beamBegins(this);
        boss.play(pose() + "_beam_charge", chargeTicks(beam));
        doom.face(aim);
        return true;
    }

    private String pose() {
        String clip = doom.hands.clip();
        return clip.isEmpty() ? "ground" : clip;
    }

    /** Whom it can be aimed at without coming near someone in the grasp. */
    private List<ServerPlayer> inTheOpen() {
        List<ServerPlayer> fighters = CelophaneFight.fighters(boss);
        BossPart head = boss.part("head");
        Vec3 from = head == null ? boss.getEyePosition() : head.position().add(0, 2, 0);
        double keep =
                GreatBeams.definition(settings.beam()).map(d -> d.radius()).orElse(6.0)
                        + settings.spares();
        ForceField field = doom.field;
        List<ServerPlayer> held =
                fighters.stream().filter(p -> field != null && field.holds(p)).toList();
        List<ServerPlayer> open = new ArrayList<>();
        for (ServerPlayer player : fighters) {
            if (!held.contains(player)
                    && held.stream()
                            .noneMatch(other ->
                                    distance(other.position(), from, player.position()) < keep)) {
                open.add(player);
            }
        }
        return open;
    }

    private static int chargeTicks(BeamHandle handle) {
        var timing = handle.definition().timing();
        return ticks(timing.charge() + timing.silence() + timing.line());
    }

    /** From a point to a beam that leaves {@code start} through {@code through} and goes on. */
    private static double distance(Vec3 point, Vec3 start, Vec3 through) {
        Vec3 way = through.subtract(start).normalize();
        double along = Math.max(0, point.subtract(start).dot(way));
        return point.distanceTo(start.add(way.scale(along)));
    }

    @Override
    protected void act() {
        BeamPhase phase = beam.phase();
        if (beam.over() || phase == BeamPhase.FADE || phase == BeamPhase.FIRE) {
            boss.loop(doom.hands.clip());
            boss.play(pose() + "_beam_end", DoomFight.BEAM_END_TICKS);
            doom.face(doom.spot.ground());
            finish();
            return;
        }
        // A hand that falls does so before her body trembles with the light.
        if (phase == BeamPhase.COLUMN) {
            if (!boss.animation().startsWith("doom_down_")) {
                if (!firing) {
                    boss.play(pose() + "_beam_fire", 1);
                }
                boss.loop(pose() + "_beam_fire");
            }
            firing = true;
        }
        doom.face(aim);
    }

    @Override
    protected void ended(Ending ending) {
        // After its time the fire it leaves goes on without her.
        if (beam != null && ending != Ending.WHOLE) {
            beam.cancel();
        }
        hers.doom().beamEnds();
    }
}
