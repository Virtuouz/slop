package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.GraveEvents;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import io.github.virtuouz.slop.graves.mixin.EntityManagerAccessor;
import io.github.virtuouz.slop.graves.mixin.ServerLevelAccessor;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The end of a grave's time. */
final class Popping {
    /** Somebody this close is near, in blocks. */
    static final double NEAR = 48;

    /** When the picture of the falling flame lets go of the items, in ticks. */
    static final int FALLS = 8;

    /** On each item that came out of a grave. */
    record Mark(UUID grave, UUID owner, List<UUID> origins) {
        static final Codec<Mark> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        UUIDUtil.CODEC.fieldOf("grave").forGetter(Mark::grave),
                                        UUIDUtil.CODEC.fieldOf("owner").forGetter(Mark::owner),
                                        UUIDUtil.CODEC
                                                .listOf()
                                                .optionalFieldOf("origins", List.of())
                                                .forGetter(Mark::origins))
                                .apply(i, Mark::new));
    }

    static final AttachmentType<Mark> MARK =
            AttachmentRegistry.createPersistent(SlopGraves.id("from"), Mark.CODEC);

    private Popping() {}

    static void register() {}

    /**
     * Its time is up, whether its area is loaded or not. It is saved if what is in it now is worth
     * enough, or another mod says so, else it pops once somebody is near.
     */
    static void timeUp(GraveStore store, GraveRecord grave) {
        Grave view = store.view(grave);
        double worth =
                Judges.worth(
                        grave.kept().stream().filter(Kept::known).map(Kept::stack).toList(),
                        store.server().registryAccess());
        boolean save = worth >= SlopGraves.CONFIG.get().saveMark();
        try {
            save = save || GraveEvents.TIME_UP.invoker().save(store.server(), view);
        } catch (RuntimeException e) {
            SlopGraves.LOGGER.error("A mod failed to decide about the grave {}", grave.id(), e);
        }
        if (!store.put(save ? grave.saved(worth) : grave.with(State.DUE)) || !save) {
            return;
        }
        Step.SAVE_WRITTEN.reached();
        ServerLevel level = store.server().getLevel(grave.level());
        if (level != null) {
            Messages.ended(level, grave, grave.pos(), true);
        }
        store.bodies().remove(grave.id());
        ServerPlayer owner = store.server().getPlayerList().getPlayer(grave.owner());
        if (owner != null) {
            tellSaved(store, owner);
            Visits.expect(owner);
        }
        Words.guarded(() ->
                GraveEvents.ENDED.invoker().ended(store.server(), view, GraveEvents.Ending.SAVED));
    }

    /** Tells a player of the graves that were saved and they haven't heard of. */
    static void tellSaved(GraveStore store, ServerPlayer owner) {
        for (GraveRecord grave : store.all()) {
            if (grave.untold() && grave.owner().equals(owner.getUUID())) {
                owner.sendSystemMessage(
                        Words.text(
                                        "message.slop_graves.saved",
                                        "Your grave in %s at %s %s %s has been saved. What it holds"
                                                + " is kept until you buy it back.",
                                        CompassItem.dimension(grave.level()),
                                        (int) Math.floor(grave.pos().x),
                                        (int) Math.floor(grave.pos().y),
                                        (int) Math.floor(grave.pos().z))
                                .withStyle(ChatFormatting.GOLD));
                // Told twice rather than not at all, if a crash comes in between.
                store.put(grave.told());
            }
        }
    }

    /** Looks once a second at a grave whose time is up. */
    static void look(GraveStore store, ServerLevel level, GraveRecord grave) {
        BlockPos at = BlockPos.containing(grave.pos());
        // Only then everything saved there is in the world.
        if (!level.isPositionEntityTicking(at) || !level.areEntitiesLoaded(ChunkPos.asLong(at))) {
            return;
        }
        if (store.isDoubtful(grave)) {
            // None of its items came back with the area, so they never were in the world.
            if (store.put(grave.with(State.DUE))) {
                store.cleared(grave);
            }
            return;
        }
        boolean near =
                level.players().stream()
                        .anyMatch(player ->
                                player.isAlive()
                                        && !player.isSpectator()
                                        && player.position().closerThan(grave.pos(), NEAR));
        // With saving switched off, the items could not be saved with the world.
        if (near && !level.noSave) {
            begin(store, level, grave);
        }
    }

    /** The flame goes gray. The grave still has everything, but can't be used any more. */
    private static void begin(GraveStore store, ServerLevel level, GraveRecord grave) {
        store.falling().put(grave.id(), level.getServer().getTickCount() + FALLS);
        // Before its entity goes, so that a player's game can go over from one to the other.
        Messages.ended(level, grave, grave.pos(), false);
        store.bodies().remove(grave.id());
        Look.pop(level, grave.pos());
    }

    /** Whether its flame falls. Its items follow when it is time. */
    static boolean falls(GraveStore store, ServerLevel level, GraveRecord grave, int tick) {
        Integer at = store.falling().get(grave.id());
        if (at == null) {
            return false;
        }
        if (tick >= at) {
            store.falling().remove(grave.id());
            BlockPos pos = BlockPos.containing(grave.pos());
            // Else it stands there again as soon as somebody comes back.
            if (level.isPositionEntityTicking(pos)
                    && level.areEntitiesLoaded(ChunkPos.asLong(pos))
                    && !level.noSave) {
                pop(store, level, grave);
            }
        }
        return true;
    }

    /**
     * All within one tick, so that nobody can pick anything up before the area is on disk. If the
     * game crashes in between, the marks on the items tell whether they got there.
     */
    static void pop(GraveStore store, ServerLevel level, GraveRecord grave) {
        Vec3 place = Places.firm(level, grave.pos());
        BlockPos at = BlockPos.containing(place);
        Vec3 pos =
                level.isPositionEntityTicking(at) && level.areEntitiesLoaded(ChunkPos.asLong(at))
                        ? place
                        : grave.pos();
        Grave view = store.view(grave);
        if (!store.put(grave.at(pos).with(State.POPPING))) {
            return;
        }
        Step.POP_WRITTEN.reached();
        // Out of the middle of the flame, if there is room.
        Vec3 high = pos.add(0, 1.2, 0);
        Vec3 from = level.noCollision(AABB.ofSize(high, 0.5, 0.5, 0.5)) ? high : pos.add(0, 0.3, 0);
        for (Kept one : grave.kept()) {
            if (!one.known()) {
                continue;
            }
            ItemEntity item = new ItemEntity(level, from.x, from.y, from.z, one.stack().copy());
            item.setDefaultPickUpDelay();
            item.setAttached(MARK, new Mark(grave.id(), grave.owner(), List.of()));
            level.addFreshEntity(item);
        }
        if (grave.xp() > 0) {
            ExperienceOrb.award(level, pos, grave.xp());
        }
        Step.POP_IN_WORLD.reached();
        EntityManagerAccessor entities =
                (EntityManagerAccessor) ((ServerLevelAccessor) level).slopGraves$entities();
        entities.slopGraves$store(ChunkPos.asLong(BlockPos.containing(pos)), entity -> {});
        entities.slopGraves$storage().flush(false);
        Step.POP_WORLD_SAVED.reached();
        popped(store, grave, view);
    }

    private static void popped(GraveStore store, GraveRecord grave, Grave view) {
        store.clocks().popped(grave.owner(), grave.id());
        List<Kept> unread = grave.kept().stream().filter(one -> !one.known()).toList();
        GraveRecord now = store.find(grave.id());
        store.put((now == null ? grave : now).with(State.DUE, unread, 0, grave.handovers()));
        store.cleared(grave);
        store.bodies().remove(grave.id());
        Step.POP_DONE.reached();
        ServerPlayer owner = store.server().getPlayerList().getPlayer(grave.owner());
        if (owner != null) {
            owner.sendSystemMessage(
                    Words.text(
                                    "message.slop_graves.popped",
                                    "Your grave at %s %s %s has given up what it held.",
                                    (int) Math.floor(grave.pos().x),
                                    (int) Math.floor(grave.pos().y),
                                    (int) Math.floor(grave.pos().z))
                            .withStyle(ChatFormatting.GRAY));
        }
        Words.guarded(() ->
                GraveEvents.ENDED.invoker().ended(store.server(), view, GraveEvents.Ending.POPPED));
    }

    /** An item came into the world, perhaps from disk. */
    static void loaded(Entity entity, ServerLevel level) {
        Mark mark = entity instanceof ItemEntity ? entity.getAttached(MARK) : null;
        if (mark == null) {
            return;
        }
        GraveStore store = GraveStore.of(level.getServer());
        var origins = LostItems.origins((ItemEntity) entity, mark);
        for (var id : java.util.Set.copyOf(origins)) store.clocks().returned(mark.owner, id);
        if (LostItems.loaded((ItemEntity) entity, level, mark.grave, origins))
            entity.removeAttached(MARK);
        GraveRecord grave = store.find(mark.grave);
        if (grave != null && store.isDoubtful(grave)) {
            popped(store, grave, store.view(grave));
        }
    }

    /** An item left the world. Whoever picks it up leaves an empty one behind. */
    static void gone(Entity entity, ServerLevel level) {
        Mark mark = entity instanceof ItemEntity ? entity.getAttached(MARK) : null;
        if (mark != null
                && entity.getRemovalReason() != null
                && entity.getRemovalReason().shouldDestroy()
                && !((ItemEntity) entity).getItem().isEmpty()) {
            GraveStore.of(level.getServer())
                    .clocks()
                    .addLost(
                            mark.owner,
                            mark.grave,
                            LostItems.source((ItemEntity) entity),
                            LostItems.origins((ItemEntity) entity, mark),
                            ((ItemEntity) entity).getItem());
        }
    }
}
