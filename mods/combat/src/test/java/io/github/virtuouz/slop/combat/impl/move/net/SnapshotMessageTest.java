package io.github.virtuouz.slop.combat.impl.move.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Timing;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Actor;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.core.api.combat.MoveDriver.Entry;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SnapshotMessageTest {
    private static final MoveHeader HEADER =
            new MoveHeader(new Visit(new Actor(new UUID(1, 2), 3), 4, 7, 2), 9, "sword-r3", 10, 10);

    private static <T> void roundTrip(StreamCodec<FriendlyByteBuf, T> codec, T value) {
        FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
        try {
            codec.encode(wire, value);
            assertEquals(value, codec.decode(wire));
            assertFalse(wire.isReadable());
        } finally {
            wire.release();
        }
    }

    @Test
    void confirmedBranchIncludesClockRouteAndCurrentFacingEvenWhenLocked() {
        Stand at = new Stand(new Vec3(14440000.125, 64, 1), 75.25, -4);
        Stand lock = new Stand(Vec3.ZERO, -40, 3);
        Run.Passed route = new Run.Passed(18, List.of(new Vec3(-.5, 0, 1), new Vec3(-.25, 0, 2)));
        for (int way : List.of(0, 1)) {
            RunMessage run =
                    new RunMessage(
                            8,
                            10,
                            7,
                            ResourceLocation.parse("trial:sword"),
                            "wrath",
                            way,
                            StepWay.NONE,
                            2.5f,
                            8,
                            0,
                            2,
                            .7,
                            1.25f,
                            1,
                            true,
                            true,
                            false,
                            .75,
                            lock,
                            at.feet(),
                            Entry.NONE,
                            false,
                            route);
            Timing timing = new Timing(List.of(0., 3., 8.), List.of(0., 2., 7.));
            SnapshotMessage.Active active =
                    new SnapshotMessage.Active(run, 4.5, 3.5, "catch", 8, timing, 2, true);
            roundTrip(
                    SnapshotMessage.CODEC,
                    new SnapshotMessage(
                            8,
                            HEADER,
                            7,
                            at,
                            true,
                            false,
                            false,
                            0,
                            Vec3.ZERO,
                            new SnapshotMessage.Protection(4, 10),
                            SnapshotMessage.Guard.DOWN,
                            "",
                            List.of(new SnapshotMessage.Anchor("heel", at.feet(), 75)),
                            Optional.of(active)));
        }
    }

    @Test
    void aLateContactAndEndStillNameTheOriginalVisit() {
        var visit = Optional.of(HEADER.visit());
        roundTrip(EndMessage.CODEC, new EndMessage(8, 10, 7, End.STOPPED, visit));
        roundTrip(
                ContactMessage.CODEC,
                new ContactMessage(
                        new Contact(8, 7, "edge", Graph.Side.MAIN, 2.25, 18, Vec3.ZERO),
                        true,
                        visit));
    }

    @Test
    void idleAndTerminalStateNeedNoRun() {
        roundTrip(
                SnapshotMessage.CODEC,
                new SnapshotMessage(
                        8,
                        HEADER,
                        7,
                        new Stand(Vec3.ZERO, 0, 0),
                        true,
                        true,
                        false,
                        0,
                        Vec3.ZERO,
                        SnapshotMessage.Protection.NONE,
                        SnapshotMessage.Guard.SHIELD,
                        "stopped",
                        List.of(),
                        Optional.empty()));
        roundTrip(
                CommandReply.CODEC,
                new CommandReply(
                        HEADER,
                        12,
                        CommandReply.Command.ABILITY,
                        17,
                        13,
                        3,
                        7,
                        3,
                        8,
                        7,
                        9,
                        180,
                        -80,
                        CommandReply.Result.STALE,
                        "stale"));
    }
}
