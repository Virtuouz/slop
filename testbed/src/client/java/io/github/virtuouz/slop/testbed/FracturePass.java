package io.github.virtuouz.slop.testbed;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL32C;

/** Samples only the current world colour, after outlines and before GUI depth clear. */
public final class FracturePass {
    private static int program;
    private static int array;
    private static int texture;
    private static int width;
    private static int height;

    private FracturePass() {}

    public static void draw(int frame) {
        var cue = FractureCue.at(frame);
        if (!cue.enabled()) {
            close();
            return;
        }
        var target = Minecraft.getInstance().getMainRenderTarget();
        if (program == 0) open();
        int previous = GL32C.glGetInteger(GL32C.GL_CURRENT_PROGRAM);
        int vao = GL32C.glGetInteger(GL32C.GL_VERTEX_ARRAY_BINDING);
        int unit = GL32C.glGetInteger(GL32C.GL_ACTIVE_TEXTURE);
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0);
        int bound = GL32C.glGetInteger(GL32C.GL_TEXTURE_BINDING_2D);
        boolean depth = GL32C.glIsEnabled(GL32C.GL_DEPTH_TEST);
        boolean blend = GL32C.glIsEnabled(GL32C.GL_BLEND);
        try {
            GL32C.glDisable(GL32C.GL_DEPTH_TEST);
            GL32C.glDisable(GL32C.GL_BLEND);
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, texture);
            if (width != target.width || height != target.height) {
                width = target.width;
                height = target.height;
                GL32C.glTexParameteri(
                        GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MIN_FILTER, GL32C.GL_LINEAR);
                GL32C.glTexParameteri(
                        GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAG_FILTER, GL32C.GL_LINEAR);
                GL32C.glTexParameteri(
                        GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_S, GL32C.GL_CLAMP_TO_EDGE);
                GL32C.glTexParameteri(
                        GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_WRAP_T, GL32C.GL_CLAMP_TO_EDGE);
                GL32C.glTexImage2D(
                        GL32C.GL_TEXTURE_2D,
                        0,
                        GL32C.GL_RGBA8,
                        width,
                        height,
                        0,
                        GL32C.GL_RGBA,
                        GL32C.GL_UNSIGNED_BYTE,
                        0L);
            }
            if (!cue.solid()) {
                GL32C.glCopyTexSubImage2D(GL32C.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
            }
            GL32C.glUseProgram(program);
            GL32C.glUniform4f(
                    GL32C.glGetUniformLocation(program, "Cue"),
                    frame - 2749,
                    cue.spread(),
                    cue.flare(),
                    cue.solid() ? 1 : 0);
            GL32C.glBindVertexArray(array);
            GL32C.glDrawArrays(GL32C.GL_TRIANGLES, 0, 3);
        } finally {
            GL32C.glBindVertexArray(vao);
            GL32C.glUseProgram(previous);
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, bound);
            GL32C.glActiveTexture(unit);
            if (depth) GL32C.glEnable(GL32C.GL_DEPTH_TEST);
            if (blend) GL32C.glEnable(GL32C.GL_BLEND);
        }
    }

    public static void close() {
        if (program == 0) return;
        GL32C.glDeleteTextures(texture);
        GL32C.glDeleteVertexArrays(array);
        GL32C.glDeleteProgram(program);
        program = width = height = 0;
    }

    private static void open() {
        program = GL32C.glCreateProgram();
        try {
            attach(GL32C.GL_VERTEX_SHADER, "vert");
            attach(GL32C.GL_FRAGMENT_SHADER, "frag");
            GL32C.glLinkProgram(program);
            if (GL32C.glGetProgrami(program, GL32C.GL_LINK_STATUS) == 0)
                throw new IllegalStateException(GL32C.glGetProgramInfoLog(program));
            array = GL32C.glGenVertexArrays();
            texture = GL32C.glGenTextures();
        } catch (RuntimeException failure) {
            close();
            throw failure;
        }
    }

    private static void attach(int type, String suffix) {
        String file = "/fracture/world." + suffix;
        try (var source = FracturePass.class.getResourceAsStream(file)) {
            if (source == null) throw new IllegalStateException(file);
            int shader = GL32C.glCreateShader(type);
            try {
                GL32C.glShaderSource(
                        shader, new String(source.readAllBytes(), StandardCharsets.UTF_8));
                GL32C.glCompileShader(shader);
                if (GL32C.glGetShaderi(shader, GL32C.GL_COMPILE_STATUS) == 0)
                    throw new IllegalStateException(GL32C.glGetShaderInfoLog(shader));
                GL32C.glAttachShader(program, shader);
            } finally {
                GL32C.glDeleteShader(shader);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
