package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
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
 * {@link Walk} moves. {@code beside <x> <y> <z>} looks from there at the middle between the player
 * and the nearest boss and goes along with it, and {@code watch <on|off>} keeps the player's own
 * eyes on that boss. {@code aim <speed>} turns the player's look to where an arrow of that speed
 * meets the mob of {@link Walk}, until {@code aim off}. {@code film <name> <ticks>} films into
 * {@code film/<name>} and leaves a {@link Trace} and a list of the sounds there.
 */
public final class Film {
    /** Where the camera is and what it looks at. */
    public record View(Vec3 eye, Vec3 at) {}

    private static final Logger LOGGER = LoggerFactory.getLogger("film");
    private static final int PER_TICK = 3;
    private static final ContactCues CONTACTS = new ContactCues();

    static void contacts(WorldRenderContext context) {
        if (name != null)
            CONTACTS.sample(
                    frame * 1.5 / PER_TICK, (cue, age) -> ContactPaint.draw(context, cue, age));
    }

    // The camera stays with the boss if the player is farther off than twice this.
    private static final double NEAR = 3;
    private static final int OWN_FOV = 70;
    private static final int VIEW_FOV = 60;
    private static final AtomicInteger UNSAVED = new AtomicInteger();

    @Nullable private static View view;
    private static boolean follow;
    private static float orthoHeight;
    static boolean clipTicks;

    private static boolean track;
    // Where the mob was last, for when it is gone.
    private static Vec3 tracked = Vec3.ZERO;
    // How fast the arrow is that the player aims, or 0.
    private static double arrow;
    @Nullable private static Vec3 aimed;
    private static Vec3 pace = Vec3.ZERO;
    // Between the player and the nearest boss, a tick ago and now.
    private static boolean beside;
    private static boolean watch;
    private static Vec3 middle = Vec3.ZERO;
    private static Vec3 middleBefore = Vec3.ZERO;
    @Nullable private static String name;
    private static int ticks;
    private static int frame;
    private static int frames;
    private static int late;
    private static int fractureStart;
    private static boolean arrival;
    static boolean cleanArrival;

    @Nullable private static PlayerSkin skin;

    private Film() {}

    static void cave(WorldRenderContext context) {
        if ("cave1451".equals(name) || "cave1500".equals(name) || "cave1605".equals(name)) {
            CaveActor.preview(context, Integer.parseInt(name.substring(4)) + frame / 2.0);
        }
    }

    static float terraceFrame() {
        return "terrace".equals(name) ? frame / 2F : -1;
    }

    static int clothFrame() {
        return "cloth_study".equals(name) ? frame : -1;
    }

    /** The stand can try both arm widths on the local player. */
    @Nullable
    public static PlayerSkin skin() {
        return skin;
    }

