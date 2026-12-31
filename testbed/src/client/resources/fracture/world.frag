#version 150
uniform sampler2D World;
// Frames since onset, spectral spread, zoom flash, solid exposure.
uniform vec4 Cue;
in vec2 uv;
out vec4 pixel;

vec3 sampleWorld(vec2 p) {
    // Fold back the outer edge instead of stretching the last texel.
    return texture(World, 1.0 - abs(mod(p, 2.0) - 1.0)).rgb;
}

float level(vec3 c) {
    return dot(c, vec3(.24, .63, .13));
}

vec3 steel(float l) {
    return mix(vec3(.019,.028,.108), vec3(.49,.67,.98), l)
         + vec3(.29,.27,.07) * smoothstep(.70, 1.0, l);
}

vec3 wave(float f) {
    float phase = f * 1.38;
    vec2 p = uv;
    float bend = .16 + .10 * cos(phase);
    p.y += .145 * sin(14.0 * p.x + phase) * sin(3.14 * p.y);
    p.x += bend * sin(17.0 * p.y - phase) + .033 * sin(32.0 * p.y + phase);
    p.y += .068 * sin(13.0 * p.x - phase);
    vec3 c = sampleWorld(p);
    float l = level(c);
    float light = exp(-9.0 * dot(uv - .45, uv - .45));
    float ink = 1.0 - smoothstep(.077, .16, l);
    if (f < .5) return mix(vec3(.04,.015,.108), vec3(.96,.95,1), ink);
    if (f < 2.5) {
        float paper = smoothstep(.09,.177,l + .068 * light - .017 * (f-1.));
        return mix(vec3(.023,.009,.064),vec3(.91,.89,.96),paper) + .17 * light;
    }
    float wash = 1.0 - smoothstep(3.0,5.0,f);
    float pool = smoothstep(.35,.65,p.y);
    float tone = smoothstep(.055,.27,l);
    vec3 cold = steel(.14 + .58 * tone + .22 * (1.-pool));
    cold += vec3(.02,.14,.12) * (1.-pool);
    vec3 bright = mix(vec3(.55,.91,1),vec3(.68,.64,.91),pool);
    return mix(cold,bright,.84 * wash) + light * (.08 + .19 * wash);

}

float side(vec2 p, vec2 a, vec2 b) {
    return dot(p-a, vec2(a.y-b.y,b.x-a.x));
}

bool wedge(vec2 p, vec2 a, vec2 b, vec2 c) {
    vec3 d = vec3(side(p,a,b),side(p,b,c),side(p,c,a));
    return all(greaterThanEqual(d,vec3(0))) || all(lessThanEqual(d,vec3(0)));
}

vec3 broken(float f) {
    vec2 axis = vec2(.46,.52);
    vec2 ray = uv - axis;
    float swing = smoothstep(70.,77.,f) - smoothstep(80.,87.,f);
    float retreat = smoothstep(95.,114.,f);
    float turn = .18 * sin(.12*f) + .55*swing;
    vec2 q = mat2(cos(turn),sin(turn),-sin(turn),cos(turn)) * ray;
    q *= 1.0 + 3.0 * retreat;
    q.x += sign(q.x) * .38 * retreat;
    vec2 p = uv;
    float shade = 1.0;
    // Each pane sees the original scene, even where two panes cross.
    if (wedge(q,vec2(-.55,.44),vec2(-.15,-.08),vec2(-.27,.32))) {
        p += vec2(.16,-.09);
        shade = 1.16;
    }
    if (wedge(q,vec2(-.22,.61),vec2(.10,-.05),vec2(-.04,.33))) {
        p += vec2(-.13,.08);
        shade = .74;
    }
    if (wedge(q,vec2(.04,-.19),vec2(.66,.54),vec2(.29,-.01))) {
        p += vec2(-.15,-.13);
        shade = .60;
    }
    if (wedge(q,vec2(-.09,-.03),vec2(-.36,-.66),vec2(.09,-.24))) {
        p += vec2(.06,.25);
        shade = .39;
    }
    if (wedge(q,vec2(-.58,-.42),vec2(.15,.10),vec2(-.29,-.10))) {
        p += vec2(.17,.06);
        shade = 1.48;
    }
    float slide = .05 * sin(.23*f);
    if (wedge(q,vec2(-.63,-.14+slide),vec2(.64,-.06),vec2(.23,-.16+slide))) {
        p += vec2(.085,-.06);
        shade = .79;
    }
    // Raking splits break up the pillar tops as the focus moves inward.
    if (wedge(q,vec2(.01,.09),vec2(.24,.59),vec2(.22,.23))) {
        p += vec2(.085,.09);
        shade = 1.26;
    }
    if (wedge(q,vec2(-.52,.02),vec2(-.09,.21),vec2(-.42,.05))) {
        p += vec2(.14,.11);
        shade = .62;
    }
    if (wedge(q,vec2(.06,-.08),vec2(.63,-.38),vec2(.26,-.28))) {
        p += vec2(-.12,.06);
        shade = 1.51;
    }
    vec3 c = sampleWorld(p);
    if (Cue.z > 0.) {
        vec3 sum = vec3(0);
        vec2 split = ray * .20 * Cue.y;
        for (int i=0; i<12; ++i) {
            vec2 at = p - ray * (.033 * float(i) * Cue.z);
            sum += vec3(sampleWorld(at+split).r, sampleWorld(at).g, sampleWorld(at-split).b);
        }
        c = sum / 12.;
    }
    float l = level(c);
    float sky = smoothstep(.43,.87,p.y);
    float flare = 1.0 - smoothstep(7.,9.,f);
    float tone = smoothstep(.06,.32,l);
    vec3 blue = steel(.094 + .60*tone + sky*.32 + flare*.21);
    blue += vec3(.01,.07,.095) * (1.-sky);
    blue += vec3(.12,.24,.28) * exp(-25.0 * dot(ray,ray));
    vec3 base = mix(blue,c,smoothstep(92.,98.,f));
    return base * shade + Cue.z * (base * 2.05 + vec3(.44,.56,.68));
}

void main() {
    if (Cue.w > 0.) {
        pixel = vec4(vec3(107,173,249)/255.,1.);
    } else {
        pixel = vec4(Cue.x < 7. ? wave(Cue.x) : broken(Cue.x),1.);
    }
}
