package io.github.virtuouz.slop.events.client;

import io.github.virtuouz.slop.core.api.scene.step.SkyStep;
import io.github.virtuouz.slop.core.client.sky.SceneSkies;
import io.github.virtuouz.slop.core.client.sky.SceneSkies.Frame;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class EventSkies implements ClientModInitializer {
    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_events", path);
    }

    @Override
    public void onInitializeClient() {
        for (Moon moon : Moon.values()) SceneSkies.offer(id(moon.name), moon);
    }

    enum Moon implements SceneSkies.Look {
        WOUND("wound", 0xb03c48, 0x320d26, 0x93524b),
        RING("ring", 0x903252, 0x180f2d, 0x914960);

        final String name;
        final int horizon;
        final int high;
        final int light;

        Moon(String name, int horizon, int high, int light) {
            this.name = name;
            this.horizon = horizon;
            this.high = high;
            this.light = light;
        }

        @Override
        public Frame frame(SkyStep step, float age, float time, boolean soft) {
            float part = smooth(age / Math.min(600, step.duration() * .8F));
            float stage = Math.min(3, step.stage() - 1 + part);
            float day = Math.floorMod(Minecraft.getInstance().level.getDayTime(), 24000);
            // The game's clock can pass midnight a moment before the server says that it is over.
            boolean over = day < 100 && age > day;
            float dawn = !step.sunrise() ? 0 : over ? 1 : smooth((day - 22600) / 1400);
            float opacity =
                    (stage < 0 ? smooth(1 + stage) : 1) * (1 - smooth((dawn - .22F) / .78F));
            float beat = soft ? 0 : beat(time);
            float strength = (.79F + .07F * stage) * (this == RING ? .88F + .12F * beat : 1);
            return new Frame(
                    opacity,
                    blend(horizon, 0xffaf71, dawn),
                    blend(0, light, strength),
                    stage,
                    time,
                    dawn,
                    soft);
        }

        @Override
        public void draw(WorldRenderContext context, Frame frame) {
            new Firmament(context, frame).paint(this);
        }
    }

    static float smooth(float x) {
        return (float) Mth.smoothstep(Mth.clamp(x, 0, 1));
    }

    static float beat(float time) {
        float t = time * Mth.TWO_PI / 120;
        return smooth(.5F + .5F * Mth.sin(t));
    }

    static int blend(int from, int to, float share) {
        return Mth.lerpInt(share, from >> 16, to >> 16) << 16
                | Mth.lerpInt(share, from >> 8 & 255, to >> 8 & 255) << 8
                | Mth.lerpInt(share, from & 255, to & 255);
    }
}
