package io.github.virtuouz.slop.bosses.attack;

import com.mojang.serialization.Codec;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import org.jetbrains.annotations.Nullable;

/**
 * Parts of a boss that players have to bring down during an attack, such as raised hands. Each
 * counts its own hits, however strong they are. What a hit does is for the attack: {@link #shotAt}
 * and {@link #struckAt} say which part it counts for, and then {@link #hit} adds it.
 */
public final class Targets {
    /** Not a part that counts now. */
    public static final int NONE = -1;

    /** Whose hits count. */
    public enum From implements StringRepresentable {
        /** Whatever is shot or thrown. */
        RANGED("ranged"),
        /** That, and blows from nearby. */
        ALL("all");

        public static final Codec<From> CODEC = StringRepresentable.fromEnum(From::values);

        private final String name;

        From(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private record Shot(UUID owner, long fired, int target) {}

    private final List<String> parts;
    private final int needed;
    private final From from;
    private final int[] hits;
    private final Set<Shot> shots = new HashSet<>();

    /**
     * @param parts the names of the boss's hitboxes
     * @param needed how many hits bring one down
     */
    public Targets(List<String> parts, int needed, From from) {
        this.parts = List.copyOf(parts);
        this.needed = needed;
        this.from = from;
        hits = new int[parts.size()];
    }

    public int needed() {
        return needed;
    }

    public int hits(int target) {
        return hits[target];
    }

    public boolean isDown(int target) {
        return hits[target] >= needed;
    }

    public boolean allDown() {
        for (int i = 0; i < hits.length; i++) {
            if (!isDown(i)) {
                return false;
            }
        }
        return true;
    }

    /** One more hit for a target that is still up. */
    public void hit(int target) {
        hits[target]++;
    }

    /** Which target a projectile counts for. The arrows of one shot count once for each. */
    public int shotAt(String part, Projectile projectile) {
        int target = up(part);
        if (target == NONE
                || !(projectile.getOwner() instanceof ServerPlayer player)
                || player.isSpectator()
                || projectile instanceof FishingHook) {
            return NONE;
        }
        // Several arrows of one shot left their bow in the same tick.
        long fired = projectile.level().getGameTime() - projectile.tickCount;
        return shots.add(new Shot(player.getUUID(), fired, target)) ? target : NONE;
    }

    /** Which target a blow counts for that hurt the boss. */
    public int struckAt(@Nullable String part, DamageSource source) {
        boolean blow =
                source.getEntity() instanceof ServerPlayer
                        && source.getDirectEntity() == source.getEntity();
        return from == From.ALL && blow && part != null ? up(part) : NONE;
    }

    private int up(String part) {
        int target = parts.indexOf(part);
        return target < 0 || isDown(target) ? NONE : target;
    }

    public void save(CompoundTag tag) {
        for (int i = 0; i < hits.length; i++) {
            tag.putInt("hits_" + parts.get(i), hits[i]);
        }
    }

    public void load(CompoundTag tag) {
        for (int i = 0; i < hits.length; i++) {
            hits[i] = Math.min(needed, tag.getInt("hits_" + parts.get(i)));
        }
    }
}
