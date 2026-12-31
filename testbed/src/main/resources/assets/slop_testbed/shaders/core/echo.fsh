#version 150
uniform sampler2D Sampler0;
uniform vec4 Fill;
uniform vec4 Rim;
out vec4 fragColor;

void main() {
    vec2 pixel = 1.0 / vec2(textureSize(Sampler0, 0));
    vec2 p = gl_FragCoord.xy * pixel;
    if (texture(Sampler0, p).a < 0.1) discard;
    vec2 d = pixel * Rim.w;
    float inside = min(min(texture(Sampler0, p + vec2(d.x, 0)).a,
                           texture(Sampler0, p - vec2(d.x, 0)).a),
                       min(texture(Sampler0, p + vec2(0, d.y)).a,
                           texture(Sampler0, p - vec2(0, d.y)).a));
    fragColor = vec4(mix(Rim.rgb, Fill.rgb, step(0.1, inside)), Fill.a);
}
