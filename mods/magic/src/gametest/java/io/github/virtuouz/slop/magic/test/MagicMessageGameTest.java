package io.github.virtuouz.slop.magic.test;

import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.impl.Messages;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.trace.Judge;
import io.github.virtuouz.slop.magic.impl.trace.TracePoint;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.world.phys.Vec3;

/** What comes over the line, and the data. */
public final class MagicMessageGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void aDrawingKeepsItsPlaceAndSide(GameTestHelper helper) {
        Vec3 at = new Vec3(14_999_999.03125, 88.5, -14_999_999.0625);
        SpellShape shape =
                new SpellShape(
                        SpellShape.next(),
                        Casters.spell("ribs"),
                        at,
                        new Vec3(0, 0, -1),
                        0,
                        5,
                        3,
                        .75F,
                        2,
                        11,
                        109);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (SpellShape.Side side : SpellShape.Side.values()) {
                var view =
                        new SpellShape.View(
                                shape,
                                137,
                                0xab78ff,
                                side,
                                side == SpellShape.Side.OWN
                                        ? Optional.empty()
                                        : Optional.of(Casters.spell("old_bone")));
                SpellShape.View.CODEC.encode(buffer, view);
                helper.assertTrue(
                        SpellShape.View.CODEC.decode(buffer).equals(view), "Changed the drawing");
                helper.assertTrue(!buffer.isReadable(), "Trailing bytes");
            }
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    private static Messages.Trace read(ByteBuf buffer) {
        Messages.Trace trace = Messages.Trace.CODEC.decode(buffer);
        if (buffer.isReadable()) {
            throw new IllegalStateException("Left over, which throws the player out");
        }
        return trace;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTraceArrivesAsItWasDrawn(GameTestHelper helper) {
        var sent =
                new Messages.Trace(
                        7,
                        List.of(
                                new TracePoint(-0.85F, 0.35F, 0),
                                new TracePoint(1.6F, -1.6F, 400),
                                new TracePoint(0.1234567F, 0, 90_000)));
        ByteBuf buffer = Unpooled.buffer();
        Messages.Trace.CODEC.encode(buffer, sent);
        helper.assertTrue(buffer.readableBytes() < 30, "Too large: " + buffer.readableBytes());
        helper.assertTrue(read(buffer).equals(sent), "Changed on its way");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nonsenseIsReadAsNothing(GameTestHelper helper) {
        ByteBuf many = Unpooled.buffer();
        VarInt.write(many, 1);
        VarInt.write(many, Judge.MOST_POINTS + 1);
        many.writeZero((Judge.MOST_POINTS + 1) * 5);
        helper.assertTrue(read(many).points().isEmpty(), "Too many points were taken");

        ByteBuf huge = Unpooled.buffer();
        VarInt.write(huge, 1);
        VarInt.write(huge, Integer.MAX_VALUE);
        helper.assertTrue(read(huge).points().isEmpty(), "A huge number was believed");

        ByteBuf shorter = Unpooled.buffer();
        VarInt.write(shorter, 1);
        VarInt.write(shorter, 20);
        shorter.writeZero(31);
        helper.assertTrue(read(shorter).points().isEmpty(), "Half a trace was taken");

        ByteBuf overflow = Unpooled.buffer();
        VarInt.write(overflow, 1);
        VarInt.write(overflow, 3);
        for (int i = 0; i < 3; i++) {
            overflow.writeInt(0);
            VarInt.write(overflow, Integer.MAX_VALUE);
        }
        helper.assertTrue(read(overflow).points().isEmpty(), "Time ran over");

        Random random = new Random(364);
        for (int i = 0; i < 2000; i++) {
            byte[] bytes = new byte[random.nextInt(200)];
            random.nextBytes(bytes);
            read(Unpooled.wrappedBuffer(bytes));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void allSpellsCanBeRead(GameTestHelper helper) {
        // Those of the test's own pack have mistakes on purpose, see SpellGameTest.
        List<String> problems =
                MagicData.problems(helper.getLevel().registryAccess()).stream()
                        .filter(problem -> !problem.contains("mypack"))
                        .toList();
        helper.assertTrue(problems.isEmpty(), String.join("\n", problems));
        helper.succeed();
    }
}
