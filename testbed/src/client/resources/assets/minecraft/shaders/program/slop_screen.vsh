#version 150

in vec3 Position;
uniform vec2 OutSize;

void main() {
    gl_Position = vec4(2.0 * Position.xy / OutSize - 1.0, 0.0, 1.0);
}
