#version 150

uniform sampler2D DiffuseSampler, Scene;
uniform vec2 InSize;
uniform float Grade, Glow, Shade, Top, Bottom, Ice, Threads, Flash, Ink, Frame;
out vec4 color;

float hash(float x) {
    return fract(7912.3 * sin(x * 32.9));
}

// Stagger the cuts so the intersections drift as the world holds.
float needles(vec2 p) {
    float sum = 0.0;
    for (int i = 0; i < 22; i++) {
        float t = Frame * 0.085 + float(i) / 22.0;
        float key = floor(t) + float(i)*53.0;
        float angle = 3.14 * hash(key);
        vec2 axis = vec2(cos(angle),sin(angle));
        float d = abs(dot(p,axis) + 0.48*(hash(key+1.0)-0.5));
        float end = dot(p,vec2(-axis.y,axis.x)) - fract(t) + 0.5;
        float width = 0.0009 + 0.0023*hash(key+2.0);
        float fade = sin(3.14*fract(t)) * (1.0-smoothstep(0.15,0.78,abs(end)));
        sum += (exp(-d/width) + 0.19*exp(-d*90.0))*fade;
    }
    return sum;
}

void main() {
    vec2 uv = gl_FragCoord.xy / InSize;
    vec3 c = texture(Scene,uv).rgb;
    vec3 halo = vec3(0.0);
    for (int i = -8; i <= 8; i++) {
        float t = float(i);
        halo += texture(DiffuseSampler,uv+vec2(0.0,t*0.0024)).rgb * exp(-0.04*t*t);
    }
    halo *= Glow / 8.7;
    float l = dot(c,vec3(0.27,0.59,0.14));
    vec3 violet = mix(c,l*vec3(1.22,0.88,1.56),0.81);
    violet += vec3(0.045,0.012,0.094) * (1.0-l);
    c = mix(c, mix(violet,c,max(smoothstep(0.63,0.98,l),smoothstep(0.23,0.6,c.b-c.r))),Grade);
    if (Ice > 0.0) {
        vec2 h = 1.4/InSize;
        vec3 dx = texture(Scene,uv+h.xy*vec2(1,0)).rgb - texture(Scene,uv-h.xy*vec2(1,0)).rgb;
        vec3 dy = texture(Scene,uv+h.xy*vec2(0,1)).rgb - texture(Scene,uv-h.xy*vec2(0,1)).rgb;
        float edge = smoothstep(0.12,0.95,length(dx)+length(dy));
        float mist = 0.32*smoothstep(0.51,1.0,uv.y) + 0.14*exp(-abs(uv.y-0.37)*14.0);
        vec3 cold = vec3(0.49,0.71,1.0) * (0.92*l+0.38*edge+0.042+mist);
        c = mix(c,cold,Ice);
        halo = mix(halo,halo.b * vec3(0.42,0.72,1.0),Ice);
    }
    if (Threads > 0.0) {
        c += vec3(0.58,0.86,1.0) * Threads * needles((uv-0.5)*vec2(InSize.x/InSize.y,1.0));
    }
    if (Ink != 0.0) {
        float paper = smoothstep(0.21,0.24,l);
        c = mix(c, vec3(Ink < 0.0 ? paper : 1.0-paper),abs(Ink));
    }
    vec3 glare = mix(vec3(1.0),vec3(0.49,0.73,1.0),Ice);
    c = mix(c,glare,clamp(Flash,0.0,1.0)) + max(0.0,Flash-1.0);
    c *= 1.0-Shade*dot(uv-0.5,uv-0.5);
    float mask = min(uv.y-Bottom,1.0-uv.y-Top);
    float matte = Top+Bottom > 0.0 ? smoothstep(-0.011,0.011,mask) : 1.0;
    color = vec4(c*matte+halo,1.0);
}
