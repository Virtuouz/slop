package io.github.virtuouz.slop.combat.impl.move.net;

import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Actor;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import net.minecraft.network.FriendlyByteBuf;

/** The same server identity on a decision and on the state it confirms. */
public record MoveHeader(
        Visit visit, long equipment, String revision, long acknowledged, int graphAck) {
    void write(FriendlyByteBuf out) {
        writeVisit(out, visit);
        out.writeVarLong(equipment);
        out.writeUtf(revision, 256);
        out.writeVarLong(acknowledged);
        out.writeVarInt(graphAck);
    }

    static MoveHeader read(FriendlyByteBuf in) {
        return new MoveHeader(
                readVisit(in),
                in.readVarLong(),
                in.readUtf(256),
                in.readVarLong(),
                in.readVarInt());
    }

    static void writeVisit(FriendlyByteBuf out, Visit visit) {
        out.writeUUID(visit.actor().uuid());
        out.writeVarLong(visit.actor().life());
        out.writeVarLong(visit.generation());
        out.writeVarLong(visit.action());
        out.writeVarLong(visit.visit());
    }

    static Visit readVisit(FriendlyByteBuf in) {
        return new Visit(
                new Actor(in.readUUID(), in.readVarLong()),
                in.readVarLong(),
                in.readVarLong(),
                in.readVarLong());
    }
}
