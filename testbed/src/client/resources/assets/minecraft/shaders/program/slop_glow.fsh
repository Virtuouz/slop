#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
out vec4 color;

void main() {
    vec2 uv = gl_FragCoord.xy / InSize;
    vec3 sum = vec3(0.0);
    for (int i = -8; i <= 8; i++) {
        float t = float(i);
        vec3 c = texture(DiffuseSampler, uv + vec2(t*0.0024*InSize.y/InSize.x,0.0)).rgb;
        float peak = max(c.r,max(c.g,c.b));
        sum += c * smoothstep(0.58,0.97,peak) * exp(-0.04*t*t);
    }
    color = vec4(sum/8.7,1.0);
}
