package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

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
        float mainLength,
        float offLength,
        boolean mirrored,
        boolean locked,
        boolean held,
        double far,
        Stand at)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RunMessage> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "move_run"));

    public static final StreamCodec<FriendlyByteBuf, RunMessage> CODEC =
            StreamCodec.of(RunMessage::write, RunMessage::read);

    /**
     * @param stand where the body stands. Not used while a thrown weapon is locked
     */
    public static RunMessage of(int entity, int answered, Run run, Stand stand, double now) {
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
                (float) ask.mainLength(),
                (float) ask.offLength(),
                ask.mirrored(),
                run.lock() != null,
                run.held(),
                run.far(),
                run.lock() != null ? run.lock() : stand);
    }

    /**
     * The same run in a player's game, or empty if it doesn't know the move.
     *
     * @param now that game's own time
     */
    public Optional<Run> run(Function<ResourceLocation, Optional<Plan>> plans, double now) {
        Ask ask = new Ask(move, speed, mainLength, offLength, mirrored, Set.of(), Steering.NONE);
        return plans.apply(move)
                .filter(plan -> plan.node(node) != null && way < plan.graph().ways().size())
                .filter(plan ->
                        steered == StepWay.NONE || plan.node(node).steer().containsKey(steered))
                .map(plan ->
                        Run.at(
                                        action, plan, ask, node, way, steered, now - age, before,
                                        behind, false)
                                .reaching(far))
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
        to.writeFloat(message.mainLength);
        to.writeFloat(message.offLength);
        to.writeBoolean(message.mirrored);
        to.writeBoolean(message.locked);
        to.writeBoolean(message.held);
        to.writeDouble(message.far);
        to.writeVec3(message.at.feet());
        to.writeFloat((float) message.at.yaw());
        to.writeFloat((float) message.at.pitch());
    }

    private static RunMessage read(FriendlyByteBuf from) {
        return new RunMessage(
                from.readVarInt(),
                from.readVarInt(),
                from.readVarInt(),
                from.readResourceLocation(),
                from.readUtf(32),
                from.readByte(),
                from.readEnum(StepWay.class),
                from.readFloat(),
                from.readFloat(),
                from.readDouble(),
                from.readDouble(),
                from.readFloat(),
                from.readFloat(),
                from.readBoolean(),
                from.readBoolean(),
                from.readBoolean(),
                from.readDouble(),
                new Stand(from.readVec3(), from.readFloat(), from.readFloat()));
    }

    @Override
    public CustomPacketPayload.Type<RunMessage> type() {
        return TYPE;
    }
}
