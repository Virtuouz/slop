package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.trace.Course;
import io.github.virtuouz.slop.magic.impl.trace.Pen;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Moves the mouse for {@link BossShots} as a hand that traces a sigil of Slop Magic: {@code trace
 * <spell> <ticks> <shake> <seed>}. The shake is how far the hand sways off the line, where 1 is
 * half the sigil's width. As a real one, it doesn't stop dead at the end. The use key has to be
 * pressed beside it, with {@code press key.use <ticks>}.
 */
final class Hand {
    private static final Logger LOGGER = LoggerFactory.getLogger("hand");
    private static final int MOVES_PER_FRAME = 3;
    private static final int OVERSHOOT_TICKS = 5;

    @Nullable private static Hand moving;

    private static int ticks;

    private final Course line;
    private final int length;
    private final double shake;
    private final double[] waves = new double[24];
    private final double perCount;
    private final int start = ticks;
    private long countX;
    private long countY;
    private double last;

    private Hand(Course line, int length, double shake, long seed) {
        this.line = line;
        this.length = length;
        this.shake = shake;
        Random random = new Random(seed);
        for (int i = 0; i < waves.length; i += 3) {
            waves[i] = random.nextGaussian();
            waves[i + 1] = random.nextDouble() * Math.PI * 2;
            waves[i + 2] = 0.7 + random.nextDouble() * 1.5;
        }
        perCount = Pen.perCount(Minecraft.getInstance().options.sensitivity().get(), 1);
    }

    /** Whether the step was one of this class's. */
    static boolean run(Minecraft game, String step) {
        if (!step.startsWith("trace ")) {
            return false;
        }
        String[] parts = step.split(" ");
        MagicData.spell(game.level.registryAccess(), ResourceLocation.parse(parts[1]))
                .ifPresentOrElse(
                        spell -> {
                            moving =
                                    new Hand(
                                            spell.sigil().course(0.01),
                                            Integer.parseInt(parts[2]),
                                            Double.parseDouble(parts[3]),
                                            Long.parseLong(parts[4]));
                            // The game takes the first one only as where the mouse is.
                            move(game, 0, 0);
                        },
                        () -> LOGGER.warn("error: there is no spell {}", parts[1]));
        return true;
    }

    static void tick() {
        ticks++;
    }

    /** Before each frame's hud is drawn. */
    static void frame(Minecraft game) {
        if (moving != null) {
            double now = ticks + game.getTimer().getGameTimeDeltaPartialTick(false);
            if (!moving.to(game, now - moving.start)) {
                moving = null;
            }
        }
    }

    private boolean to(Minecraft game, double now) {
        double end = length + OVERSHOOT_TICKS;
        double until = Math.min(now, end);
        for (int i = 1; i <= MOVES_PER_FRAME; i++) {
            double time = last + (until - last) * i / MOVES_PER_FRAME;
            long x = Math.round((x(time) - line.x(0)) / perCount);
            long y = Math.round((y(time) - line.y(0)) / perCount);
            move(game, x - countX, y - countY);
            countX = x;
            countY = y;
        }
        last = until;
        return now < end;
    }

    // Sets off slowly, and comes to rest a little past the end.
    private double along(double time) {
        double share = time / length;
        if (share > 1) {
            double past = Math.min(1, (time - length) / OVERSHOOT_TICKS);
            return 1 + (past - past * past / 2) * OVERSHOOT_TICKS / length;
        }
        return share < 0.1 ? share * share * 5 : (share - 0.05) / 0.95;
    }

    private double at(double time, boolean across) {
        double along = along(time);
        int lastPlace = line.size() - 1;
        double place = Math.min(along, 1) * lastPlace;
        int from = Math.min((int) place, lastPlace - 1);
        double a = across ? line.x(from) : line.y(from);
        double b = across ? line.x(from + 1) : line.y(from + 1);
        double straight =
                a + (b - a) * (place - from) + (b - a) * Math.max(0, along - 1) * lastPlace;
        double way = along * line.length();
        double sway = 0;
        int first = across ? 0 : waves.length / 2;
        for (int i = first; i < first + waves.length / 2; i += 3) {
            sway += waves[i] * Math.sin(way * waves[i + 2] * Math.PI * 2 + waves[i + 1]);
        }
        return straight + sway * shake / Math.sqrt(2) * Math.min(1, way / 0.3);
    }

    private double x(double time) {
        return at(time, true);
    }

    private double y(double time) {
        return at(time, false);
    }

    /** As if the mouse had been moved by so many counts. */
    private static void move(Minecraft game, long right, long down) {
        long window = game.getWindow().getWindow();
        GLFWCursorPosCallback moved = GLFW.glfwSetCursorPosCallback(window, null);
        GLFW.glfwSetCursorPosCallback(window, moved);
        moved.invoke(window, game.mouseHandler.xpos() + right, game.mouseHandler.ypos() + down);
    }
}
