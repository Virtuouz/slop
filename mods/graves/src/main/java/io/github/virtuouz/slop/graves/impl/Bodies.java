package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.graves.SlopGraves;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What stands in the world for a grave: a place to click and a line of text, both the game's own
 * kinds, so that players without the mod have them too. They hold nothing and are never saved.
 * Whatever removes them, they are back within a second.
 */
final class Bodies {
    // Only for players without the mod, whose crosshair it catches: low, so that a blow at somebody
    // behind it goes over it. For the others see Aim.
    private static final float WIDTH = 0.5F;
    private static final float HEIGHT = 0.6F;
    // Over the flame.
    private static final double TEXT = 2.3;

    private record Body(Entity place, Entity text) {
        boolean stands(ServerLevel level, Vec3 pos) {
            return isAt(place, level, pos) && isAt(text, level, pos.add(0, TEXT, 0));
        }

        private static boolean isAt(Entity entity, ServerLevel level, Vec3 pos) {
            return !entity.isRemoved() && entity.level() == level && entity.position().equals(pos);
        }

        void remove() {
            place.discard();
            text.discard();
        }
    }

    private final Map<UUID, Body> all = new HashMap<>();

    /** Whether it stands there, now if it didn't before. */
    boolean show(ServerLevel level, GraveRecord grave, int left, boolean running) {
        Vec3 pos = grave.pos();
        Body body = all.get(grave.id());
        if (body != null && body.stands(level, pos)) {
            tell(grave, left, running);
            return true;
        }
        remove(grave.id());
        BlockPos at = BlockPos.containing(pos);
        if (!Places.isLoaded(level, at) || !level.areEntitiesLoaded(ChunkPos.asLong(at))) {
            return false;
        }
        body = new Body(new Place(level, grave), new Text(level, grave.cause()));
        body.place.setPos(pos);
        body.text.setPos(pos.add(0, TEXT, 0));
        all.put(grave.id(), body);
        tell(grave, left, running);
        level.addFreshEntity(body.place);
        level.addFreshEntity(body.text);
        return true;
    }

    /** Once a second: what the games of those who see it need for its look. */
    void tell(GraveRecord grave, int left, boolean running) {
        Body body = all.get(grave.id());
        if (body != null && body.place instanceof Place place) {
            place.time(left, grave.whole(), running);
        }
    }

    boolean isShown(UUID grave) {
        Body body = all.get(grave);
        return body != null && !body.place.isRemoved();
    }

    void remove(UUID grave) {
        Body body = all.remove(grave);
        if (body != null) {
            body.remove();
        }
    }

    void clear() {
        all.values().forEach(Body::remove);
        all.clear();
    }

    /** What is used and clicked. */
    static final class Place extends Interaction {
        // A slow server falls behind what a player's game counts, so it is told again now and then.
        private static final int AGAIN = 600;

        private final UUID grave;
        private final UUID owner;
        private final Set<ServerPlayer> watching = new HashSet<>();
        private int left;
        private int whole;
        private boolean running;
        private boolean open;
        private int told;

        Place(Level level, GraveRecord grave) {
            super(EntityType.INTERACTION, level);
            this.grave = grave.id();
            owner = grave.owner();
            CompoundTag tag = new CompoundTag();
            tag.putFloat("width", WIDTH);
            tag.putFloat("height", HEIGHT);
            tag.putBoolean("response", true);
            readAdditionalSaveData(tag);
        }

        UUID grave() {
            return grave;
        }

        void time(int left, int whole, boolean running) {
            boolean tell = running != this.running || whole != this.whole;
            boolean open = SlopGraves.CONFIG.get().openToAll();
            tell |= told - left >= AGAIN || open != this.open;
            this.open = open;
            this.left = left;
            this.whole = whole;
            this.running = running;
            if (tell) {
                told = left;
                watching.forEach(this::tell);
            }
        }

        private void tell(ServerPlayer player) {
            boolean opens = Taking.mayOpen(player.getUUID(), owner);
            Messages.send(
                    player,
                    new Messages.Standing(getId(), grave, left, whole, running, opens));
        }

        @Override
        public void startSeenByPlayer(ServerPlayer player) {
            super.startSeenByPlayer(player);
            watching.add(player);
            tell(player);
        }

        @Override
        public void stopSeenByPlayer(ServerPlayer player) {
            super.stopSeenByPlayer(player);
            watching.remove(player);
        }

        /** Slop Combat's swings and whatever else looks for a target don't find it. */
        @Override
        public boolean isPickable() {
            return false;
        }

        @Override
        public InteractionResult interact(Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer server) {
                Taking.use(server, grave);
            }
            return InteractionResult.CONSUME;
        }

        @Override
        public boolean skipAttackInteraction(Entity attacker) {
            return true;
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }
    }

    private static final class Text extends Display.TextDisplay {
        Text(Level level, Component text) {
            super(EntityType.TEXT_DISPLAY, level);
            CompoundTag tag = new CompoundTag();
            tag.putString("text", Component.Serializer.toJson(text, level.registryAccess()));
            tag.putString("billboard", "center");
            // The game logs an error without it.
            tag.putString("alignment", "center");
            // Readable at night too.
            CompoundTag bright = new CompoundTag();
            bright.putInt("sky", 15);
            bright.putInt("block", 15);
            tag.put("brightness", bright);
            tag.putFloat("view_range", 0.25F);
            tag.putInt("background", 0);
            readAdditionalSaveData(tag);
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }
    }
}
