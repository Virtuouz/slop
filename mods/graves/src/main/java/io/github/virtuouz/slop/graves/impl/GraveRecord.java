package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.DynamicOps;
import io.github.virtuouz.slop.graves.api.Grave;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One grave as it is saved. It never changes: each step makes a new one, which counts once it is on
 * disk. The stacks in it are never handed out, only copies.
 *
 * @param born the number of this death among the moves of its owner, see {@link Moves}
 * @param whole how many ticks it stands
 * @param handovers what was given to players whose own file may not know of it yet
 * @param worth what the judges said when it was saved, 0 before, see {@link Judges}
 * @param paid whether its owner has paid to have it back
 * @param untold whether its owner has yet to hear that it was saved
 */
record GraveRecord(
        UUID id,
        UUID owner,
        String ownerName,
        long born,
        ResourceKey<Level> level,
        Vec3 pos,
        Component cause,
        long diedAt,
        int whole,
        State state,
        List<Kept> kept,
        int xp,
        List<Handover> handovers,
        double worth,
        boolean paid,
        boolean untold) {
    enum State {
        STANDING,
        DUE,
        /** Its items are being put into the world. Only a crash leaves a grave like this. */
        POPPING,
        SAVED
    }

    /**
     * What a player got with one of their moves.
     *
     * @param payment whether they paid for the grave with that move
     */
    record Handover(UUID to, long move, List<Kept> kept, int xp, boolean payment) {}

    GraveRecord with(State state) {
        return with(state, kept, xp, handovers);
    }

    GraveRecord with(State state, List<Kept> kept, int xp, List<Handover> handovers) {
        return new GraveRecord(
                id, owner, ownerName, born, level, pos, cause, diedAt, whole, state, kept, xp,
                handovers, worth, paid, untold);
    }

    GraveRecord at(Vec3 pos) {
        return new GraveRecord(
                id, owner, ownerName, born, level, pos, cause, diedAt, whole, state, kept, xp,
                handovers, worth, paid, untold);
    }

    /** Saved instead of popping, and the owner doesn't know yet. */
    GraveRecord saved(double worth) {
        return new GraveRecord(
                id,
                owner,
                ownerName,
                born,
                level,
                pos,
                cause,
                diedAt,
                whole,
                State.SAVED,
                kept,
                xp,
                handovers,
                worth,
                false,
                true);
    }

    GraveRecord paid(boolean paid) {
        return new GraveRecord(
                id, owner, ownerName, born, level, pos, cause, diedAt, whole, state, kept, xp,
                handovers, worth, paid, untold);
    }

    GraveRecord told() {
        return new GraveRecord(
                id, owner, ownerName, born, level, pos, cause, diedAt, whole, state, kept, xp,
                handovers, worth, paid, false);
    }

    /** Whether there is anything to get out of it. Without, nobody sees or hears of it. */
    boolean holds() {
        return xp > 0 || kept.stream().anyMatch(Kept::known);
    }

    boolean isBlank() {
        return xp == 0 && kept.isEmpty() && handovers.isEmpty();
    }

    boolean inWorld() {
        return state != State.SAVED && holds();
    }

    Grave view(int ticksLeft) {
        return new Grave(
                id,
                owner,
                ownerName,
                level,
                pos,
                cause,
                diedAt,
                (ticksLeft + 19) / 20,
                switch (state) {
                    case STANDING -> Grave.State.STANDING;
                    case DUE, POPPING -> Grave.State.DUE;
                    case SAVED -> Grave.State.SAVED;
                },
                kept.stream().filter(Kept::known).map(one -> one.stack().copy()).toList(),
                xp,
                worth,
                paid);
    }

    CompoundTag save(DynamicOps<Tag> ops) {
        CompoundTag tag = NbtUtils.addCurrentDataVersion(new CompoundTag());
        tag.putUUID("id", id);
        tag.putUUID("owner", owner);
        tag.putString("owner_name", ownerName);
        tag.putLong("born", born);
        tag.putString("level", level.location().toString());
        tag.putDouble("x", pos.x);
        tag.putDouble("y", pos.y);
        tag.putDouble("z", pos.z);
        ComponentSerialization.CODEC
                .encodeStart(ops, cause)
                .result()
                .ifPresent(text -> tag.put("cause", text));
        tag.putLong("died_at", diedAt);
        tag.putInt("whole", whole);
        tag.putString("state", state.name().toLowerCase(Locale.ROOT));
        tag.put("items", Kept.save(kept, ops));
        tag.putInt("xp", xp);
        ListTag given = new ListTag();
        for (Handover one : handovers) {
            CompoundTag part = new CompoundTag();
            part.putUUID("to", one.to);
            part.putLong("move", one.move);
            part.put("items", Kept.save(one.kept, ops));
            part.putInt("xp", one.xp);
            part.putBoolean("payment", one.payment);
            given.add(part);
        }
        tag.put("handovers", given);
        tag.putDouble("worth", worth);
        tag.putBoolean("paid", paid);
        tag.putBoolean("untold", untold);
        return tag;
    }

    /** Throws if it is no grave. */
    static GraveRecord load(CompoundTag tag, DynamicOps<Tag> ops) {
        List<Handover> handovers = new ArrayList<>();
        for (Tag one : tag.getList("handovers", Tag.TAG_COMPOUND)) {
            CompoundTag part = (CompoundTag) one;
            handovers.add(
                    new Handover(
                            part.getUUID("to"),
                            part.getLong("move"),
                            Kept.load(part.getList("items", Tag.TAG_COMPOUND), ops),
                            part.getInt("xp"),
                            part.getBoolean("payment")));
        }
        return new GraveRecord(
                tag.getUUID("id"),
                tag.getUUID("owner"),
                tag.getString("owner_name"),
                tag.getLong("born"),
                ResourceKey.create(
                        Registries.DIMENSION, ResourceLocation.parse(tag.getString("level"))),
                new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z")),
                tag.contains("cause")
                        ? ComponentSerialization.CODEC
                                .parse(ops, tag.get("cause"))
                                .result()
                                .orElse(CommonComponents.EMPTY)
                        : CommonComponents.EMPTY,
                tag.getLong("died_at"),
                tag.getInt("whole"),
                State.valueOf(tag.getString("state").toUpperCase(Locale.ROOT)),
                Kept.load(tag.getList("items", Tag.TAG_COMPOUND), ops),
                tag.getInt("xp"),
                List.copyOf(handovers),
                tag.getDouble("worth"),
                tag.getBoolean("paid"),
                tag.getBoolean("untold"));
    }
}
