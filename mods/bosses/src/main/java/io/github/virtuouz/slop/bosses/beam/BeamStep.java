package io.github.virtuouz.slop.bosses.beam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.scene.EndReason;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.StepContext;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A scene step that fires a beam. Places are offsets from the scene's origin, except {@code from}
 * with a {@code target}: then it is from that boss, to its right, up and ahead.
 *
 * @param target the name of a placed boss the beam comes from
 * @param part its hitbox the beam comes from
 * @param to what it sweeps over, point by point
 * @param follow instead: it goes after the nearest player, this many blocks a second
 * @param hold the scene's clock stands until the beam is over, and a restart fires it again
 */
public record BeamStep(
        ResourceLocation beam,
        Vec3 from,
        Optional<String> target,
        String part,
        List<Vec3> to,
        Optional<Double> follow,
        boolean hold)
        implements SceneStep {
    static final ResourceLocation TYPE = SlopBosses.id("beam");
    static final MapCodec<BeamStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("beam")
                                            .forGetter(BeamStep::beam),
                                    Vec3.CODEC
                                            .optionalFieldOf("from", Vec3.ZERO)
                                            .forGetter(BeamStep::from),
                                    Codec.STRING
                                            .optionalFieldOf("target")
                                            .forGetter(BeamStep::target),
                                    Codec.STRING
                                            .optionalFieldOf("part", "")
                                            .forGetter(BeamStep::part),
                                    Vec3.CODEC
                                            .listOf()
                                            .optionalFieldOf("to", List.of())
                                            .forGetter(BeamStep::to),
                                    Codec.doubleRange(0, 64)
                                            .optionalFieldOf("follow")
                                            .forGetter(BeamStep::follow),
                                    Codec.BOOL
                                            .optionalFieldOf("hold", false)
                                            .forGetter(BeamStep::hold))
                            .apply(i, BeamStep::new));

    // The beams of running scenes, by run and by this step's place in it.
    private static final Map<String, BeamHandle> FIRED = new ConcurrentHashMap<>();

    /** The server stops: a saved scene that loads again fires its beam anew. */
    static void forget() {
        FIRED.clear();
    }

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public int duration() {
        return GreatBeams.definition(beam).map(b -> BeamClock.of(b).end()).orElse(0);
    }

    @Override
    public boolean mayHold() {
        return hold;
    }

    private String key(StepContext context) {
        return context.run() + "/" + System.identityHashCode(this);
    }

    @Override
    public boolean run(StepContext context) {
        BeamHandle fired = FIRED.get(key(context));
        if (fired == null) {
            // A jump over it doesn't fire it: nobody could have got out of its way.
            if (context.skipping()) {
                return true;
            }
            var handle = fire(context);
            if (handle.isEmpty()) {
                SlopBosses.LOGGER.warn("A scene can't fire the beam {}", beam);
                return true;
            }
            fired = handle.get();
            FIRED.put(key(context), fired);
        }
        return !hold || fired.over() || context.skipping();
    }

    private Optional<BeamHandle> fire(StepContext context) {
        Vec3 origin = context.origin();
        BeamSource source = BeamSource.at(origin.add(from));
        Entity caster = null;
        if (target.isPresent()) {
            if (!(context.placed(target.get()).orElse(null) instanceof Boss boss)) {
                return Optional.empty();
            }
            source = BeamSource.of(boss, part, from);
            caster = boss;
        }
        BeamPath path;
        if (follow.isPresent()) {
            Player nearest =
                    context.level()
                            .getNearestPlayer(origin.x, origin.y, origin.z, context.radius(), true);
            if (nearest == null) {
                return Optional.empty();
            }
            path = BeamPath.follow(nearest, follow.get());
        } else {
            path = BeamPath.sweep(to.stream().map(origin::add).toList());
        }
        return GreatBeams.fire(context.level(), beam, source, path, caster);
    }

    @Override
    public void ended(StepContext context, EndReason reason) {
        BeamHandle fired = FIRED.remove(key(context));
        // A scene that ran to its end leaves its fire burning.
        if (fired != null && reason != EndReason.COMPLETED) {
            fired.cancel();
        }
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        if (to.isEmpty() && follow.isEmpty()) {
            return Optional.of("a beam needs \"to\" or \"follow\"");
        }
        return target.filter(name -> !placed.contains(name))
                .map(name -> "no earlier step places \"" + name + "\"");
    }
}
