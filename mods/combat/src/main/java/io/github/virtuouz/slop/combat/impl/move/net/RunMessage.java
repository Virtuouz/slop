package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.core.api.combat.MoveDriver.Entry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What somebody does now. Sent as a move begins, goes on in another node or locks a thrown weapon,
 * to correct a player's game, and to whoever comes to see it later.
 *
 * @param entity who
 * @param answered the number of the player's last message that the server has dealt with
 * @param way as in {@link Run}, and {@code steered} too
 * @param age how long the node has run, in ticks
 * @param before how long the action took before this node
 * @param behind as in {@link Run}, and {@code held} and {@code far} too
 * @param at where the body stands, or stood as the weapon was locked
 * @param feet where the body stands in any case
 * @param entry as in {@link Ask}
 * @param joined it began at the very moment at which the body's last move ended
 * @param passed as in {@link Run}
 */
public record RunMessage(
        int entity,
        int answered,
        int action,
        ResourceLocation move,
        String node,
        int way,
        StepWay steered,
        float age,
        float before,
        double behind,
        double speed,
        double tempo,
        float mainLength,
        float offLength,
        boolean mirrored,
        boolean locked,
        boolean held,
        double far,
        Stand at,
        Vec3 feet,
        Entry entry,
        boolean joined,
        @Nullable Run.Passed passed)
        implements CustomPacketPayload {

    /** As it was before there were passes. */
    public RunMessage(
            int entity,
            int answered,
            int action,
            ResourceLocation move,
            String node,
            int way,
            StepWay steered,
            float age,
            float before,
            double behind,
            double speed,
            float mainLength,
            float offLength,
            boolean mirrored,
            boolean locked,
            boolean held,
            double far,
            Stand at,
            Vec3 feet,
            Entry entry,
            boolean joined) {
        this(
                entity,
                answered,
                action,
                move,
                node,
                way,
                steered,
                age,
                before,
                behind,
                speed,
                1,
                mainLength,
                offLength,
                mirrored,
                locked,
                held,
                far,
                at,
                feet,
                entry,
                joined,
                null);
    }

    public static final CustomPacketPayload.Type<RunMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "move_run"));

    public static final StreamCodec<FriendlyByteBuf, RunMessage> CODEC =
            StreamCodec.of(RunMessage::write, RunMessage::read);

    /**
     * @param stand where the body stands. Not used while a thrown weapon is locked
     */
    public static RunMessage of(int entity, int answered, Run run, Stand stand, double now) {
        return of(entity, answered, run, stand, now, false);
    }

    public static RunMessage of(
            int entity, int answered, Run run, Stand stand, double now, boolean joined) {
        Ask ask = run.ask();
        return new RunMessage(
                entity,
                answered,
                run.action(),
                ask.move(),
                run.node(),
                run.way(),
                run.steered(),
                (float) (now - run.start()),
                (float) run.before(),
                run.behind(),
                ask.speed(),
                ask.tempo(),
                (float) ask.mainLength(),
                (float) ask.offLength(),
                ask.mirrored(),
                run.lock() != null,
                run.held(),
                run.far(),
                run.lock() != null ? run.lock() : stand,
                stand.feet(),
                ask.entry(),
                joined,
                run.passed());
    }

    /**
     * The same run in a player's game, or empty if it doesn't know the move.
     *
     * @param now that game's own time
     */
    public Optional<Run> run(Function<ResourceLocation, Optional<Plan>> plans, double now) {
        Ask ask =
                new Ask(
                        move,
                        speed,
                        mainLength,
                        offLength,
                        mirrored,
                        Set.of(),
                        Steering.NONE,
                        entry,
                        tempo);
        return plans.apply(move)
                .filter(plan -> plan.node(node) != null && way < plan.graph().ways().size())
                .filter(plan ->
                        steered == StepWay.NONE || plan.node(node).steer().containsKey(steered))
                .map(plan ->
                        Run.at(
                                        action, plan, ask, node, way, steered, now - age, before,
                                        behind, false)
                                .reaching(far))
                .map(run ->
                        passed != null && run.part().pass().isPresent() ? run.passing(passed) : run)
                .map(run -> locked ? run.locked(at) : run)
                .map(run -> held ? run.kept() : run);
    }

    private static void write(FriendlyByteBuf to, RunMessage message) {
        to.writeVarInt(message.entity);
        to.writeVarInt(message.answered);
        to.writeVarInt(message.action);
        to.writeResourceLocation(message.move);
        to.writeUtf(message.node, 32);
        to.writeByte(message.way);
        to.writeEnum(message.steered);
        to.writeFloat(message.age);
        to.writeFloat(message.before);
        to.writeDouble(message.behind);
        to.writeDouble(message.speed);
        to.writeDouble(message.tempo);
        to.writeFloat(message.mainLength);
        to.writeFloat(message.offLength);
        to.writeBoolean(message.mirrored);
        to.writeBoolean(message.locked);
        to.writeBoolean(message.held);
        to.writeDouble(message.far);
        to.writeVec3(message.at.feet());
        to.writeFloat((float) message.at.yaw());
        to.writeFloat((float) message.at.pitch());
        if (message.locked) {
            to.writeVec3(message.feet);
        }
        to.writeBoolean(message.joined);
        boolean enters = !message.entry.equals(Entry.NONE);
        to.writeBoolean(enters);
        if (enters) {
            to.writeFloat((float) message.entry.turn());
            to.writeFloat((float) message.entry.approach());
            to.writeFloat((float) message.entry.ticks());
        }
        // 0: not looked at yet. 1: the node's own step. More: the corners of the way.
        Run.Passed passed = message.passed;
        to.writeByte(passed == null ? 0 : passed.way().size() + 1);
        if (passed != null && !passed.way().isEmpty()) {
            to.writeVarInt(passed.body());
            for (Vec3 corner : passed.way()) {
                to.writeFloat((float) corner.x);
                to.writeFloat((float) corner.z);
            }
        }
    }

    private static RunMessage read(FriendlyByteBuf from) {
        int entity = from.readVarInt();
        int answered = from.readVarInt();
        int action = from.readVarInt();
        ResourceLocation move = from.readResourceLocation();
        String node = from.readUtf(32);
        int way = from.readByte();
        StepWay steered = from.readEnum(StepWay.class);
        float age = from.readFloat();
        float before = from.readFloat();
        double behind = from.readDouble();
        double speed = from.readDouble();
        double tempo = from.readDouble();
        if (!(tempo >= .6 && tempo <= 1)) tempo = 1;
        float mainLength = from.readFloat();
        float offLength = from.readFloat();
        boolean mirrored = from.readBoolean();
        boolean locked = from.readBoolean();
        boolean held = from.readBoolean();
        double far = from.readDouble();
        Stand at = new Stand(from.readVec3(), from.readFloat(), from.readFloat());
        Vec3 feet = locked ? from.readVec3() : at.feet();
        boolean joined = from.readBoolean();
        Entry entry =
                from.readBoolean()
                        ? entry(from.readFloat(), from.readFloat(), from.readFloat())
                        : Entry.NONE;
        int corners = from.readByte() - 1;
        Run.Passed passed = corners < 0 ? null : Run.Passed.NONE;
        if (corners > 0) {
            int body = from.readVarInt();
            List<Vec3> around = new ArrayList<>();
            for (int i = 0; i < corners; i++) {
                around.add(new Vec3(from.readFloat(), 0, from.readFloat()));
            }
            // One that makes no sense is the node's own step.
            boolean sane =
                    corners >= 2 && around.stream().allMatch(v -> Double.isFinite(v.lengthSqr()));
            passed = sane ? new Run.Passed(body, List.copyOf(around)) : Run.Passed.NONE;
        }
        return new RunMessage(
                entity,
                answered,
                action,
                move,
                node,
                way,
                steered,
                age,
                before,
                behind,
                speed,
                tempo,
                mainLength,
                offLength,
                mirrored,
                locked,
                held,
                far,
                at,
                feet,
                entry,
                joined,
                passed);
    }

    /** Numbers that make no sense are no reason to lose the connection. */
    private static Entry entry(float turn, float approach, float ticks) {
        boolean sane = Float.isFinite(turn + approach) && ticks >= 1 && ticks <= Track.LONGEST;
        return sane ? new Entry(turn, approach, ticks) : Entry.NONE;
    }

    @Override
    public CustomPacketPayload.Type<RunMessage> type() {
        return TYPE;
    }
}
