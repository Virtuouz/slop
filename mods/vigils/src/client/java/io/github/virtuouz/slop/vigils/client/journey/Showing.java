package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.vigils.client.Noise;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage;
import io.github.virtuouz.slop.vigils.journey.JourneyMessage.Stage;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;

/** One journey as it is shown right now. */
public final class Showing {
    // How long the picture takes to follow a blow, in ticks.
    private static final double SLIDES = 6;
    private static final double TURNS = 10;

    final JourneyPicture picture;
    final ClientLevel level;
    private JourneyMessage last;
    private double since;
    private double shownBefore;
    private double hitAt = -1000;
    private double turnedAt = -1000;
    private float foughtBefore;
    private double stoppedAt;

    /** Which way their body is turned, in degrees. Kept for when they are gone. */
    float yaw;

    Showing(JourneyMessage first, ClientLevel level, float yaw) {
        picture = JourneyPictures.make(first.picture());
        this.level = level;
        last = first;
        since = ClientJourneys.now();
        shownBefore = first.done();
        this.yaw = yaw;
    }

    void hear(JourneyMessage message) {
        shownBefore = done();
        if (message.fighting() != last.fighting()) {
            foughtBefore = fight();
            turnedAt = ClientJourneys.now();
        }
        last = message;
        since = ClientJourneys.now();
        if (message.stage() == Stage.HIT) {
            hitAt = since;
        } else if (message.stage() == Stage.STOPPED) {
            stoppedAt = since;
        }
    }

    /** Holds the arrival back while the player still sees the game load. */
    void waitHere() {
        since = ClientJourneys.now();
    }

    public Stage stage() {
        return last.stage();
    }

    /** Whether the player stands there, with the journey still before them. */
    public boolean goes() {
        return last.stage() == Stage.GOES || last.stage() == Stage.HIT;
    }

    /** How far they are, from 0 to 1. Falls back once it is broken off. */
    public double done() {
        double age = age();
        if (last.stage() == Stage.STOPPED) {
            return shownBefore * (1 - Noise.step(0, 12, age));
        }
        double now = Math.min(1, last.done() + last.perTick() * age);
        return goes() && age < SLIDES
                ? shownBefore + (now - shownBefore) * Noise.step(0, SLIDES, age)
                : now;
    }

    /** Ticks since the last thing that happened. */
    public double age() {
        return Math.max(0, ClientJourneys.now() - since);
    }

    /** Ticks since the last blow. */
    public double sinceHit() {
        return ClientJourneys.now() - hitAt;
    }

    /** How many ticks are left at this pace. */
    public double left() {
        return last.perTick() <= 0 ? 1000 : (1 - done()) / last.perTick();
    }

    /** From 0 in peace to 1 in a fight, without a jump when one breaks out. */
    public float fight() {
        float by = Noise.step(0, TURNS, ClientJourneys.now() - turnedAt);
        return Noise.mix(foughtBefore, last.fighting() ? 1 : 0, by);
    }

    public boolean isFighting() {
        return last.fighting();
    }

    /** Whether all is done but the end, for which something is still missing. */
    public boolean waits() {
        return goes() && last.perTick() <= 0;
    }

    public Vec3 at() {
        return last.at();
    }

    public Vec3 focus() {
        return last.focus();
    }

    public float yaw() {
        return yaw;
    }

    // For the places in the game where it is drawn

    public boolean hides() {
        return picture.hides(this);
    }

    public boolean holds() {
        return picture.holds(this);
    }

    public float view() {
        return picture.view(this);
    }

    public float sinks(Vec3 at) {
        return picture.sinks(this, at);
    }

    public float lowers(float eyeHeight) {
        return picture.lowers(this, eyeHeight);
    }

    public void pose(PlayerModel<?> model) {
        picture.pose(this, model);
    }

    public boolean arms(
            AbstractClientPlayer player, PoseStack stack, MultiBufferSource buffers, int light) {
        return picture.arms(this, player, stack, buffers, light);
    }

    boolean isOver() {
        return switch (last.stage()) {
            case GOES, HIT -> false;
            case STOPPED -> ClientJourneys.now() - stoppedAt > 40;
            case DONE, LEFT, CAME -> age() > picture.lasts(this);
        };
    }
}
