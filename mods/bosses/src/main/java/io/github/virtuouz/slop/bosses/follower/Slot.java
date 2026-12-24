package io.github.virtuouz.slop.bosses.follower;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One of a boss's followers: what there is to know of it, in the world or not. The boss saves it;
 * the creature in the world only shows it.
 */
final class Slot {
    enum State {
        UP,
        DOWN,
        AWAY
    }

    final FollowerKind kind;
    // Which of its kind, from 0.
    final int number;
    State state = State.UP;
    // Down or away for so long, or what is left of rising.
    int since;
    int rising;
    // It last got up from its remains, and didn't come back from being away.
    boolean revived;
    float health;
    Vec3 at = Vec3.ZERO;
    float yaw;
    String look = "";
    String name = "";

    // Not saved.
    @Nullable Follower entity;
    int stuck;
    double nearest;
    long asked = Long.MIN_VALUE / 2;
    long lastTurn = Long.MIN_VALUE / 2;

    Slot(FollowerKind kind, int number) {
        this.kind = kind;
        this.number = number;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("kind", kind.name());
        tag.putInt("number", number);
        tag.putString("state", state.name());
        tag.putInt("since", since);
        tag.putInt("rising", rising);
        tag.putBoolean("revived", revived);
        tag.putFloat("health", health);
        tag.putDouble("x", at.x);
        tag.putDouble("y", at.y);
        tag.putDouble("z", at.z);
        tag.putFloat("yaw", yaw);
        tag.putString("look", look);
        tag.putString("name", name);
        return tag;
    }

    /** False if the state is one there is no such thing as; it is then up. */
    boolean load(CompoundTag tag) {
        String saved = tag.getString("state");
        State found =
                Arrays.stream(State.values())
                        .filter(value -> value.name().equals(saved))
                        .findFirst()
                        .orElse(null);
        state = found == null ? State.UP : found;
        revived = tag.getBoolean("revived");
        since = tag.getInt("since");
        rising = tag.getInt("rising");
        health = tag.getFloat("health");
        at = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        yaw = tag.getFloat("yaw");
        look = tag.getString("look");
        name = tag.getString("name");
        return found != null;
    }
}
