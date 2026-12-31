package io.github.virtuouz.slop.testbed;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;

/** A moving fitting stand for the film script, independent of server ticks. */
final class ClothStudy extends RemotePlayer {
    private static ClothStudy actor;
    double time;
    private int stride;

    private ClothStudy(ClientLevel level) {
        super(level, new GameProfile(new UUID(1015, 1015), ""));
    }

    static void draw(WorldRenderContext context) {
        int frame = Film.clothFrame();
        if (frame < 0) {
            actor = null;
            return;
        }
        var game = Minecraft.getInstance();
        if (actor == null) actor = new ClothStudy(game.level);
        actor.place(frame / 3.0);
        var p = actor.position().subtract(context.camera().getPosition());
        game.getEntityRenderDispatcher()
                .render(
                        actor,
                        p.x,
                        p.y,
                        p.z,
                        actor.getYRot(),
                        (float) (actor.time % 1),
                        context.matrixStack(),
                        context.consumers(),
                        game.getEntityRenderDispatcher().getPackedLightCoords(actor, 1));
    }

    private static double ease(double x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private void place(double t) {
        time = t;
        tickCount = (int) t;
        double spin = ease((t - 6) / 13);
        double rush = ease((t - 26) / 7);
        double leap = Math.sin(Math.PI * rush);
        setPos(-1.25 + 3.5 * rush, -60 + .42 * leap, .5 + 1.3 * rush);
        float yaw = (float) (-12 + 360 * spin - 58 * ease((t - 20) / 6) + 44 * ease((t - 35) / 9));
        setYRot(yaw);
        yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = yaw;
        setXRot((float) (17 * leap));
        setOldPosAndRot();
        while (stride <= tickCount) {
            walkAnimation.update(
                    stride >= 24 && stride <= 34 ? 1 : stride >= 5 && stride <= 18 ? .55f : 0,
                    .65f);
            stride++;
        }
    }
}