    static void tick() {
        ticks++;
        Minecraft game = Minecraft.getInstance();
        aim(game);
        if (name != null && game.player != null) {
            Trace.tick("client", ticks, game.player);
        }
        Boss boss = boss(game);
        if (boss == null) {
            return;
        }
        // Not quite as far as it moves, as a hand that follows would.
        Vec3 way = game.player.position().subtract(boss.position());
        Vec3 now =
                boss.position().add(way.scale(Math.min(0.5, NEAR / Math.max(NEAR, way.length()))));
        middleBefore = middle;
        middle = middle.distanceTo(now) > 20 ? now : middle.lerp(now, 0.15);
        if (watch) {
            Vec3 look = boss.position().add(0, 2.2, 0).subtract(game.player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90;
            float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
            float turn = Mth.wrapDegrees(yaw - game.player.getYRot());
            game.player.setYRot(game.player.getYRot() + turn * 0.4F);
            game.player.setXRot(Mth.lerp(0.4F, game.player.getXRot(), Mth.clamp(pitch, -40, 40)));
        }
    }

    @Nullable
    private static Boss boss(Minecraft game) {
        if (game.level == null || game.player == null) {
            return null;
        }
        Boss nearest = null;
        for (Entity entity : game.level.entitiesForRendering()) {
            if (entity instanceof Boss boss
                    && (nearest == null
                            || boss.distanceTo(game.player) < nearest.distanceTo(game.player))) {
                nearest = boss;
            }
        }
        return nearest;
    }

    private static void aim(Minecraft game) {
        Vec3 at = arrow == 0 ? null : Walk.at(game);
        if (at == null || game.player == null) {
            aimed = null;
            return;
        }
        // A steady hand: single steps are uneven.
        pace = aimed == null ? Vec3.ZERO : pace.lerp(at.subtract(aimed), 0.25);
        aimed = at;
        Vec3 eye = game.player.getEyePosition();
        double flight = at.distanceTo(eye) / arrow;
        // The server is ahead of what is seen here, and learns of the look and the shot later.
        Vec3 to =
                at.add(pace.scale(flight + 2))
                        .add(0, 1.1 + 0.025 * flight * flight, 0)
                        .subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        game.player.setYRot(game.player.getYRot() + Mth.wrapDegrees(yaw - game.player.getYRot()));
        game.player.setXRot(pitch);
    }

    public static float orthoHeight() {
        return orthoHeight;
    }

    /** Whether the step was one of this class's. */
    static boolean run(Minecraft game, String line) {
        if (line.startsWith("barrage ")) {
            BarrageTake.start(line);
            return true;
        }
        if (line.startsWith("carry ")) {
            Carry.select(line.substring(6));
            return true;
        }
        String[] parts = line.split(" ");
        if (line.startsWith("contact ")) {
            CONTACTS.read(parts);
        } else if (line.startsWith("stage ")) {
            Stage.start(game, line);
        } else if (line.startsWith("skin ")) {
            PlayerSkin.Model arms =
                    parts[1].equals("slim") ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
            var texture =
                    ResourceLocation.withDefaultNamespace(
                            "textures/entity/player/" + parts[1] + "/" + parts[2] + ".png");
            skin = new PlayerSkin(texture, null, null, null, arms, true);
        } else if (line.startsWith("fitprops ")) {
            SocketFitting.select(parts);
        } else if (line.startsWith("ortho ")) {
            orthoHeight = Float.parseFloat(parts[1]);
        } else if (line.startsWith("mouse ")) {
            game.player.turn(Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
        } else if (line.equals("view own")) {
            follow = false;
            track = false;
            beside = false;
            view = null;
            game.options.setCameraType(CameraType.FIRST_PERSON);
            game.options.fov().set(OWN_FOV);
        } else if (line.startsWith("view ")
                || line.startsWith("follow ")
                || line.startsWith("track ")) {
            follow = line.startsWith("follow ");
            track = line.startsWith("track ");
            beside = false;
            view = new View(point(parts, 1), point(parts, 4));
            // Any that is not the player's own: this one draws the player too.
            game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            game.options.fov().set(VIEW_FOV);
        } else if (line.startsWith("aim ")) {
            arrow = line.equals("aim off") ? 0 : Double.parseDouble(parts[1]);
        } else if (line.startsWith("beside ")) {
            follow = false;
            track = false;
            beside = true;
            view = new View(point(parts, 1), new Vec3(0, 1.6, 0));
            game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            game.options.fov().set(VIEW_FOV);
        } else if (line.startsWith("watch ")) {
            watch = parts[1].equals("on");
        } else if (line.startsWith("film ")) {
            name = parts[1];
            arrival = parts.length > 3 && parts[3].equals("arrival");
            cleanArrival = arrival && parts.length > 4 && parts[4].equals("clean");
            clipTicks = parts.length > 3 && parts[3].equals("clip");
            fractureStart =
                    parts.length == 5 && parts[3].equals("fracture")
                            ? Integer.parseInt(parts[4])
                            : -1;
            ticks = 0;
            frame = 0;
            late = 0;
            frames = Integer.parseInt(parts[2]) * PER_TICK;
            folder(name).mkdirs();
            // Such as those about new recipes.
            game.getToasts().clear();
            String camera =
                    view == null
                            ? "own"
                            : (follow
                                            ? "follow "
                                            : track ? "track " : beside ? "beside " : "fixed ")
                                    + view;
            Trace.start(
                    new File(folder(name), "trace.jsonl"),
                    name,
                    camera + " fov " + game.options.fov().get(),
                    PER_TICK);
        } else {
            return false;
        }
        return true;
    }

    /** Into {@code sounds.jsonl}: when, which file, how loud and high, and where from the ears. */
    public static void heard(SoundManager sounds, SoundInstance sound) {
        Minecraft game = Minecraft.getInstance();
        if (name == null || game.player == null || sound.resolve(sounds) == null) {
            return;
        }
        Vec3 from =
                sound.isRelative()
                        ? Vec3.ZERO
                        : new Vec3(sound.getX(), sound.getY(), sound.getZ())
                                .subtract(game.player.getEyePosition())
                                .yRot((float) Math.toRadians(game.player.getYRot()));
        String line =
                String.format(
                        Locale.ROOT,
                        "{\"t\":%d,\"file\":\"%s\",\"volume\":%.3f,\"pitch\":%.3f,"
                                + "\"at\":[%.2f,%.2f,%.2f]}%n",
                        ticks,
                        sound.getSound().getLocation(),
                        sound.getVolume(),
                        sound.getPitch(),
                        -from.x,
                        from.y,
                        from.z);
        try {
            Files.writeString(
                    folder(name).toPath().resolve("sounds.jsonl"),
                    line,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Vec3 point(String[] parts, int from) {
        return new Vec3(
                Double.parseDouble(parts[from]),
                Double.parseDouble(parts[from + 1]),
                Double.parseDouble(parts[from + 2]));
    }

    static File folder(String of) {
        return new File(System.getProperty("slop.shots.folder"), "film/" + of);
    }

    static int captureFrame() {
        return frame;
    }

    public static void beforeOverlays() {
        if (name != null && fractureStart >= 0) {
            FracturePass.draw(fractureStart + frame / 2);
        }
    }

    static double pavingTime() {
        return name == null ? 0 : frame / (double) PER_TICK;
    }

    static double arrivalFrame() {
        return arrival && name != null ? frame / 2.0 : -1;
    }

    static float elapsed(float partial) {
        return ticks + partial;
    }

    static boolean busy() {
        return Stage.busy() || name != null || UNSAVED.get() > 0;
    }

    @Nullable
    public static View view() {
        if (Stage.busy()) return Stage.camera();
        if (arrivalFrame() >= 0) return Arrival.view(arrivalFrame());
        View flight = Flight.view();
        if (flight != null) return flight;
        if (terraceFrame() >= 0) return Terrace.camera(terraceFrame());
        if (BarrageTake.active()) return BarrageTake.view(frame);
        Minecraft game = Minecraft.getInstance();
        if (follow && view != null && game.player != null) {
            Vec3 at = game.player.getPosition(game.getTimer().getGameTimeDeltaPartialTick(false));
            return new View(view.eye().add(at), view.at().add(at));
        }
        if (beside && view != null) {
            float part = game.getTimer().getGameTimeDeltaPartialTick(false);
            Vec3 at = middleBefore.lerp(middle, part);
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
        Stage.drawn(Minecraft.getInstance());
        Minecraft game = Minecraft.getInstance();
        if (name == null || game.player == null) {
            return;
        }
        double now = ticks + game.getTimer().getGameTimeDeltaPartialTick(false);
        int before = frame;
        // Sample every authored exposure, even on a slow renderer.
        if (arrival || terraceFrame() >= 0) now = Math.min(now, frame / (double) PER_TICK);
        // If the last one took too long, this picture stands in for those missed.
        for (int i = 0; frame < frames && now >= frame / (double) PER_TICK; i++) {
            late += i > 0 ? 1 : 0;
            save(game, new File(folder(name), String.format("%05d.png", frame++)), false);
        }
        Trace.frame(game, now, frame - before);
        if (frame >= frames) {
            if (fractureStart >= 0) FracturePass.close();
            LOGGER.info("filmed {}: {} pictures, {} of them doubled", name, frames, late);
            name = null;
            BarrageTake.stop();
            Trace.stop();
        }
    }

    static void save(Minecraft game, File file, boolean bars) {
        var image = Screenshot.takeScreenshot(game.getMainRenderTarget());
        UNSAVED.incrementAndGet();
        Util.ioPool()
                .execute(() -> {
                    try (image) {
                        if (bars) {
                            int height = image.getHeight() / 10;
                            image.fillRect(0, 0, image.getWidth(), height, 0xff000000);
                            image.fillRect(
                                    0,
                                    image.getHeight() - height,
                                    image.getWidth(),
                                    height,
                                    0xff000000);
                        }
                        image.writeToFile(file);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    } finally {
                        UNSAVED.decrementAndGet();
                    }
                });
    }
}
