#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float PanX, PanY, Rush, Spin, PivotX, PivotY, Ring, Wave, Split, Frame;
out vec4 color;

float hash(float x) {
    return fract(sin(x * 83.24) * 8213.17);
}

void main() {
    vec2 uv = gl_FragCoord.xy / InSize;
    vec2 aspect = vec2(InSize.x / InSize.y, 1.0);
    vec2 pivot = vec2(PivotX, 1.0 - PivotY);
    vec2 p = (uv - pivot) * aspect;
    if (Split > 0.0) {
        float cell = floor((atan(p.y, p.x) + 3.2) * 6.0 + length(p) * 2.5);
        p += Split * (vec2(hash(cell), hash(cell + 57.0)) - 0.5) * 0.12;
    }
    p.x += Wave * 0.13 * sin(21.0 * p.y + Frame * 1.8);
    float floorMask = 1.0 - smoothstep(0.04, 0.32, p.y);
    vec2 q = p * vec2(1.0, 2.6);
    float r = length(q);
    // Let the tracked subject hold near the pivot during the orbit.
    float turn = Spin * floorMask * smoothstep(0.04,0.36,r) / (1.0 + r*r);
    vec2 smear = vec2(PanX, -PanY) * smoothstep(0.03,0.36,length(p)) + p * Rush;
    int samples = int(clamp(1.0 + (length(smear) + abs(turn)*r) * 210.0, 1.0, 32.0));
    vec3 sum = vec3(0.0);
    float jitter = hash(dot(gl_FragCoord.xy, vec2(0.13,0.73))) - 0.5;
    for (int i = 0; i < samples; i++) {
        float t = samples == 1 ? 0.0 : (float(i) + 0.5 + jitter) / float(samples) - 0.5;
        float angle = turn * (0.4 + t);
        vec2 v = mat2(cos(angle),sin(angle),-sin(angle),cos(angle)) * q;
        vec2 at = pivot + (v / vec2(1.0,2.6) - t*smear) / aspect;
        sum += texture(DiffuseSampler, clamp(at, 0.001, 0.999)).rgb;
    }
    vec3 scene = sum / float(samples);
    if (Ring > 0.0) {
        float theta = atan(q.y,q.x);
        float rim = r - 0.46 + 0.026*sin(theta*2.0 + Frame*0.54);
        float brush = 0.5 + 0.5*sin(174.0*rim+theta*3.0-Frame);
        float breaks = smoothstep(-0.7,0.0,sin(theta*3.0-Frame*1.2+rim*33.0));
        float weight = mix(1.0,breaks,0.65+0.34*sin(theta));
        float light = (0.38+brush)*exp(-abs(rim)*19.0) + 0.82*exp(-abs(rim+0.09)*145.0);
        scene += vec3(1.0,0.88,0.7)*Ring*weight*light;
    }
    color = vec4(scene, 1.0);
}
