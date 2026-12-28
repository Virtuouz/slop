package io.github.virtuouz.slop.testbed;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Films the real game for {@link BossShots}, three pictures a tick, which makes 60 for each second
 * of the game. With {@code /tick rate} the game is slowed until the computer can draw that many.
 *
 * <p>{@code view own} looks through the player's eyes and {@code view <x> <y> <z> <x> <y> <z>} from
 * the first place to the second. {@code follow <x> <y> <z> <x> <y> <z>} does so too, but counts
 * from the player's feet and goes along with them, and {@code track} from the feet of the mob that
 * {@link Walk} moves. {@code aim <speed>} turns the player's look to where an arrow of that speed
 * meets that mob, until {@code aim off}. {@code film <name> <ticks>} films into {@code film/<name>}
 * and leaves a {@link Trace} there.
 */
public final class Film {
    /** Where the camera is and what it looks at. */
    public record View(Vec3 eye, Vec3 at) {}

    private static final Logger LOGGER = LoggerFactory.getLogger("film");
    private static final int PER_TICK = 3;
    private static final int OWN_FOV = 70;
    private static final int VIEW_FOV = 60;
    private static final AtomicInteger UNSAVED = new AtomicInteger();

    @Nullable private static View view;
    private static boolean follow;
    private static boolean track;
    // Where the mob was last, for when it is gone.
    private static Vec3 tracked = Vec3.ZERO;
    // How fast the arrow is that the player aims, or 0.
    private static double arrow;
    @Nullable private static Vec3 aimed;
    private static Vec3 way = Vec3.ZERO;
    @Nullable private static String name;
    private static int ticks;
    private static int frame;
    private static int frames;
    private static int late;

    private Film() {}

    static void tick() {
        ticks++;
        aim(Minecraft.getInstance());
    }

    private static void aim(Minecraft game) {
        Vec3 at = arrow == 0 ? null : Walk.at(game);
        if (at == null || game.player == null) {
            aimed = null;
            return;
        }
        // A steady hand: single steps are uneven.
        way = aimed == null ? Vec3.ZERO : way.lerp(at.subtract(aimed), 0.25);
        aimed = at;
        Vec3 eye = game.player.getEyePosition();
        double flight = at.distanceTo(eye) / arrow;
        // The server is ahead of what is seen here, and learns of the look and the shot later.
        Vec3 to =
                at.add(way.scale(flight + 2))
                        .add(0, 1.1 + 0.025 * flight * flight, 0)
                        .subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        game.player.setYRot(game.player.getYRot() + Mth.wrapDegrees(yaw - game.player.getYRot()));
        game.player.setXRot(pitch);
    }

    /** Whether the step was one of this class's. */
    static boolean run(Minecraft game, String line) {
        String[] parts = line.split(" ");
        if (line.equals("view own")) {
            follow = false;
            track = false;
            view = null;
            game.options.setCameraType(CameraType.FIRST_PERSON);
            game.options.fov().set(OWN_FOV);
        } else if (line.startsWith("view ")
                || line.startsWith("follow ")
                || line.startsWith("track ")) {
            follow = line.startsWith("follow ");
            track = line.startsWith("track ");
            view = new View(point(parts, 1), point(parts, 4));
            // Any that is not the player's own: this one draws the player too.
            game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            game.options.fov().set(VIEW_FOV);
        } else if (line.startsWith("aim ")) {
            arrow = line.equals("aim off") ? 0 : Double.parseDouble(parts[1]);
        } else if (line.startsWith("film ")) {
            name = parts[1];
            ticks = 0;
            frame = 0;
            late = 0;
            frames = Integer.parseInt(parts[2]) * PER_TICK;
            folder(name).mkdirs();
            // Such as those about new recipes.
            game.getToasts().clear();
            Trace.start(new File(folder(name), "trace.jsonl"));
        } else {
            return false;
        }
        return true;
    }

    private static Vec3 point(String[] parts, int from) {
        return new Vec3(
                Double.parseDouble(parts[from]),
                Double.parseDouble(parts[from + 1]),
                Double.parseDouble(parts[from + 2]));
    }

    private static File folder(String of) {
        return new File(System.getProperty("slop.shots.folder"), "film/" + of);
    }

    static boolean busy() {
        return name != null || UNSAVED.get() > 0;
    }

    @Nullable
    public static View view() {
        Minecraft game = Minecraft.getInstance();
        if (follow && view != null && game.player != null) {
            Vec3 at = game.player.getPosition(game.getTimer().getGameTimeDeltaPartialTick(false));
            return new View(view.eye().add(at), view.at().add(at));
        }
        if (track && view != null) {
            Vec3 at = Walk.at(game);
            tracked = at == null ? tracked : at;
            return new View(view.eye().add(tracked), view.at().add(tracked));
        }
        return view;
    }

    /** A frame of the game has been drawn. */
    public static void drawn() {
        Minecraft game = Minecraft.getInstance();
        if (name == null || game.player == null) {
            return;
        }
        double now = ticks + game.getTimer().getGameTimeDeltaPartialTick(false);
        Trace.frame(game, now);
        // If the last one took too long, this picture stands in for those missed.
        for (int i = 0; frame < frames && now >= frame / (double) PER_TICK; i++) {
            late += i > 0 ? 1 : 0;
            save(game, new File(folder(name), String.format("%05d.png", frame++)));
        }
        if (frame >= frames) {
            LOGGER.info("filmed {}: {} pictures, {} of them doubled", name, frames, late);
            name = null;
            Trace.stop();
        }
    }

    private static void save(Minecraft game, File file) {
        var image = Screenshot.takeScreenshot(game.getMainRenderTarget());
        UNSAVED.incrementAndGet();
        Util.ioPool()
                .execute(() -> {
                    try (image) {
                        image.writeToFile(file);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    } finally {
                        UNSAVED.decrementAndGet();
                    }
                });
    }
}
